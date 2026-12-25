import { expect, type Page } from '@playwright/test';
import { rootItems } from './helpers';

export async function png(page: Page, side = 1) {
    const canvas = await page.evaluateHandle(size => {
        const node = document.createElement('canvas');
        node.width = node.height = size;
        node.style.cssText = 'position:fixed;inset:0;z-index:10000';
        const context = node.getContext('2d') as CanvasRenderingContext2D;
        const pixels = context.createImageData(size, size);
        for (let i = 0; i < pixels.data.length; i += 65536) {
            crypto.getRandomValues(pixels.data.subarray(i, i + 65536));
        }
        context.putImageData(pixels, 0, 0);
        document.body.appendChild(node);
        return node;
    }, side);
    const buffer = await canvas.screenshot();
    await canvas.evaluate(node => node.remove());
    return { name: 'pixel.png', mimeType: 'image/png', buffer };
}

export async function addImage(page: Page) {
    await page.locator('.new-component').getByText('Image', { exact: true }).click();
    await page.locator('.renderer__upload-file').click();
    return page.locator('.file2-dialog__file');
}

export async function imageUrl(page: Page) {
    return (await rootItems(page)).at(-1).image_url;
}

export async function expectImage(page: Page, url: string, side = 1) {
    await expect.poll(() => imageUrl(page)).toBe(url);
    const image = page.locator('.renderer__content img');
    await expect(image).toHaveAttribute('src', url);
    await expect(image).toBeVisible();
    await expect(image).toHaveJSProperty('naturalWidth', side);
    await expect(image).toHaveJSProperty('naturalHeight', side);
}
