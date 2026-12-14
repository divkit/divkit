import { expect, test } from '@playwright/test';

test.describe('Select', () => {
    test('skips separators and wraps the selection with the arrow keys', async({ mount }) => {
        const component = await mount('lib/components/Select');
        const select = component.getByRole('combobox', { name: 'Alignment' });

        await expect(component).toHaveScreenshot('Select.png');
        await select.press('ArrowDown');
        await expect(select).toHaveText('Center');
        await expect(select).toBeFocused();
        await expect(component).toHaveScreenshot('Select-focused.png');
        await select.press('ArrowDown');
        await expect(select).toHaveText('Right');
        await select.press('ArrowDown');
        await expect(select).toHaveText('Left');
        await select.press('ArrowUp');
        await expect(select).toHaveText('Right');
        await expect(component.getByTestId('changes')).toHaveValue('center,right,left,right');
    });

    test('restores focus after a click and reports only changes to the selection', async({ mount, page }) => {
        const component = await mount('lib/components/Select');
        const select = component.getByRole('combobox', { name: 'Alignment' });
        const list = component.getByRole('list');
        const center = list.getByText('Center', { exact: true });

        await select.hover();
        await expect(component).toHaveScreenshot('Select-hover.png');
        await select.click();
        const popup = component.locator('.select__popup');
        await expect(popup).toHaveScreenshot('Select-popup.png');
        await center.hover();
        await expect(popup).toHaveScreenshot('Select-option-hover.png');
        await page.mouse.down();
        await expect(popup).toHaveScreenshot('Select-option-active.png');
        await page.mouse.up();
        await expect(list).toBeHidden();
        await expect(select).toHaveText('Center');
        await expect(select).toBeFocused();
        await expect(component.getByTestId('changes')).toHaveValue('center');

        await select.click();
        await center.click();
        await expect(list).toBeHidden();
        await expect(component.getByTestId('changes')).toHaveValue('center');

        await component.update({ disabled: true });
        await expect(select).toBeDisabled();
        await expect(component).toHaveScreenshot('Select-disabled.png');
    });

    test('shows a pressed canvas control before opening the list', async({ mount, page }) => {
        const component = await mount('lib/components/Select', { theme: 'canvas' });
        const select = component.getByRole('combobox', { name: 'Alignment' });

        await select.hover();
        await expect(component).toHaveScreenshot('Select-canvas-hover.png');
        await page.mouse.down();
        await expect(component).toHaveScreenshot('Select-canvas-active.png');
        await page.mouse.up();
        await expect(component.getByRole('list')).toBeVisible();
    });

    test('marks an empty required field', async({ mount }) => {
        const component = await mount('lib/components/Select', {
            required: true,
            value: '',
            items: [{ value: '', text: 'Choose alignment', isEmpty: true }]
        });
        const select = component.getByRole('combobox', { name: 'Alignment' });

        await expect(select).toHaveText('Choose alignment');
        await expect(component).toHaveScreenshot('Select-required-empty.png');
    });
});
