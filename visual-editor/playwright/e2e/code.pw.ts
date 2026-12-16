import { expect, test, type Page } from '@playwright/test';
import { box } from './geometry';
import {
    addChild, branches, canvas, card, getValue, loadCard, longList, openCode, openEditor, openProps,
    pair, preview, replaceCode, rootItems, rows, text, textProperty
} from './helpers';

async function expectLayout(page: Page, doc: ReturnType<typeof card>, nested: boolean) {
    await expect(rows(page, 'Container')).toHaveCount(nested ? 1 : 0);
    expect(await rootItems(page)).toEqual(doc.card.states[0].div.items);
    const a = await box(preview(page, 'A'));
    const b = await box(preview(page, 'B'));
    expect(b.y).toBeGreaterThan(a.y);
    if (nested) {
        expect(b.x).toBeCloseTo(a.x);
    } else {
        expect(b.x).toBeGreaterThan(a.x);
    }
}

test.describe('Code and templates', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    test('C01 invalid JSON leaves the last valid card intact until repaired', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, pair());
        await openCode(page);
        const draft = card([{ type: 'container', items: [text('A'), text('C')] }]);
        await replaceCode(page, JSON.stringify(draft).slice(0, -1));
        await expect(page.locator('.cm-content')).toContainText('"C"');
        await expect(preview(page, 'B')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([{ items: [text('A'), text('B')] }]);

        await page.keyboard.insertText('}');
        await expect(preview(page, 'C')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([{ items: [text('A'), text('C')] }]);
        await openProps(page);
        await rows(page).last().click();
        await expect(textProperty(page)).toHaveText('C');
    });

    test('C02 replacing JSON rebuilds tree targets for subsequent property edits', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, pair());
        await loadCard(page, branches());
        await expect(rows(page)).toHaveCount(4);
        await rows(page).nth(3).click();
        await expect(textProperty(page)).toHaveText('D');
        await textProperty(page).fill('Updated');
        await openCode(page);
        await expect(page.locator('.cm-content')).toContainText('"Updated"');
        await expect(preview(page, 'Updated')).toBeVisible();
        await expect(preview(page, 'D')).toHaveCount(0);
        expect(await rootItems(page)).toMatchObject([
            { items: [text('A'), text('B')] }, { items: [text('C'), text('Updated')] }
        ]);
    });

    test('C04 selecting a distant row reveals the corresponding code range', async({ page }) => {
        await loadCard(page, longList());
        await openCode(page);
        const lastLine = page.locator('.cm-line').filter({ hasText: '"Row 31"' });
        await expect(lastLine).not.toBeInViewport();
        await rows(page).last().click();
        await expect(lastLine).toBeInViewport();
        await expect(lastLine).toHaveClass(/cm-select/);
    });

    test('C05 undo and redo a single CodeMirror replacement from the canvas', async({ page }) => {
        await loadCard(page, pair());
        // Consecutive JSON edits merge within a ten-second history window.
        await page.clock.setFixedTime(new Date(Date.now() + 60000));
        await loadCard(page, canvas());
        await expectLayout(page, canvas(), false);
        await page.getByRole('button', { name: /^Undo/ }).click();
        await expectLayout(page, pair(), true);
        await page.getByRole('button', { name: /^Redo/ }).click();
        await expectLayout(page, canvas(), false);
    });

    test('C08 a code click uses the new ranges after a preceding property grows', async({ page }) => {
        await loadCard(page, branches());
        await page.evaluate(() => window.editor.setLayout([
            { items: ['component-tree'] }, { items: ['preview'] }, { items: ['component-props'] }, { items: ['code'] }
        ]));
        await rows(page).first().click();
        const value = 'A much longer string that shifts offsets in the source';
        await textProperty(page).fill(value);
        await expect(page.locator('.cm-content')).toContainText(value);
        await page.locator('.cm-content').getByText('"D"', { exact: true }).click();
        await expect(rows(page).nth(3)).toHaveClass(/tree-leaf_selected/);
        await expect(textProperty(page)).toHaveText('D');
        await textProperty(page).fill('Changed');
        await expect(preview(page, 'Changed')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([
            { items: [text(value), text('B')] }, { items: [text('C'), text('Changed')] }
        ]);
    });

    test('C09 changes to a template update both existing and newly added instances', async({ page }) => {
        const instance = { type: 'headline' };
        await loadCard(page, {
            ...card([instance, { type: 'container', margins: { top: 80 }, items: [text('Body')] }]),
            templates: { headline: text('Title') }
        });
        await addChild(page, rows(page, 'Container'), 'headline');
        await expect(preview(page, 'Title')).toHaveCount(2);
        const doc = await getValue(page);
        doc.templates.headline.text = 'New title';
        await openCode(page);
        await replaceCode(page, JSON.stringify(doc, null, 2));
        await expect(preview(page, 'New title')).toHaveCount(2);
        expect((await getValue(page)).templates).toEqual({ headline: text('New title') });
        expect(await rootItems(page)).toMatchObject([instance, { items: [text('Body'), instance] }]);
    });
});
