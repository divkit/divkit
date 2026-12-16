import { expect, test, type Page } from '@playwright/test';
import { box, closeSettings, dragBy, renderedText, resetZoom, viewportSettings } from './geometry';
import { branches, canvas, card, loadCard, openEditor, pair, preview, rootItems, rows, selectOnCanvas, text, textProperty } from './helpers';

test.describe('Canvas gestures', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    async function undo(page: Page) {
        await page.getByRole('button', { name: /^Undo/ }).click();
    }

    test('D01 dragging above the first tree row reorders the preview and properties', async({ page }) => {
        await loadCard(page, pair());
        const texts = rows(page);
        await texts.nth(1).dragTo(texts.first(), { targetPosition: { x: 50, y: 3 } });

        expect((await rootItems(page))[0].items).toMatchObject([text('B'), text('A')]);
        await expect.poll(async() => (await box(preview(page, 'B'))).y).toBeLessThan((await box(preview(page, 'A'))).y);
        await texts.first().click();
        await expect(textProperty(page)).toHaveText('B');
    });

    test('D02 dropping on a container in the tree moves and selects the child', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, branches());
        await rows(page).nth(1).dragTo(rows(page, 'Container').nth(1));

        expect(await rootItems(page)).toMatchObject([
            { items: [text('A')] },
            { items: [text('B'), text('C'), text('D')] }
        ]);
        await expect(preview(page, 'B')).toBeVisible();
        await expect(textProperty(page)).toHaveText('B');
        expect((await box(preview(page, 'B'))).x).toBe((await box(preview(page, 'C'))).x);
    });

    test('D03 dragging a new text to free canvas space sets its margins', async({ page }) => {
        await loadCard(page, canvas());
        await resetZoom(page);
        const target = page.locator('.renderer__content');
        const targetPosition = { x: 150, y: 320 };
        await page.getByRole('group').getByText('Text', { exact: true }).dragTo(target, { targetPosition });

        const children = await rootItems(page);
        expect(children).toHaveLength(3);
        expect(children[2]).toMatchObject({ ...text('text'), margins: { left: 130, top: 300 } });
        const origin = await box(target);
        const inserted = await box(renderedText(page, 'text'));
        expect(inserted.x - origin.x).toBeCloseTo(children[2].margins.left, 0);
        expect(inserted.y - origin.y).toBeCloseTo(children[2].margins.top, 0);
    });

    test('D05 moving a text and undoing restores its coordinates and margins', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, canvas());
        await resetZoom(page);
        const a = renderedText(page, 'A');
        const b = renderedText(page, 'B');
        const before = await rootItems(page);
        const start = await box(a);
        const other = await box(b);
        await dragBy(page, a, 34, 36);

        expect(await rootItems(page)).toMatchObject([before[1], { ...text('A'), margins: { left: 74, top: 96 } }]);
        await expect.poll(() => a.boundingBox()).toEqual({ ...start, x: start.x + 34, y: start.y + 36 });
        await expect.poll(() => page.locator('.renderer__highlight').boundingBox()).toEqual(await box(a));
        await undo(page);
        expect(await rootItems(page)).toEqual(before);
        await expect.poll(() => a.boundingBox()).toEqual(start);
        expect(await box(b)).toEqual(other);
    });

    test('D07 Escape cancels an active drag and releases the canvas', async({ page }) => {
        await loadCard(page, canvas());
        const a = renderedText(page, 'A');
        const start = await box(a);
        const before = await rootItems(page);
        await page.mouse.move(start.x + 10, start.y + 10);
        await page.mouse.down();
        await page.mouse.move(start.x + 70, start.y + 70, { steps: 8 });
        const clone = page.locator('.renderer__component-clone');
        await expect(clone).toBeVisible();
        await page.keyboard.press('Escape');
        await page.mouse.up();

        await expect(clone).toHaveCount(0);
        expect(await box(a)).toEqual(start);
        expect(await rootItems(page)).toEqual(before);
        await selectOnCanvas(page, 'B');
        await expect(textProperty(page)).toHaveText('B');
    });

    test('D08 dragging a parent onto its descendant leaves the subtree editable', async({ page }) => {
        await loadCard(page, card([{
            type: 'container',
            items: [{ type: 'container', items: [text('A'), text('B')] }, text('C')]
        }, text('D')]));
        const before = await rootItems(page);
        const containers = rows(page, 'Container');
        await containers.first().dragTo(containers.nth(1));
        expect(await rootItems(page)).toEqual(before);

        await selectOnCanvas(page, 'B');
        await textProperty(page).fill('Edited');
        await expect(preview(page, 'Edited')).toBeVisible();
        expect((await rootItems(page))[0].items[0].items[1].text).toBe('Edited');
    });

    test('D09 resizing at half zoom changes both dimensions in document units', async({ page }) => {
        await loadCard(page, canvas());
        const before = await rootItems(page);
        const settings = await viewportSettings(page);
        const zoom = settings.getByRole('spinbutton');
        await zoom.fill('50');
        await zoom.press('Enter');
        await closeSettings(page);
        await expect(page.locator('.renderer__container')).toHaveCSS('--scale', '0.5');
        await selectOnCanvas(page, 'A');
        await dragBy(page, page.locator('.renderer__highlight-border-bottom-right'), 14, 12);
        await resetZoom(page);

        const after = await rootItems(page);
        expect(after[0]).toMatchObject({ width: { value: 108 }, height: { value: 74 } });
        expect(after[1]).toEqual(before[1]);
        const resized = await box(renderedText(page, 'A'));
        expect(resized).toMatchObject({ width: 108, height: 74 });
        await expect.poll(() => page.locator('.renderer__highlight').boundingBox()).toEqual(resized);
    });

    test('D10 dragging a tree child onto free canvas space changes its parent until undo', async({ page }) => {
        await loadCard(page, branches());
        await resetZoom(page);
        const before = await rootItems(page);
        await rows(page).first().dragTo(page.locator('.renderer__content'), {
            targetPosition: { x: 100, y: 280 }
        });
        expect(await rootItems(page)).toMatchObject([
            { items: [text('B')] }, before[1], { ...text('A'), margins: { left: 80, top: 260 } }
        ]);
        expect((await box(preview(page, 'A'))).y).toBeGreaterThan((await box(preview(page, 'B'))).y);
        await undo(page);
        expect(await rootItems(page)).toEqual(before);
        expect((await box(preview(page, 'A'))).y).toBeLessThan((await box(preview(page, 'B'))).y);
    });

    test('D11 moving a canvas child between siblings in a different container', async({ page }) => {
        await loadCard(page, branches());
        const b = renderedText(page, 'B');
        const source = await box(b);
        const target = await box(renderedText(page, 'D'));
        await page.mouse.move(source.x + 10, source.y + source.height / 2);
        await page.mouse.down();
        await page.mouse.move(target.x + 10, target.y, { steps: 10 });
        const marker = page.locator('.renderer__drag-target');
        await expect(marker).toHaveCount(1);
        await page.mouse.up();

        await expect(marker).toHaveCount(0);
        expect(await rootItems(page)).toMatchObject([
            { items: [text('A')] }, { items: [text('C'), text('B'), text('D')] }
        ]);
        await rows(page).nth(2).click();
        await expect(textProperty(page)).toHaveText('B');
        const moved = await box(b);
        expect(moved.x).toBe(target.x);
        expect(moved.y).toBeGreaterThan((await box(renderedText(page, 'C'))).y);
        expect(moved.y).toBeLessThan((await box(renderedText(page, 'D'))).y);
    });

    test('D12 Shift snaps rotation to a quarter turn and undo restores orientation', async({ page }) => {
        await loadCard(page, canvas());
        const a = renderedText(page, 'A');
        const start = await box(a);
        await selectOnCanvas(page, 'A');
        await page.locator('.renderer__highlight-border-rotate').hover();
        await page.keyboard.down('Shift');
        await page.mouse.down();
        await page.mouse.move(start.x + start.width + 20, start.y + start.height / 2 + 5, { steps: 8 });
        await page.mouse.up();
        await page.keyboard.up('Shift');

        expect((await rootItems(page))[0].transform.rotation).toBe(90);
        await expect(page.locator('.renderer__highlight-border')).toHaveCSS('transform', 'matrix(0, 1, -1, 0, 0, 0)');
        expect((await box(a)).width).toBeCloseTo(start.height, 0);
        await undo(page);
        await expect.poll(() => a.boundingBox()).toEqual(start);
        expect((await rootItems(page))[0].transform).toBeUndefined();
    });
});
