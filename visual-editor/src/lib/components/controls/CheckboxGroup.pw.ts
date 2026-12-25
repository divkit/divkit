import { expect, test } from '../../../../playwright/test';

test.describe('CheckboxGroup', () => {
    test('toggles strike independently of underline', async({ mount }) => {
        const component = await mount('lib/components/controls/CheckboxGroup');
        const underline = component.locator('input[data-custom-tooltip="Underline"]');
        const strike = component.locator('input[data-custom-tooltip="Strike"]');

        await expect(underline).toBeChecked();
        await expect(strike).not.toBeChecked();
        await strike.hover();
        await expect(component).toHaveScreenshot('CheckboxGroup-unchecked-hover.png');
        await strike.click();
        await expect(component.getByTestId('last-change')).toHaveValue('strike=true');
        await expect(underline).toBeChecked();
        await expect(strike).toBeChecked();
        await expect(component).toHaveScreenshot('CheckboxGroup-checked-hover.png');

        await component.update({ disabled: true });
        await expect(underline).toBeDisabled();
        await expect(strike).toBeDisabled();
        await expect(component).toHaveScreenshot('CheckboxGroup-disabled.png');
    });

    test('clears underline without clearing strike', async({ mount }) => {
        const component = await mount('lib/components/controls/CheckboxGroup');
        const underline = component.locator('input[data-custom-tooltip="Underline"]');
        const strike = component.locator('input[data-custom-tooltip="Strike"]');

        await strike.click();
        await underline.click();
        await expect(component.getByTestId('last-change')).toHaveValue('underline=false');
        await expect(underline).not.toBeChecked();
        await expect(strike).toBeChecked();
    });
});
