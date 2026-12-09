/* eslint-disable no-nested-ternary */

/// <reference types="vitest/config" />

import { defineConfig, type LibraryFormats } from 'vite';
import { svelte } from './tools/vite-svelte/index.mjs';
import pkg from './package.json' with { type: 'json' };

const HYDRATABLE = Boolean(process.env.HYDRATABLE);
const DEVTOOL = Boolean(process.env.DEVTOOL);
const FORMAT = (process.env.FORMAT || 'cjs') as LibraryFormats;

const banner = `/*!
    DivKit v${pkg.version}
    https://github.com/divkit/divkit
    @licence Apache-2.0
*/`;

export default defineConfig(({ isSsrBuild, mode }) => {
    if (mode === 'test') {
        // Shared expression fixtures expect English formatting in the test workers.
        process.env.LC_ALL = 'en_US.UTF-8';
        process.env.TZ = 'UTC';
    }

    const isProd = mode === 'production';
    const outputSubDir = FORMAT === 'iife' ? 'browser/' : (FORMAT === 'es' ? 'esm/' : '');
    const isDefaultClient = !isSsrBuild && FORMAT === 'cjs' && !HYDRATABLE && !DEVTOOL;

    return {
        plugins: [svelte({ hydratable: HYDRATABLE })],
        define: {
            'process.env.DEVTOOL': JSON.stringify(DEVTOOL || !isProd),
            'process.env.IS_PROD': JSON.stringify(isProd),
            'process.env.ENABLE_EXPRESSIONS': JSON.stringify(true)
        },
        css: {
            modules: {
                generateScopedName: isProd ? 'divkit-[hash:5]' : undefined
            }
        },
        ssr: {
            noExternal: ['clsx'],
        },
        build: {
            target: ['chrome67', 'safari14', 'firefox68'],
            // All client variants share dist/client.css. Write it once during the full build.
            emitAssets: process.env.DIVKIT_BUILD_ALL === '1' ? isDefaultClient : undefined,
            emptyOutDir: false,
            sourcemap: true,
            lib: isSsrBuild ? {
                entry: 'src/server.ts',
                formats: [FORMAT]
            } : {
                entry: `src/client${DEVTOOL ? '-devtool' : ''}${FORMAT === 'iife' ? '-globals' : ''}`,
                formats: [FORMAT],
                name: 'unused'
            },
            minify: true,
            rolldownOptions: {
                external: [],
                output: {
                    postBanner: banner,
                    entryFileNames() {
                        return outputSubDir + (isSsrBuild ?
                            `server.${FORMAT === 'es' ? 'm' : ''}js` :
                            `client${DEVTOOL ? '-devtool' : (HYDRATABLE ? '-hydratable' : '')}.${FORMAT === 'es' ? 'm' : ''}js`
                        );
                    },
                    assetFileNames() {
                        return 'client.[ext]';
                    },
                }
            }
        },
        test: {
            include: ['tests/**/*.test.ts'],
            reporters: process.env.CI ? ['html', 'default'] : ['default'],
            outputFile: 'ci/vitest-report/index.html',
            passWithNoTests: true,
        }
    };
});
