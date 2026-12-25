import { expect, test } from '../../../../playwright/test';

test.describe('ColorInput', () => {
    test('separates alpha and ignores invalid colors', async({ mount }) => {
        const component = await mount('lib/components/controls/ColorInput');
        const color = component.getByRole('textbox');
        const alpha = component.getByRole('spinbutton');
        const changes = component.getByTestId('changes');

        await expect(color).toHaveValue('#ff0000');
        await expect(alpha).toHaveValue('50');
        await expect(component).toHaveScreenshot('ColorInput-translucent.png');
        await alpha.fill('100');
        await expect(changes).toHaveValue('#ff0000');
        await color.fill('invalid');
        await expect(changes).toHaveValue('#ff0000');
    });

    test('switches between a palette reference and a literal via the dialog', async({ mount }) => {
        const component = await mount('lib/components/controls/ColorInput');
        const changes = component.getByTestId('changes');
        const palette = "@{getDictOptColor('#00ffffff', local_palette, 'accent', theme)}";

        await component.getByRole('button').click();
        await component.getByRole('button', { name: 'Use palette' }).click();
        await expect(component.getByText('Accent')).toBeVisible();
        await expect(changes).toHaveValue(palette);
        await expect(component.locator('.color-input')).toHaveScreenshot('ColorInput-palette.png');
        await component.getByRole('button', { name: 'Use literal' }).click();
        await expect(component.getByRole('textbox')).toHaveValue('#0000ff');
        await expect(changes).toHaveValue(palette + ';#0000ff');
    });
});
