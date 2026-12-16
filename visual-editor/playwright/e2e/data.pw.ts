import { expect, test, type Page } from '@playwright/test';
import { card, getValue, loadCard, openCode, openEditor, pair, preview, rootItems, rows, text } from './helpers';

const translation = { type: 'string', name: 'tanker_props_width', value: '#{tanker/props.width}' };
const reference = '@{tanker_props_width}';

function translatedPair(second: string) {
    const doc = card([{ type: 'container', items: [text(reference), text(second), text('Control')] }]);
    return { card: { ...doc.card, variables: [translation] } };
}

async function variables(page: Page, name: string) {
    const list = (await getValue(page)).card.variables ?? [];
    return list.filter((variable: { name: string }) => variable.name === name);
}

function showPanel(page: Page, panel: 'custom-variables' | 'timers') {
    return page.evaluate(item => window.editor.setLayout([
        { items: [item] },
        { items: ['preview'] },
        { items: ['component-props:code'] }
    ]), panel);
}

test.describe('Variables and timers', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    test('H01 selecting a Tanker suggestion binds the text to the preview locale', async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await page.getByRole('checkbox', { name: 'Tanker' }).check();
        const property = page.locator('.text-prop_disabled-clickable');
        await property.click();
        await page.locator('.tanker2-dialog__input').fill('props.wid');
        await page.locator('.tanker2-dialog__key').filter({ hasText: 'props.width' }).click();

        await expect(preview(page, 'Ширина')).toBeVisible();
        await expect(property).toHaveText('Ширина');
        await page.getByRole('combobox', { name: 'Preview settings' }).click();
        await page.getByRole('button', { name: 'EN', exact: true }).click();
        await expect(preview(page, 'Width')).toBeVisible();
        await expect(property).toHaveText('Width');
        await expect(preview(page, 'B')).toBeVisible();
        expect((await rootItems(page))[0].items).toMatchObject([text(reference), text('B')]);
        expect(await variables(page, translation.name)).toEqual([translation]);
        expect(await page.evaluate(() => window.editor.getCard().meta?.tanker?.['props.width']))
            .toEqual({ ru: 'Ширина', en: 'Width' });
    });

    test('H02 editing a shared variable updates both previews without replacing expressions', async({ page }) => {
        const items = [text('A @{greeting}'), text('B @{greeting}')];
        const doc = card([{ type: 'container', items }]);
        const variable = { name: 'greeting', type: 'string', value: 'before' };
        await loadCard(page, { card: { ...doc.card, variables: [variable] } });
        await showPanel(page, 'custom-variables');
        await expect(preview(page, 'A before')).toBeVisible();
        await page.locator('.custom-variables__name').filter({ hasText: 'greeting' }).click();
        await page.getByRole('textbox', { name: 'Value', exact: true }).fill('after');
        await expect(preview(page, 'A after')).toBeVisible();
        await expect(preview(page, 'B after')).toBeVisible();
        expect(await variables(page, variable.name)).toEqual([{ ...variable, value: 'after' }]);
        expect((await rootItems(page))[0].items).toMatchObject(items);
    });

    test('H04 importing a Tanker reference fetches its missing metadata', async({ page }) => {
        const metadata = () => page.evaluate(() => window.editor.getCard().meta?.tanker?.['props.width']);
        expect(await metadata()).toBeUndefined();
        await loadCard(page, translatedPair('B'));
        await expect(preview(page, 'Ширина')).toBeVisible();
        expect(await metadata()).toEqual({ ru: 'Ширина', en: 'Width' });
        await rows(page).first().click();
        await expect(page.getByRole('checkbox', { name: 'Tanker' })).toBeChecked();
        await expect(page.locator('.text-prop_disabled-clickable')).toHaveText('Ширина');
    });

    test('H05 the shared Tanker variable survives until its last user is removed', async({ page }) => {
        await loadCard(page, translatedPair(reference));
        await expect(preview(page, 'Ширина')).toHaveCount(2);
        const nodes = rows(page);
        await nodes.first().click();
        await page.keyboard.press('Delete');
        await expect(preview(page, 'Ширина')).toBeVisible();
        expect(await variables(page, translation.name)).toEqual([translation]);
        await nodes.first().click();
        await page.keyboard.press('Delete');
        await expect(preview(page, 'Ширина')).toHaveCount(0);
        await expect(preview(page, 'Control')).toBeVisible();
        await expect.poll(() => variables(page, translation.name)).toEqual([]);
    });

    test('H06 undo restores the source variable after removing its last reference', async({ page }) => {
        await rows(page).click();
        const source = await variables(page, 'test');
        expect(source).toMatchObject([{ value: { mailCount: 123 } }]);
        await page.getByRole('button', { name: /who is calling 123/ }).click();
        const input = page.locator('.expression2-dialog__content .cm-content');
        await input.press('ControlOrMeta+a');
        await page.keyboard.insertText('No calls');
        await expect(preview(page, 'No calls')).toBeVisible();
        await page.keyboard.press('Escape');
        await expect.poll(() => variables(page, 'test')).toEqual([]);

        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(page.locator('.renderer__content')).toContainText('who is calling 123');
        expect(await variables(page, 'test')).toEqual(source);
    });

    test('H07 undoing timer deletion restores order and the end action on the right timer', async({ page }) => {
        const timers = [{ id: 'first', duration: 100 }, { id: 'second', duration: 200 }];
        await loadCard(page, { card: { ...pair().card, timers } });
        await showPanel(page, 'timers');
        const ids = page.locator('.timers__id');
        await ids.first().click();
        const end = page.locator('.timers__form-row').filter({ hasText: 'End actions' });
        await end.getByText('Add action').click();
        await expect(end.locator('.actions2-item')).toBeVisible();
        await page.clock.setFixedTime(new Date(Date.now() + 11_000));
        await page.locator('.timers__delete').first().click();
        await expect(ids).toHaveText(['second']);
        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(ids).toHaveText(['first', 'second']);
        await openCode(page);

        const restored = (await getValue(page)).card.timers;
        expect(restored).toEqual([
            { ...timers[0], end_actions: [expect.objectContaining({ log_id: 'action_id' })] },
            timers[1]
        ]);
        await expect(page.locator('.text-editor .cm-content')).not.toContainText('__id');
    });
});
