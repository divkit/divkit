import { expect, test } from '../../../../playwright/test';

test.describe('ContextDialog', () => {
    test('opens to the left of a right-edge anchor and closes only on an outside click', async({ mount, page }) => {
        const component = await mount('lib/components/prop-dialog/ContextDialog');
        const anchor = component.getByRole('button', { name: 'Open' });
        const dialog = component.getByRole('dialog');
        const closes = component.getByTestId('closes');

        await anchor.click();
        await expect(dialog).toHaveClass(/context-dialog_fully-showed/);
        await expect(component.getByTestId('scene')).toHaveScreenshot('ContextDialog-left.png');
        await dialog.getByText('Dialog content').click();
        await expect(dialog).not.toHaveClass(/context-dialog_hiding/);
        await expect(closes).toHaveValue('0');
        await page.mouse.click(1, 1);
        await expect(dialog).toBeHidden();
        await expect(closes).toHaveValue('1');
    });
});
