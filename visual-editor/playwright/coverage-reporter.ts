import { readFile, readdir, rm } from 'node:fs/promises';
import { dirname, isAbsolute, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { gunzipSync } from 'node:zlib';
import type { FullConfig, FullProject, FullResult, Reporter, Suite } from '@playwright/test/reporter';
import { CoverageReport } from 'monocart-coverage-reports';
import { createServer } from 'vite';
import { coverageDataDir, isCoverageSource } from '../coverage-sources';
import { writeSourceFunctions } from './source-functions';

const root = fileURLToPath(new URL('../', import.meta.url));

function sourcePath(path: string) {
    if (path.startsWith('file:')) {
        path = fileURLToPath(path);
    }
    if (isAbsolute(path)) {
        return relative(root, path).replaceAll('\\', '/');
    }
    return path.replace(/^(?:https?:\/\/[^/]+\/|127\.0\.0\.1-\d+\/|\.\/)/, '');
}

export default class EditorCoverageReporter implements Reporter {
    private projects: FullProject[] = [];

    onBegin(_config: FullConfig, suite: Suite) {
        this.projects = suite.suites.map(project => project.project()).filter(project => project !== undefined);
    }

    async onEnd(result: FullResult) {
        let failed = false;
        for (const project of this.projects) {
            try {
                await writeReport(project, result.status);
            } catch (error) {
                failed = true;
                console.error(error);
            }
        }
        if (failed && result.status === 'passed') {
            return { status: 'failed' } as const;
        }
    }
}

async function writeReport(project: FullProject, status: FullResult['status']) {
    const outputDir = resolve(root, 'playwright-coverage', project.name);
    await rm(outputDir, { recursive: true, force: true });
    const dataDir = coverageDataDir(project.outputDir, project.name);
    const files = await readdir(dataDir).catch((error: NodeJS.ErrnoException) => {
        if (error.code === 'ENOENT') {
            return [];
        }
        throw error;
    });
    if (files.length === 0) {
        if (status === 'passed') {
            throw new Error(`No coverage data collected for ${project.name}`);
        }
        return;
    }

    const vite = await createServer({
        root,
        cacheDir: resolve(project.outputDir, 'code-coverage', 'vite-cache'),
        server: { middlewareMode: true, hmr: false, watch: null, ws: false },
        optimizeDeps: { noDiscovery: true, include: [] }
    });
    try {
        const report = new CoverageReport({
            name: `Visual Editor ${project.name} coverage`,
            baseDir: root,
            outputDir,
            reports: ['html', 'json', 'json-summary', 'lcovonly'],
            sourcePath: (path, info) => {
                // Svelte sourcemaps can name the source by basename alone.
                if (!path.includes('/') && info.distFile) {
                    return `${dirname(sourcePath(info.distFile))}/${path}`;
                }
                return sourcePath(path);
            },
            sourceFilter: path => isCoverageSource(sourcePath(path)),
            all: {
                dir: resolve(root, 'src'),
                filter: path => isCoverageSource(sourcePath(path)),
                transformer: async entry => {
                    const path = sourcePath(entry.url);
                    const transformed = await vite.transformRequest(`/${path}`);
                    if (!transformed) {
                        throw new Error(`No Vite transform for ${path}`);
                    }
                    if (transformed.map) {
                        entry.source = transformed.code;
                        entry.sourceMap = transformed.map;
                    } else if (transformed.code.trim() !== entry.source.trim()) {
                        throw new Error(`Missing Vite source map for ${path}`);
                    }
                }
            }
        });
        for (const file of files) {
            const data = gunzipSync(await readFile(resolve(dataDir, file)));
            await report.add(JSON.parse(data.toString()));
        }
        const result = await report.generate();
        if (!result?.files?.length) {
            throw new Error(`No project sources in ${project.name} coverage`);
        }
        await writeSourceFunctions(root, outputDir);
    } finally {
        await vite.close();
    }
}
