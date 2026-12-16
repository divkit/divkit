import { expect, test, type Page } from '@playwright/test';
import { card, loadCard, openEditor, pair, rootItems, rows, text, textProperty } from './helpers';
import { addImage, expectImage, imageUrl, png } from './image';

function errors(page: Page) {
    return page.evaluate(() => window.editor.getErrors());
}

test.describe('Files, actions and diagnostics', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    test('I02 selecting a small target warning reveals the component and resizing clears the warning', async({ page }) => {
        const size = { type: 'fixed', value: 20 };
        await loadCard(page, card([{
            ...text('A'),
            width: size,
            height: size,
            actions: [{ log_id: 'close', url: 'div-screen://close' }]
        }]));
        const warning = { level: 'warn', message: 'Clickable area too small' };
        const icon = page.locator('.tree').getByLabel('Warnings');
        await expect(icon).toBeVisible();
        await expect.poll(() => errors(page)).toContainEqual(warning);
        const button = page.getByRole('button', { name: 'Errors' });
        await button.click();
        const item = page.locator('.errors-dialog__item').filter({ hasText: warning.message });
        await item.locator('.errors-dialog__select').click();
        await expect(textProperty(page)).toHaveText('A');
        for (const name of ['W', 'H']) {
            await page.getByRole('spinbutton', { name, exact: true }).fill('60');
        }
        await expect(icon).toHaveCount(0);
        await expect.poll(() => errors(page)).not.toContainEqual(warning);
        await button.click();
        await expect(page.locator('.errors-dialog__content')).toBeVisible();
        await expect(item).toHaveCount(0);
    });

    test('I03 an oversized upload is rejected and the same input accepts a small PNG', async({ page }) => {
        const large = await png(page, 700);
        expect(large.buffer.length).toBeGreaterThan(1_000_000);
        await loadCard(page, pair());
        const input = await addImage(page);
        const before = await imageUrl(page);
        await input.setInputFiles(large);
        await expect(page.locator('.file2-dialog__error')).toHaveText('The file is too large');
        expect(await imageUrl(page)).toBe(before);

        const file = await png(page);
        await input.setInputFiles(file);
        await expect(page.locator('.file2-dialog__error')).toHaveCount(0);
        await expectImage(page, 'data:image/png;base64,' + file.buffer.toString('base64'));
    });

    test('I05 a large image remains visible with a warning until its component is removed', async({ page }) => {
        await loadCard(page, pair());
        const file = await png(page, 32);
        const input = await addImage(page);
        await input.setInputFiles(file);
        await expectImage(page, 'data:image/png;base64,' + file.buffer.toString('base64'), 32);
        await page.keyboard.press('Escape');
        const warning = { level: 'warn', message: 'The file is too large' };
        const image = rows(page, 'Image');
        await expect(image.getByLabel('Warnings')).toBeVisible();
        await expect.poll(() => errors(page)).toContainEqual(warning);
        await image.click();
        await page.keyboard.press('Delete');
        await expect(image).toHaveCount(0);
        await expect.poll(() => errors(page)).not.toContainEqual(warning);
    });

    test('I06 a registered action keeps its argument across selection changes', async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await page.getByText('Add action', { exact: true }).click();
        const action = page.locator('.actions2-item');
        await action.click();
        const dialog = page.locator('.actions2-dialog__content');
        const type = dialog.getByRole('combobox');
        await type.click();
        await dialog.getByText('Open', { exact: true }).click();
        const id = dialog.getByRole('textbox', { name: 'ID', exact: true });
        await id.fill('42');
        await page.keyboard.press('Escape');
        await rows(page).last().click();
        await expect(textProperty(page)).toHaveText('B');
        expect((await rootItems(page))[0].items[0].actions).toMatchObject([{ url: 'div-screen://open?id=42' }]);

        await rows(page).first().click();
        await action.click();
        await expect(type).toHaveText('Open');
        await expect(id).toHaveValue('42');
    });

    test('I08 converting a PNG to WebP replaces the exported URL and preserves dimensions', async({ page }) => {
        await loadCard(page, pair());
        const input = await addImage(page);
        const file = await png(page);
        await input.setInputFiles(file);
        await expectImage(page, 'data:image/png;base64,' + file.buffer.toString('base64'));
        const conversion = page.locator('.file2-dialog__conversion');
        await conversion.getByRole('combobox').click();
        await conversion.getByText('webp', { exact: true }).click();
        await conversion.getByRole('button', { name: 'Save' }).click();
        await expect.poll(() => imageUrl(page)).toMatch(/^data:image\/webp;base64,/);
        await expectImage(page, await imageUrl(page));
    });
});
