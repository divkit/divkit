import { expect, test } from '@playwright/test';

test.describe('ColorPreview', () => {
    test('renders both halves of a palette swatch for the current preview theme', async({ mount }) => {
        const component = await mount('lib/components/ColorPreview');
        const opaque = component.locator('.color-preview__no-alpha');
        const translucent = component.locator('.color-preview__alpha');

        await expect(opaque).toHaveCSS('background-color', 'rgb(255, 0, 0)');
        await expect(translucent).toHaveCSS('background-color', 'rgba(255, 0, 0, 0.5)');
        await expect(component).toHaveScreenshot('ColorPreview-translucent-light.png');

        await component.update({ theme: 'dark' });
        await expect(opaque).toHaveCSS('background-color', 'rgb(0, 0, 255)');
        await expect(translucent).toHaveCSS('background-color', 'rgba(0, 0, 255, 0.5)');
        await expect(component).toHaveScreenshot('ColorPreview-translucent-dark.png');
    });

    test('shows a solid swatch and the checkerboard for an unknown palette color', async({ mount }) => {
        const component = await mount('lib/components/ColorPreview', { paletteId: 'surface', theme: 'dark' });
        await expect(component).toHaveScreenshot('ColorPreview-opaque.png');

        await component.update({ paletteId: 'missing' });
        await expect(component).toHaveScreenshot('ColorPreview-transparent.png');
    });
});
