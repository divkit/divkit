// Adapted from @sveltejs/vite-plugin-svelte 3.1.2 and 7.3.3.
/*
MIT License

Copyright (c) 2021 [these people](https://github.com/sveltejs/vite-plugin-svelte/graphs/contributors)

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
import { readFile } from 'node:fs/promises';
import { compile, preprocess, walk } from 'svelte/compiler';
import { createMakeHot } from 'svelte-hmr';
import {
    defaultClientConditions, defaultClientMainFields,
    defaultServerConditions, defaultServerMainFields
} from 'vite';
import { vitePreprocess } from './preprocess.mjs';
import svelteConfig from '../../svelte.config.mjs';

const styleQuery = '?svelte&type=style&lang.css';
const styleFilter = { id: /\.svelte\?svelte&type=style&lang\.css$/ };
const componentFilter = { id: /\.svelte$/ };

export function svelte(compilerOptions) {
    let preprocessor;
    let dev;
    let makeHot;

    async function compileComponent(source, filename, server, context) {
        const input = await preprocess(source, preprocessor, { filename });
        for (const dependency of input.dependencies) {
            context.addWatchFile(dependency);
        }
        const options = {
            ...svelteConfig.compilerOptions,
            ...compilerOptions,
            filename,
            dev,
            generate: server ? 'ssr' : 'dom',
            css: 'external',
            sourcemap: input.map
        };
        return { compiled: compile(input.code, options), options };
    }

    return {
        name: 'divkit-svelte',
        enforce: 'pre',
        config() {
            return {
                resolve: { dedupe: ['svelte'] },
                ssr: { noExternal: ['svelte'] },
                optimizeDeps: {
                    include: ['svelte', 'svelte/internal', 'svelte/internal/disclose-version', 'svelte/store',
                        'svelte/animate', 'svelte/easing', 'svelte/motion', 'svelte/transition'],
                    exclude: ['svelte-hmr']
                }
            };
        },
        configEnvironment(name, config) {
            const client = config.consumer === 'client' || name === 'client';
            const resolve = config.resolve ??= {};
            const mainFields = client ? defaultClientMainFields : defaultServerMainFields;
            const conditions = client ? defaultClientConditions : defaultServerConditions;
            resolve.mainFields = ['svelte', ...(resolve.mainFields ?? mainFields)];
            resolve.conditions = [...(resolve.conditions ?? conditions), 'svelte'];
        },
        configResolved(config) {
            preprocessor = vitePreprocess(config);
            dev = !config.isProduction;
            if (dev && config.command === 'serve' && config.server.hmr !== false) {
                makeHot = createMakeHot({ walk, hotOptions: { noOverlay: true } });
            }
        },
        transform: {
            filter: componentFilter,
            async handler(source, filename) {
                const server = this.environment.config.consumer === 'server';
                const { compiled, options } = await compileComponent(source, filename, server, this);
                for (const warning of compiled.warnings) {
                    this.warn({ message: warning.message, id: filename, loc: warning.start });
                }
                let code = compiled.js.code;
                if (compiled.css.code) {
                    code += `\nimport ${JSON.stringify(filename + styleQuery)};\n`;
                }
                if (!server && makeHot) {
                    code = makeHot({
                        id: filename,
                        compiledCode: code,
                        hotOptions: { injectCss: false },
                        compiled,
                        originalCode: source,
                        compileOptions: options
                    });
                }
                return { code, map: compiled.js.map, moduleType: 'js' };
            }
        },
        resolveId: {
            filter: styleFilter,
            async handler(id, importer) {
                const component = await this.resolve(id.slice(0, -styleQuery.length), importer, { skipSelf: true });
                if (component) {
                    return component.id + styleQuery;
                }
            }
        },
        load: {
            filter: styleFilter,
            async handler(id) {
                // Compile from disk so a style request can arrive before its component during HMR.
                const filename = id.slice(0, -styleQuery.length);
                this.addWatchFile(filename);
                const source = await readFile(filename, 'utf8');
                const server = this.environment.config.consumer === 'server';
                const { compiled } = await compileComponent(source, filename, server, this);
                return { code: compiled.css.code || '', map: compiled.css.map, moduleType: 'css' };
            }
        }
    };
}
