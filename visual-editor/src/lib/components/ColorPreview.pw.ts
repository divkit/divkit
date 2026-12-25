import { expect, test } from '../../../playwright/test';

test.describe('ColorPreview', () => {
    test('renders both halves of a palette swatch for the current preview theme', async({ mount }) => {
        const component = await mount('lib/components/ColorPreview');

        await expect(component).toHaveScreenshot('ColorPreview-translucent-light.png');

        await component.update({ theme: 'dark' });
        await expect(component).toHaveScreenshot('ColorPreview-translucent-dark.png');
    });

    test('shows a solid swatch and the checkerboard for an unknown palette color', async({ mount }) => {
        const component = await mount('lib/components/ColorPreview', { paletteId: 'surface', theme: 'dark' });
        await expect(component).toHaveScreenshot('ColorPreview-opaque.png');

        await component.update({ paletteId: 'missing' });
        await expect(component).toHaveScreenshot('ColorPreview-transparent.png');
    });

    test('clears both halves when a literal color is removed', async({ mount }) => {
        const component = await mount('lib/components/ColorPreview', { color: '#80ff0000' });

        await expect(component).toHaveScreenshot('ColorPreview-translucent-light.png');
        await component.update({ color: '' });
        await expect(component).toHaveScreenshot('ColorPreview-transparent.png');
    });
});
