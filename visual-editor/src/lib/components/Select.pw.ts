import { expect, test } from '../../../playwright/test';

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

    test('selects the first and last options across separators', async({ mount }) => {
        const component = await mount('lib/components/Select', {
            value: 'center',
            items: [
                { type: 'separator' },
                { value: 'left', text: 'Left' },
                { value: 'center', text: 'Center' },
                { value: 'right', text: 'Right' },
                { type: 'separator' }
            ]
        });
        const select = component.getByRole('combobox');

        await select.press('Home');
        await expect(select).toHaveText('Left');
        await select.press('End');
        await expect(select).toHaveText('Right');
        await expect(component.getByTestId('changes')).toHaveValue('left,right');
    });

    test('dismisses the list without changing the selection', async({ mount, page }) => {
        const component = await mount('lib/components/Select');
        const select = component.getByRole('combobox');
        const list = component.getByRole('list');

        await select.press('Enter');
        await expect(list).toBeVisible();
        await select.press('Escape');
        await expect(list).toBeHidden();
        await select.press('Enter');
        await expect(list).toBeVisible();
        await page.mouse.click(1, 1);
        await expect(list).toBeHidden();
        await expect(select).toHaveText('Left');
        await expect(component.getByTestId('changes')).toHaveValue('');
    });

    test('ignores keyboard input when disabled', async({ mount }) => {
        const component = await mount('lib/components/Select', { disabled: true });
        const select = component.getByRole('combobox');

        await select.press('Enter');
        await select.press('ArrowDown');
        await expect(component.getByRole('list')).toBeHidden();
        await expect(select).toHaveText('Left');
        await expect(component.getByTestId('changes')).toHaveValue('');
    });

    for (const items of [[], [{ type: 'separator' }]] as const) {
        test(`ignores Home and End with ${items.length ? 'only separators' : 'no items'}`, async({ mount, page }) => {
            const errors: Error[] = [];
            page.on('pageerror', error => errors.push(error));
            const component = await mount('lib/components/Select', { items: [...items] });
            const select = component.getByRole('combobox');

            await select.press('Home');
            await select.press('End');
            await expect(component.getByTestId('changes')).toHaveValue('');
            expect(errors).toEqual([]);
        });
    }
});
