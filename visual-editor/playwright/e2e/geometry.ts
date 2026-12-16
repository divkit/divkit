import { expect, type Locator, type Page } from '@playwright/test';

export async function box(locator: Locator) {
    await expect(locator).toBeVisible();
    const bounds = await locator.boundingBox();
    if (!bounds) {
        throw new Error('Missing bounds for ' + locator);
    }
    return bounds;
}

export async function dragBy(page: Page, source: Locator, dx: number, dy: number) {
    const { x, y, width, height } = await box(source);
    await page.mouse.move(x + width / 2, y + height / 2);
    await page.mouse.down();
    await page.mouse.move(x + width / 2 + dx, y + height / 2 + dy, { steps: 8 });
    await page.mouse.up();
}

export async function viewportSettings(page: Page) {
    await page.getByRole('combobox', { name: 'Preview settings' }).click();
    const settings = page.locator('.viewport-control__popup');
    await expect(settings).toBeVisible();
    return settings;
}

export async function closeSettings(page: Page) {
    await page.keyboard.press('Escape');
    await expect(page.locator('.viewport-control__popup')).toHaveCount(0);
}

export async function resetZoom(page: Page) {
    const settings = await viewportSettings(page);
    await settings.getByRole('button', { name: 'Reset to 100%' }).click();
    await closeSettings(page);
    await expect(page.locator('.renderer__container')).toHaveCSS('--scale', '1');
}

export function renderedText(page: Page, label: string) {
    return page.locator('.renderer__content .renderer__divkit-node:not(:has(.renderer__divkit-node))')
        .filter({ hasText: label });
}
