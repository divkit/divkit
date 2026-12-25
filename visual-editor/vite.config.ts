import { defineConfig } from 'vitest/config';
import { svelte } from '@sveltejs/vite-plugin-svelte';
import { coverageExclude, coverageInclude } from './coverage-sources';

const isProduction = process.env.NODE_ENV === 'production';

// https://vitejs.dev/config/
export default defineConfig({
    plugins: [
        svelte()
    ],
    base: isProduction ? process.env.PROD_BASE : undefined,
    server: {
        host: true
    },
    test: {
        coverage: {
            provider: 'v8',
            include: coverageInclude,
            exclude: coverageExclude,
            reportsDirectory: 'vitest-coverage',
            reportOnFailure: true,
            reporter: ['text', 'html', 'json', 'json-summary', 'lcov']
        }
    }
});
