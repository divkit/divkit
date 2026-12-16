import { expect, test, type Page } from '@playwright/test';
import { card, getValue, loadCard, openCode, openEditor, pair, preview, text, textProperty } from './helpers';
import { png } from './image';

test.describe('Inline text editing', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    async function edit(page: Page, value: string) {
        await expect(preview(page, value)).toBeVisible();
        await preview(page, value).dblclick({ force: true });
        const content = page.locator('.inplace-editor__content');
        await expect(content).toBeVisible();
        return content;
    }

    async function commit(page: Page) {
        await page.locator('.inplace-editor__content').press('ControlOrMeta+Enter');
        await expect(page.locator('.inplace-editor-dialog')).toHaveCount(0);
    }

    async function firstText(page: Page) {
        return (await getValue(page)).card.states[0].div.items[0];
    }

    test('F01 inline editing commits one text to the canvas, properties and export', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, pair());
        const content = await edit(page, 'A');
        await content.fill('Updated');
        await commit(page);

        await expect(preview(page, 'Updated')).toBeVisible();
        await expect(textProperty(page)).toHaveText('Updated');
        expect((await firstText(page)).items).toMatchObject([text('Updated'), text('B')]);
    });

    test('F02 underline survives reopening and only applies to the selected word', async({ page }) => {
        const phrase = 'one two three';
        await loadCard(page, card([text(phrase)]));
        const content = await edit(page, phrase);
        await content.press('Home');
        for (let i = 0; i < 4; i++) {
            await content.press('ArrowRight');
        }
        for (let i = 0; i < 3; i++) {
            await content.press('Shift+ArrowRight');
        }
        await page.getByRole('button', { name: 'Underline' }).click();
        await commit(page);

        expect((await firstText(page)).ranges).toMatchObject([{ start: 4, end: 7, underline: 'single' }]);
        await expect(preview(page, 'two')).toHaveCSS('text-decoration-line', 'underline');
        await expect(preview(page, 'one')).toHaveCSS('text-decoration-line', 'none');
        await edit(page, 'one');
        await expect(content.getByText('two', { exact: true })).toHaveCSS('text-decoration-line', 'underline');
    });

    test('F03 inline undo and redo stay local until the edit is committed', async({ page }) => {
        await loadCard(page, pair());
        const content = await edit(page, 'A');
        await content.press('ControlOrMeta+a');
        await page.keyboard.insertText('X');
        await page.keyboard.insertText('Y');
        await expect(content).toHaveText('XY');
        await content.press('ControlOrMeta+z');
        await expect(content).toHaveText('X');
        await content.press('ControlOrMeta+Shift+z');
        await expect(content).toHaveText('XY');
        expect((await firstText(page)).items[0].text).toBe('A');

        await commit(page);
        await expect(preview(page, 'XY')).toBeVisible();
        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(preview(page, 'A')).toBeVisible();
        expect((await firstText(page)).items[0].text).toBe('A');
    });

    test('F06 inline editing preserves a variable binding and its live value', async({ page }) => {
        const doc = card([text('@{caption}')]);
        const withCaption = (value: string) => ({
            card: { ...doc.card, variables: [{ name: 'caption', type: 'string', value }] }
        });
        await loadCard(page, withCaption('Before'));
        const content = await edit(page, 'Before');
        await expect(content).not.toHaveAttribute('contenteditable', 'true');
        await page.keyboard.insertText('Replacement');
        await page.keyboard.press('Escape');
        await expect(page.locator('.inplace-editor-dialog')).toHaveCount(0);
        expect((await firstText(page)).text).toBe('@{caption}');

        await loadCard(page, withCaption('After'));
        await expect(preview(page, 'After')).toBeVisible();
    });

    test('F07 editing a button label changes the instance and preserves its template', async({ page }) => {
        await loadCard(page, pair());
        await page.getByRole('group').getByText('Button', { exact: true }).click();
        const before = await getValue(page);
        const content = await edit(page, 'Hello');
        await content.fill('Continue');
        await commit(page);
        await expect(preview(page, 'Continue')).toBeVisible();
        await expect(textProperty(page)).toHaveText('Continue');

        await openCode(page);
        await expect(page.locator('.cm-content')).toContainText('Continue');
        const after = await getValue(page);
        expect(after.card.states[0].div.items.at(-1)).toMatchObject({ type: '_template_button', text: 'Continue' });
        expect(after.templates._template_button).toEqual(before.templates._template_button);
    });

    test('F08 editing an inline link preserves its range and reopens the new URL', async({ page }) => {
        const oldUrl = 'https://example.org/old';
        const newUrl = 'https://example.org/new';
        const range = { start: 4, end: 7, actions: [{ log_id: 'link', url: oldUrl }] };
        await loadCard(page, card([{ ...text('one two three'), ranges: [range] }]));
        const content = await edit(page, 'one');
        const link = content.locator('.inplace-editor__link');
        await link.click();
        const url = page.locator('.link2-dialog__input');
        await expect(url).toHaveValue(oldUrl);
        await url.fill(newUrl);
        await url.press('Enter');
        await expect(url).toBeHidden();
        await commit(page);

        expect((await firstText(page)).ranges).toMatchObject([{ start: 4, end: 7, actions: [{ url: newUrl }] }]);
        await edit(page, 'one');
        await expect(link).toHaveText('two');
        await link.click();
        await expect(url).toHaveValue(newUrl);
    });

    test('F09 inserting an inline image preserves its position and makes it editable again', async({ page }) => {
        const file = await png(page);
        const src = 'data:image/png;base64,' + file.buffer.toString('base64');
        await loadCard(page, card([text('left right')]));
        const content = await edit(page, 'left right');
        await content.press('Home');
        for (let i = 0; i < 4; i++) {
            await content.press('ArrowRight');
        }
        await page.getByRole('button', { name: 'Image', exact: true }).click();
        await page.locator('.file2-dialog__file').setInputFiles(file);
        const image = page.locator('.file2-dialog__image-preview');
        await expect(image).toBeVisible();
        await page.keyboard.press('Escape');
        await expect(image).toBeHidden();
        await commit(page);

        expect((await firstText(page)).images).toMatchObject([{ start: 4, url: src }]);
        await expect(page.locator('.renderer__content img')).toBeVisible();
        await edit(page, 'left');
        await content.locator('.inplace-editor__image').click();
        await expect(image).toHaveAttribute('src', src);
    });
});
