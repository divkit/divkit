import { expect, test, type Page } from '@playwright/test';
import {
    addChild, branches, canvas, loadCard, longList, openEditor, pair, preview,
    rootItems, rows, selectOnCanvas, text, textProperty, treeAction
} from './helpers';

async function expectPair(page: Page, first: string) {
    await expect(rows(page)).toHaveCount(2);
    await expect(preview(page, first)).toBeVisible();
    await expect(preview(page, 'B')).toBeVisible();
    expect(await rootItems(page)).toMatchObject([{ items: [text(first), text('B')] }]);
}

test.describe('Visual editor', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    test('A01 text survives a change of selection and can be selected on the canvas', { tag: '@P0' }, async({ page }) => {
        const original = await rootItems(page);
        await rows(page).click();
        await page.locator('.new-component').getByText('Text', { exact: true }).click();

        const value = 'Hello from the editor';
        await textProperty(page).fill(value);
        await rows(page).first().click();
        await expect(rows(page).first()).toHaveClass(/tree-leaf_selected/);
        await expect(preview(page, value)).toBeVisible();
        expect(await rootItems(page)).toMatchObject([...original, text(value)]);

        await selectOnCanvas(page, value);
        await expect(textProperty(page)).toHaveText(value);
    });

    test('A05 canvas and tree target siblings inside a collapsed branch', async({ page }) => {
        await loadCard(page, branches());
        const right = rows(page, 'Container').last();
        await right.getByLabel('Collapse').click();
        await expect(rows(page)).toHaveCount(2);
        await selectOnCanvas(page, 'C');
        await expect(textProperty(page)).toHaveText('C');
        await right.getByLabel('Expand').click();
        await rows(page).nth(3).click();
        await textProperty(page).fill('X');

        await expect(preview(page, 'C')).toBeVisible();
        await expect(preview(page, 'X')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([
            { items: [text('A'), text('B')] }, { items: [text('C'), text('X')] }
        ]);
    });

    test('A06 keyboard navigation scrolls the selected tree row into view', async({ page }) => {
        await loadCard(page, longList());
        const labels = rows(page);
        await labels.first().click();
        await expect(labels.last()).not.toBeInViewport();
        const count = await labels.count();
        for (let i = 1; i < count; i++) {
            await page.keyboard.press('ArrowDown');
        }
        await expect(labels.last()).toBeInViewport();
        await expect(textProperty(page)).toHaveText('Row 31');
        await textProperty(page).fill('Last');
        expect((await rootItems(page))[0].items.at(-1)).toMatchObject(text('Last'));
    });

    test('A07 clicking outside the card clears the delete target', async({ page }) => {
        await loadCard(page, canvas());
        const before = await rootItems(page);
        await selectOnCanvas(page, 'A');
        await expect(textProperty(page)).toHaveText('A');
        await page.locator('.renderer').click({ position: { x: 5, y: 5 } });
        await expect(textProperty(page)).toHaveCount(0);
        await expect(page.locator('.tree-leaf_selected')).toHaveCount(0);
        await page.keyboard.press('Delete');
        await expect(preview(page, 'A')).toBeVisible();
        await expect(preview(page, 'B')).toBeVisible();
        expect(await rootItems(page)).toEqual(before);
    });

    test('A08 temporary hover highlights do not redirect property edits', async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await rows(page).last().hover();
        const highlights = page.locator('.renderer__highlight');
        await expect(highlights).toHaveCount(2);
        await textProperty(page).hover();
        await expect(highlights).toHaveCount(1);
        await textProperty(page).fill('X');
        await expectPair(page, 'X');
    });

    test('A10 undo restores a custom component and its shadow content', async({ page }) => {
        const label = page.locator('.renderer__content custom-card');
        const shadowText = () => label.evaluate(element => element.shadowRoot?.textContent);
        const before = await rootItems(page);
        await expect(label).toBeVisible();
        expect(await shadowText()).toBe('hi, i\'m custom card');
        await rows(page, 'Custom (custom_card)').click();
        await page.keyboard.press('Delete');
        await expect(label).toHaveCount(0);
        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(label).toBeVisible();
        expect(await shadowText()).toBe('hi, i\'m custom card');
        expect(await rootItems(page)).toEqual(before);
    });

    test('B01 a component can be added, undone and restored', { tag: '@P0' }, async({ page }) => {
        const original = await rootItems(page);
        const gallery = rows(page, 'Gallery');
        await page.locator('.new-component').getByText('Gallery', { exact: true }).click();
        await expect(gallery).toBeVisible();
        const added = await rootItems(page);
        expect(added).toMatchObject([...original, { type: 'gallery' }]);

        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(gallery).toHaveCount(0);
        expect(await rootItems(page)).toEqual(original);

        await page.getByRole('button', { name: /^Redo/ }).click();
        await expect(gallery).toBeVisible();
        expect(await rootItems(page)).toEqual(added);
    });

    test('B02 undo restores a deleted subtree at its original index', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, branches());
        const original = await rootItems(page);
        await treeAction(page, rows(page, 'Container').first(), 'Remove');
        await expect(preview(page, 'A')).toHaveCount(0);
        await expect(preview(page, 'B')).toHaveCount(0);
        await expect(preview(page, 'C')).toBeVisible();
        await expect(preview(page, 'D')).toBeVisible();
        expect(await rootItems(page)).toEqual([original[1]]);

        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(preview(page, 'A')).toBeVisible();
        await expect(preview(page, 'B')).toBeVisible();
        expect(await rootItems(page)).toEqual(original);
    });

    test('B04 the tree menu adds a child to the requested parent', async({ page }) => {
        await loadCard(page, branches());
        await addChild(page, rows(page, 'Container').last(), 'Text');
        await textProperty(page).fill('X');
        await expect(rows(page).nth(4)).toHaveClass(/tree-leaf_selected/);
        await expect(preview(page, 'X')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([
            { items: [text('A'), text('B')] }, { items: [text('C'), text('D'), text('X')] }
        ]);
    });

    test('B05 a duplicated subtree can be edited independently', async({ page }) => {
        await loadCard(page, pair());
        await treeAction(page, rows(page, 'Container'), 'Duplicate component');
        await rows(page).nth(2).click();
        await textProperty(page).fill('X');
        expect(await rootItems(page)).toMatchObject([
            { items: [text('A'), text('B')] }, { items: [text('X'), text('B')] }
        ]);
        await treeAction(page, rows(page, 'Container').first(), 'Remove');
        await expectPair(page, 'X');
    });

    test('B07 keyboard history traverses property and tree commands in order', async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await textProperty(page).fill('X');
        await rows(page).last().click();
        await page.keyboard.press('Delete');
        await expect(preview(page, 'B')).toHaveCount(0);

        await page.keyboard.press('ControlOrMeta+z');
        await expectPair(page, 'X');
        await page.keyboard.press('ControlOrMeta+z');
        await expectPair(page, 'A');
        await page.keyboard.press('ControlOrMeta+Shift+z');
        await expectPair(page, 'X');
    });

    test('B08 deleting the first row transfers property editing to its sibling', async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await page.keyboard.press('Delete');
        await expect(textProperty(page)).toHaveText('B');
        await textProperty(page).fill('X');
        await expect(preview(page, 'X')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([{ items: [text('X')] }]);
    });

    test('G01 the preview and palette theme controls stay in sync', async({ page }) => {
        const light = page.getByRole('radio', { name: 'Light theme' });
        const dark = page.getByRole('radio', { name: 'Dark theme' });

        await page.getByRole('button', { name: 'Light theme' }).click();
        await expect(dark).toBeChecked();

        await light.check();
        await expect(page.getByRole('button', { name: 'Light theme' })).toBeVisible();
    });
});
