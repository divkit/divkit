import { expect, test } from '@playwright/test';

test.describe('RadioToggler', () => {
    test('chooses a single direction and updates the parent', async({ mount, page }) => {
        const component = await mount('lib/components/controls/RadioToggler');
        const ltr = component.locator('input[type="radio"][value="ltr"]');
        const rtl = component.locator('input[type="radio"][value="rtl"]');

        await expect(ltr).toBeChecked();
        await expect(rtl).not.toBeChecked();
        await rtl.hover();
        await expect(component).toHaveScreenshot('RadioToggler-hover.png');
        await page.mouse.down();
        await expect(component).toHaveScreenshot('RadioToggler-active.png');
        await page.mouse.up();
        await expect(rtl).toBeChecked();
        await expect(ltr).not.toBeChecked();
        await expect(component.getByTestId('direction')).toHaveValue('rtl');

        await page.mouse.move(0, 0);
        await rtl.press('ArrowLeft');
        await expect(ltr).toBeFocused();
        await expect(component.getByTestId('direction')).toHaveValue('ltr');
        await expect(component).toHaveScreenshot('RadioToggler-selected-focused.png');
        await component.update({ disabled: true });
        await expect(ltr).toBeDisabled();
        await expect(rtl).toBeDisabled();
    });
});
