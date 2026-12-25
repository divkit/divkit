import { expect, test, type Page } from '../test';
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

    test('D13 dragging an only child into its ancestor preserves the destination through undo and redo', async({ page }) => {
        const child = text('Moved');
        const original = [{ type: 'container', items: [{ type: 'container', items: [child] }] }];
        const moved = [{ type: 'container', items: [child] }];
        await loadCard(page, card(original));
        await rows(page).dragTo(rows(page, 'Container').first());

        expect(await rootItems(page)).toEqual(moved);
        await expect(preview(page, 'Moved')).toBeVisible();
        await undo(page);
        expect(await rootItems(page)).toEqual(original);
        await page.getByRole('button', { name: /^Redo/ }).click();
        expect(await rootItems(page)).toEqual(moved);
    });

    test('D14 dragging to a later grid cell uses the final cell index', async({ page }) => {
        const children = ['A', 'B', 'C'].map(value => ({
            ...text(value),
            width: { type: 'fixed', value: 80 },
            height: { type: 'fixed', value: 40 }
        }));
        await loadCard(page, card([{ type: 'grid', column_count: 3, items: children }]));
        const first = await box(renderedText(page, 'A'));
        const last = await box(renderedText(page, 'C'));
        await page.mouse.move(first.x + 10, first.y + first.height / 2);
        await page.mouse.down();
        await page.mouse.move(last.x + 10, last.y + last.height / 2, { steps: 10 });
        await expect(page.locator('.renderer__drag-target')).toHaveText('3');
        await page.mouse.up();
        expect((await rootItems(page))[0].items).toEqual([children[1], children[2], children[0]]);
    });

    test('D15 keyboard movement down uses the next final sibling position', async({ page }) => {
        const children = ['A', 'B', 'C'].map(text);
        await loadCard(page, card([{ type: 'container', items: children }]));
        await selectOnCanvas(page, 'A');
        await page.keyboard.press('ArrowDown');
        expect((await rootItems(page))[0].items).toEqual([children[1], children[0], children[2]]);
    });

    for (const [id, origin] of [['D16', 'canvas'], ['D17', 'tree']]) {
        test(`${id} dragging a nested text from the ${origin} to a grid cell uses the marked index`, async({ page }) => {
            const [a, b, c] = ['A', 'B', 'C'].map(value => ({
                ...text(`Grid cell ${value}`),
                width: { type: 'fixed', value: 80 },
                height: { type: 'fixed', value: 40 }
            }));
            const grid = { type: 'grid', column_count: 3 };
            await loadCard(page, card([{ ...grid, items: [{ type: 'container', items: [a] }, b, c] }]));
            const last = await box(renderedText(page, c.text));
            const source = await box(origin === 'canvas' ? renderedText(page, a.text) : rows(page).first());
            await page.mouse.move(source.x + source.width / 2, source.y + source.height / 2);
            await page.mouse.down();
            await page.mouse.move(last.x + 10, last.y + last.height / 2, { steps: 10 });
            await expect(page.locator('.renderer__drag-target')).toHaveText('3');
            await page.mouse.up();

            expect(await rootItems(page)).toEqual([{ ...grid, items: [b, c, a] }]);
        });
    }
});
