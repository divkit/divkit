import { expect, test } from '../../../../playwright/test';

test.describe('Switcher', () => {
    test('switches on from the keyboard and keeps its value when disabled', async({ mount, page }) => {
        const component = await mount('lib/components/controls/Switcher');
        const switcher = component.getByRole('checkbox');

        await expect(switcher).not.toBeChecked();
        await switcher.hover();
        await expect(component).toHaveScreenshot('Switcher-off-hover.png');
        await page.mouse.move(0, 0);
        await switcher.press('Space');
        await expect(switcher).toBeFocused();
        await expect(switcher).toBeChecked();
        await expect(component.getByTestId('bound-value')).toHaveValue('true');
        await expect(component).toHaveScreenshot('Switcher-on-focused.png');

        await component.update({ disabled: true });
        await expect(switcher).toBeDisabled();
        await expect(switcher).toBeChecked();
        await expect(component).toHaveScreenshot('Switcher-on-disabled.png');
    });
});
