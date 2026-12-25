import { expect, test } from '../../../../playwright/test';

test.describe('Button2', () => {
    test('Save button forwards a click and becomes disabled', async({ mount, page }) => {
        const component = await mount('lib/components/controls/Button2');
        const button = component.getByRole('button', { name: 'Save' });

        await expect(component).toHaveScreenshot('Button2.png');
        await button.press('Shift+Tab');
        await page.keyboard.press('Tab');
        await expect(button).toBeFocused();
        await expect(component).toHaveScreenshot('Button2-focused.png');
        await button.blur();

        await button.hover();
        await expect(component).toHaveScreenshot('Button2-hover.png');
        await page.mouse.down();
        await expect(component).toHaveScreenshot('Button2-active.png');
        await page.mouse.up();
        await expect(button).toBeDisabled();
        await expect(button).toHaveText('Saved');
        await expect(component).toHaveScreenshot('Button2-disabled.png');
    });
});
