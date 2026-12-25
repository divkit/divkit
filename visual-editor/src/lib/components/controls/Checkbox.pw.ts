import { expect, test } from '../../../../playwright/test';

test.describe('Checkbox', () => {
    test('Show grid checkbox toggles from the keyboard', async({ mount }) => {
        const component = await mount('lib/components/controls/Checkbox');
        const checkbox = component.getByRole('checkbox', { name: 'Show grid' });

        await expect(checkbox).not.toBeChecked();
        await checkbox.press('Space');
        await expect(checkbox).toBeChecked();
        await expect(component.getByTestId('bound-value')).toHaveValue('true');
        await expect(component).toHaveScreenshot('Checkbox-checked.png');

        await component.update({ disabled: true });
        await expect(checkbox).toBeDisabled();
        await expect(checkbox).toBeChecked();
    });

    test('unchecked box responds to hovering and pressing', async({ mount, page }) => {
        const component = await mount('lib/components/controls/Checkbox');
        const checkbox = component.getByRole('checkbox', { name: 'Show grid' });

        await checkbox.hover();
        await expect(component).toHaveScreenshot('Checkbox-hover.png');
        await page.mouse.down();
        await expect(component).toHaveScreenshot('Checkbox-active.png');
        await page.mouse.up();
        await expect(checkbox).toBeChecked();
    });

    for (const label of ['Show grid', '']) {
        test(`reports each toggle once ${label ? 'with' : 'without'} a label`, async({ mount }) => {
            const component = await mount('lib/components/controls/Checkbox', { label });
            const checkbox = component.getByRole('checkbox');
            const value = component.getByTestId('bound-value');
            const changes = component.getByTestId('changes');

            await checkbox.click();
            await expect(value).toHaveValue('true');
            const first = await changes.inputValue();
            await checkbox.click();
            await expect(value).toHaveValue('false');
            const second = await changes.inputValue();
            expect([first, second]).toEqual(['true', 'true,false']);
        });
    }
});
