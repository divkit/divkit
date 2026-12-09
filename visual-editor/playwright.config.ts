import { defineConfig, devices } from '@playwright/test';

const gallery = 'http://127.0.0.1:4175/playwright/gallery/';

export default defineConfig({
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
    }],
    webServer: {
        command: 'npm run dev -- --host 127.0.0.1 --port 4175 --strictPort',
        url: gallery
    }
});
