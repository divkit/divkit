import { defineConfig, devices } from '@playwright/test';

const baseURL = 'http://127.0.0.1:4175';
const gallery = `${baseURL}/playwright/gallery/`;

export default defineConfig({
    reporter: [
        ['dot'],
        ['html', { open: 'never' }],
        ['json', { outputFile: 'test-results/results.json' }]
    ],
    projects: [{
        name: 'components',
        testDir: './src/lib/components',
        snapshotPathTemplate: '{testDir}/{testFileDir}/__screenshots__/{arg}-{platform}{ext}',
        testMatch: '**/*.pw.ts',
        use: {
            ...devices['Desktop Chrome'],
            baseURL: gallery,
            serviceWorkers: 'block',
            reuseContext: true
        }
    }, {
        name: 'e2e',
        testDir: './playwright/e2e',
        testMatch: '**/*.pw.ts',
        use: {
            ...devices['Desktop Chrome'],
            baseURL
        }
    }],
    webServer: {
        command: 'npm run dev -- --host 127.0.0.1 --port 4175 --strictPort',
        url: gallery
    }
});
