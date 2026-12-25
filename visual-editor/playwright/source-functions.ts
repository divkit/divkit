import { createHash } from 'node:crypto';
import { readFile, readdir, writeFile } from 'node:fs/promises';
import { relative, resolve } from 'node:path';
import { parse } from 'svelte/compiler';
import ts from 'typescript';
import { isCoverageSource } from '../coverage-sources';

interface SourceFunction {
    start: number;
    bodyStart: number;
    end: number;
    name: string | null;
}

function typescriptFunctions(path: string, source: string): SourceFunction[] {
    const file = ts.createSourceFile(path, source, ts.ScriptTarget.Latest, true);
    const functions: SourceFunction[] = [];
    function visit(node: ts.Node) {
        if (ts.isFunctionLike(node) && 'body' in node && node.body) {
            const parent = node.parent;
            const parentName = ts.isVariableDeclaration(parent) || ts.isPropertyAssignment(parent) ? parent.name : undefined;
            functions.push({
                start: node.getStart(file),
                bodyStart: node.body.getStart(file),
                end: node.getEnd(),
                name: (node.name || parentName)?.getText(file) ?? null
            });
        }
        ts.forEachChild(node, visit);
    }
    visit(file);
    return functions;
}

function record(value: unknown): Record<string, unknown> | undefined {
    return typeof value === 'object' && value !== null ? value as Record<string, unknown> : undefined;
}

function svelteFunctions(path: string, source: string): SourceFunction[] {
    const functions: SourceFunction[] = [];
    const seen = new Set<object>();
    function visit(value: unknown, parent?: Record<string, unknown>) {
        const node = record(value);
        if (!node || seen.has(node)) {
            return;
        }
        seen.add(node);
        if (node.type === 'FunctionDeclaration' || node.type === 'FunctionExpression' || node.type === 'ArrowFunctionExpression') {
            const body = record(node.body);
            const variable = parent?.type === 'VariableDeclarator' ? parent.id : undefined;
            const property = parent?.type === 'Property' ? parent.key : undefined;
            const identifier = record(node.id ?? variable ?? property)?.name;
            if (typeof node.start === 'number' && typeof body?.start === 'number' && typeof node.end === 'number') {
                functions.push({
                    start: node.start,
                    bodyStart: body.start,
                    end: node.end,
                    name: typeof identifier === 'string' ? identifier : null
                });
            }
        }
        for (const child of Object.values(node)) {
            visit(child, node);
        }
    }
    visit(parse(source, { modern: true, filename: path }));
    return functions;
}

export async function writeSourceFunctions(root: string, outputDir: string) {
    const entries = await readdir(resolve(root, 'src'), { recursive: true, withFileTypes: true });
    const paths = entries.filter(entry => entry.isFile())
        .map(entry => relative(root, resolve(entry.parentPath, entry.name)).replaceAll('\\', '/'))
        .filter(isCoverageSource)
        .sort();
    const files = Object.fromEntries(await Promise.all(paths.map(async path => {
        const source = await readFile(resolve(root, path), 'utf8');
        const functions = path.endsWith('.svelte') ? svelteFunctions(path, source) : typescriptFunctions(path, source);
        return [path, { sha256: createHash('sha256').update(source).digest('hex'), functions }];
    })));
    await writeFile(resolve(outputDir, 'source-functions.json'), JSON.stringify(files));
}
