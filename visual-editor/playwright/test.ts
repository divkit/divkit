import { mkdir, writeFile } from 'node:fs/promises';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';
import { test as base } from '@playwright/test';
import { coverageDataDir, isCoverageSource } from '../coverage-sources';

export { expect } from '@playwright/test';
export type { Page } from '@playwright/test';

export const test = process.env.PLAYWRIGHT_COVERAGE === '1' ? base.extend<{ collectCoverage: void }>({
    collectCoverage: [async({ baseURL, page }, use, testInfo) => {
        const origin = baseURL && new URL(baseURL).origin;
        await page.coverage.startJSCoverage({ resetOnNavigation: false });
        try {
            await use();
        } finally {
            if (!page.isClosed()) {
                const entries = await page.coverage.stopJSCoverage();
                const coverage = entries.filter(entry => {
                    const url = URL.parse(entry.url);
                    return url && url.origin === origin &&
                        isCoverageSource(url.pathname.slice(1)) &&
                        url.searchParams.get('type') !== 'style';
                });
                const dir = coverageDataDir(testInfo.project.outputDir, testInfo.project.name);
                await mkdir(dir, { recursive: true });
                const name = `${testInfo.testId}-${testInfo.repeatEachIndex}-${testInfo.retry}.json.gz`;
                await writeFile(join(dir, name), gzipSync(JSON.stringify(coverage)));
            }
        }
    }, { auto: true }]
}) : base;
