import { expect, test } from '../../../playwright/test';

test.describe('ViewportControl', () => {
    test('initializes custom dimensions from the preset and updates only the edited axis', async({ mount }) => {
        const component = await mount('lib/components/ViewportControl');
        const size = component.locator('.viewport-control__custom-viewport').getByRole('spinbutton');
        const viewport = component.getByTestId('viewport');

        await component.getByRole('combobox').click();
        await component.getByText('Custom').click();
        await expect(size.first()).toHaveValue('320');
        await expect(size.last()).toHaveValue('480');
        await expect(size.first()).toBeFocused();
        await expect(component.getByRole('dialog')).toHaveScreenshot('ViewportControl-custom.png');
        await size.first().fill('360');
        await expect(viewport).toHaveValue('360x480');
        await component.getByText('640x960').click();
        await expect(viewport).toHaveValue('640x960');
        await expect(size).toHaveCount(0);
    });
});
