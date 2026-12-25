import { expect, test, type Page } from '../test';
import {
    addChild, branches, canvas, card, getValue, loadCard, longList, openEditor, pair, preview,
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

    test('B06 renaming a tab keeps its title action and can be undone', async({ page }) => {
        const tab = {
            title: 'Details',
            title_click_action: { log_id: 'details', url: 'https://example.com' },
            div: text('Tab content')
        };
        await loadCard(page, card([{ type: 'tabs', items: [tab] }]));
        await rows(page, 'Tabs').click();
        await page.locator('.items-list-item').getByText(tab.title, { exact: true }).click();
        await page.locator('.items-list-dialog__content').getByRole('textbox').fill('About');
        await page.keyboard.press('Escape');

        const activeTab = async() => (await rootItems(page))[0].items[0];
        const renamed = { ...tab, title: 'About' };
        await expect.poll(activeTab).toEqual(renamed);
        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect.poll(activeTab).toEqual(tab);
        await page.getByRole('button', { name: /^Redo/ }).click();
        await expect.poll(activeTab).toEqual(renamed);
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

    test('B09 renaming the default state updates its reference in the same history entry', async({ page }) => {
        const summary = { state_id: 'summary', div: text('Summary') };
        const details = { state_id: 'details', div: text('Details') };
        const original = { type: 'state', id: 'panel', default_state_id: 'details', states: [summary, details] };
        const renamed = {
            ...original,
            default_state_id: 'expanded',
            states: [summary, { ...details, state_id: 'expanded' }]
        };
        await loadCard(page, card([original]));
        await rows(page, 'State').click();
        await page.locator('.items-list-item').getByText(details.state_id, { exact: true }).click();
        await page.locator('.items-list-dialog__content').getByRole('textbox').fill('expanded');
        await page.keyboard.press('Escape');

        const component = async() => (await rootItems(page))[0];
        await expect.poll(component).toEqual(renamed);
        const undo = page.getByRole('button', { name: 'Undo — Rename state', exact: true });
        await expect(undo).toBeVisible();
        await undo.click();
        await expect.poll(component).toEqual(original);
        await page.getByRole('button', { name: 'Redo — Rename state', exact: true }).click();
        await expect.poll(component).toEqual(renamed);
    });

    for (const { id, name, component, reduced } of [{
        id: 'B10',
        name: 'Tabs',
        component: {
            type: 'tabs',
            items: [{ title: 'First', div: text('One') }, { title: 'Last', div: text('Two') }]
        },
        reduced: { type: 'tabs', items: [{ title: 'Last', div: text('Two') }] }
    }, {
        id: 'B11',
        name: 'State',
        component: {
            type: 'state',
            states: [{ state_id: 'First', div: text('One') }, { state_id: 'Last', div: text('Two') }]
        },
        reduced: { type: 'state', states: [{ state_id: 'Last', div: text('Two') }] }
    }]) {
        test(`${id} deleting the last item removes the ${name} component in one history step`, async({ page }) => {
            const sibling = text('Unchanged');
            await loadCard(page, card([component, sibling]));
            const row = rows(page, name);
            await row.click();
            const remove = (label: string) => page.locator('.items-list').getByRole('listitem')
                .filter({ has: page.getByRole('button', { name: label, exact: true }) })
                .getByRole('button', { name: 'Delete' });

            await remove('First').click();
            await expect.poll(() => rootItems(page)).toEqual([reduced, sibling]);
            await expect(remove('Last')).toHaveCount(1);
            await remove('Last').click();
            await expect(row).toHaveCount(0);
            await expect.poll(() => rootItems(page)).toEqual([sibling]);

            await page.getByRole('button', { name: /^Undo/ }).click();
            await expect(row).toBeVisible();
            await expect.poll(() => rootItems(page)).toEqual([reduced, sibling]);
            await page.getByRole('button', { name: /^Redo/ }).click();
            await expect(row).toHaveCount(0);
            await expect.poll(() => rootItems(page)).toEqual([sibling]);
        });
    }

    test('B12 a required root tabs component keeps its only tab when editing either list or using Delete', async({ page }) => {
        const state = { type: 'state', states: [{ state_id: 'Only state', div: text('Content') }] };
        const div = { type: 'tabs', items: [{ title: 'Only tab', div: state }] };
        await loadCard(page, { card: { log_id: 'root_tabs', states: [{ state_id: 0, div }] } });
        const items = page.locator('.items-list');
        const remove = items.getByRole('button', { name: 'Delete' });
        await rows(page, 'Root component').click();
        await expect(items.getByRole('button', { name: 'Only tab' })).toBeVisible();
        await expect(remove).toHaveCount(0);

        await rows(page, 'State').click();
        await expect(items.getByRole('button', { name: 'Only state' })).toBeVisible();
        await expect(remove).toHaveCount(0);

        const undo = page.getByRole('button', { name: /^Undo/ });
        const history = await undo.getAttribute('title');
        await page.keyboard.press('Delete');
        expect((await getValue(page)).card.states[0].div).toEqual(div);
        expect(await undo.getAttribute('title')).toBe(history);
        await expect(rows(page, 'State')).toHaveClass(/tree-leaf_selected/);

        const nestedState = rows(page, 'State');
        const menuRemove = page.locator('.menu').getByText('Remove', { exact: true });
        const openMenu = async() => {
            await nestedState.hover();
            await nestedState.getByLabel('Menu', { exact: true }).click();
        };
        await openMenu();
        await expect(menuRemove).toBeVisible();
        await expect(menuRemove).not.toHaveClass(/menu-item_enabled/);

        await rows(page, 'Root component').click();
        await items.getByRole('button', { name: 'Add tab' }).click();
        await expect(items.getByRole('button', { name: 'New tab' })).toBeVisible();
        const [, newTab] = await rootItems(page);
        await openMenu();
        await expect(menuRemove).toHaveClass(/menu-item_enabled/);
        await page.keyboard.press('ControlOrMeta+z');
        await expect.poll(() => rootItems(page)).toEqual(div.items);
        await expect(menuRemove).toBeVisible();
        await expect(menuRemove).not.toHaveClass(/menu-item_enabled/);

        await page.keyboard.press('ControlOrMeta+Shift+z');
        await expect(menuRemove).toHaveClass(/menu-item_enabled/);
        await menuRemove.click();
        await expect(nestedState).toHaveCount(0);
        expect(await rootItems(page)).toEqual([newTab]);
    });

    test('B13 deleting the only item of the default State branch falls back in one history step', async({ page }) => {
        const summary = { state_id: 'summary', div: text('Summary') };
        const details = {
            state_id: 'details',
            div: { type: 'state', id: 'details', states: [{ state_id: 'last', div: text('Last') }] }
        };
        const fallback = { type: 'state', id: 'outer', states: [summary] };
        const original = { ...fallback, states: [details, summary], default_state_id: 'details' };
        await loadCard(page, { card: { log_id: 'root_state', states: [{ state_id: 0, div: original }] } });
        await expect(preview(page, 'Last')).toBeVisible();
        await rows(page, 'State').click();
        const items = page.locator('.items-list');
        await expect(items.getByRole('button', { name: 'last', exact: true })).toBeVisible();
        await items.getByRole('button', { name: 'Delete' }).click();

        const root = async() => (await getValue(page)).card.states[0].div;
        await expect.poll(root).toEqual(fallback);
        await expect(preview(page, 'Summary')).toBeVisible();

        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect.poll(root).toEqual(original);
        await expect(preview(page, 'Last')).toBeVisible();

        await page.getByRole('button', { name: /^Redo/ }).click();
        await expect.poll(root).toEqual(fallback);
        await expect(preview(page, 'Summary')).toBeVisible();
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
