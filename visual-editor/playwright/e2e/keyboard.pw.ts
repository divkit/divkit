import { expect, test } from '@playwright/test';
import { box } from './geometry';
import {
    canvas, card, loadCard, openEditor, pair, preview, rootItems, rows, selectOnCanvas, text, textProperty, treeAction
} from './helpers';

test.describe('Keyboard focus and clipboard', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    test('E01 deleting text in a pasted component does not delete the component', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, card([text('A')]));
        await rows(page).click();
        await page.keyboard.press('ControlOrMeta+c');
        await page.keyboard.press('ControlOrMeta+v');
        await expect(preview(page, 'A')).toHaveCount(2);
        const input = textProperty(page);
        await input.press('ControlOrMeta+a');
        await page.keyboard.press('Backspace');
        await page.keyboard.insertText('D');
        await expect(preview(page, 'D')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([text('A'), text('D')]);

        await rows(page).last().click();
        await page.keyboard.press('Delete');
        await expect(preview(page, 'D')).toHaveCount(0);
        await expect(preview(page, 'A')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([text('A')]);
    });

    test('E02 the tree menu can paste a canvas selection into a different branch', async({ page }) => {
        const doc = canvas();
        doc.card.states[0].div.items.push({ type: 'container', items: [text('C')], margins: { top: 260 } });
        await loadCard(page, doc);
        await selectOnCanvas(page, 'A');
        await page.keyboard.press('ControlOrMeta+c');
        await treeAction(page, rows(page, 'Container'), 'Paste component');
        await expect(preview(page, 'A')).toHaveCount(2);
        await expect(rows(page).last()).toHaveClass(/tree-leaf_selected/);
        await expect(textProperty(page)).toHaveText('A');
        expect(await rootItems(page)).toMatchObject([text('A'), text('B'), { items: [text('C'), text('A')] }]);
    });

    test('E06 arrows reorder on the canvas and navigate in the tree', async({ page }) => {
        await loadCard(page, pair());
        await selectOnCanvas(page, 'B');
        await page.keyboard.press('ArrowUp');
        const reordered = [{ items: [text('B'), text('A')] }];
        expect(await rootItems(page)).toMatchObject(reordered);
        const a = await box(preview(page, 'A'));
        const b = await box(preview(page, 'B'));
        expect(b.y).toBeLessThan(a.y);

        await rows(page).first().click();
        await page.keyboard.press('ArrowDown');
        await expect(textProperty(page)).toHaveText('A');
        expect(await rootItems(page)).toMatchObject(reordered);
    });

    test('E10 delete immediately after adding a component removes only the addition', async({ page }) => {
        await loadCard(page, canvas());
        const before = await rootItems(page);
        await page.locator('.new-component').getByText('Text', { exact: true }).click();
        await expect(rows(page)).toHaveCount(3);
        await page.keyboard.press('Delete');
        await expect(rows(page)).toHaveCount(2);
        expect(await rootItems(page)).toEqual(before);
    });
});
