import { expect, test, type Page } from '@playwright/test';
import { box, closeSettings, dragBy, renderedText, resetZoom, viewportSettings } from './geometry';
import { canvas, card, getValue, loadCard, openEditor, preview, rootItems, selectOnCanvas, text, textProperty } from './helpers';

test.describe('Preview settings', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    function root(page: Page) {
        return page.locator('.renderer__content .renderer__divkit-node').first();
    }

    async function palette(page: Page) {
        const { variables } = (await getValue(page)).card;
        return variables.find((variable: { name: string }) => variable.name === 'local_palette').value;
    }

    test('G02 changing the light background leaves the dark palette intact', async({ page }) => {
        const before = await palette(page);
        const primary = page.locator('.palette-item').first();
        await expect(primary.locator('.palette-item__name')).toHaveValue('Primary background');
        await primary.getByRole('textbox', { name: 'Color' }).fill('#123456');
        await expect(root(page)).toHaveCSS('background-color', 'rgb(18, 52, 86)');

        await page.getByRole('radio', { name: 'Dark theme' }).check();
        await expect(root(page)).toHaveCSS('background-color', 'rgb(0, 0, 0)');
        await page.getByRole('radio', { name: 'Light theme' }).check();
        await expect(root(page)).toHaveCSS('background-color', 'rgb(18, 52, 86)');
        expect(await palette(page)).toEqual({
            ...before,
            bg_primary: { ...before.bg_primary, light: '#123456' }
        });
    });

    test('G03 assigning a new palette color to text exports its key and renders the color', async({ page }) => {
        await page.getByRole('button', { name: 'Add color' }).click();
        const added = page.locator('.palette-item').last();
        await added.locator('.palette-item__name').fill('Accent');
        await page.getByRole('group').getByText('Text', { exact: true }).click();
        const textColor = page.getByRole('listitem').filter({ hasText: /^Text color/ });
        await textColor.locator('.color-input__preview').click();
        await page.getByRole('button', { name: 'Palette', exact: true }).click();
        await page.getByRole('button', { name: 'Accent', exact: true }).click();
        await page.keyboard.press('Escape');

        await expect(textColor.locator('.color-input__palette-name')).toHaveText('Accent');
        const colors = await palette(page);
        const key = Object.keys(colors).find(id => colors[id].name === 'Accent');
        expect(key).toBeDefined();
        expect((await rootItems(page)).at(-1).text_color).toContain(`local_palette, '${key}', theme`);
        await added.getByRole('textbox', { name: 'Color' }).fill('#123456');
        await expect(preview(page, 'text')).toHaveCSS('color', 'rgb(18, 52, 86)');
    });

    test('G07 safe area emulation changes the root bounds without replacing expressions', async({ page }) => {
        await resetZoom(page);
        const content = root(page);
        const start = await box(content);
        const settings = await viewportSettings(page);
        const safeArea = settings.getByRole('checkbox', { name: 'Safe Area' });
        await safeArea.uncheck();
        await expect.poll(() => content.boundingBox()).toEqual({ ...start, y: start.y - 40, height: start.height + 60 });
        await safeArea.check();
        await closeSettings(page);

        await expect.poll(() => content.boundingBox()).toEqual(start);
        expect((await getValue(page)).card.states[0].div.margins).toMatchObject({
            top: '@{safe_area_top}', bottom: '@{safe_area_bottom}'
        });
    });

    test('G08 RTL reverses horizontal layout while preserving document order and hit testing', async({ page }) => {
        await loadCard(page, card([{
            type: 'container',
            orientation: 'horizontal',
            items: ['A', 'B'].map(label => ({ ...text(label), width: { type: 'fixed', value: 100 } }))
        }]));
        const a = renderedText(page, 'A');
        const b = renderedText(page, 'B');
        expect((await box(a)).x).toBeLessThan((await box(b)).x);
        const settings = await viewportSettings(page);
        await settings.locator('input[name="direction"][value="rtl"]').check();
        await closeSettings(page);

        expect((await box(a)).x).toBeGreaterThan((await box(b)).x);
        await selectOnCanvas(page, 'A');
        await expect(textProperty(page)).toHaveText('A');
        expect((await rootItems(page))[0].items).toMatchObject([text('A'), text('B')]);
    });

    test('G09 a custom viewport keeps hit testing aligned after fitting and resizing a column', async({ page }) => {
        await loadCard(page, canvas());
        await resetZoom(page);
        const settings = await viewportSettings(page);
        await settings.getByText('Custom', { exact: true }).click();
        const dimensions = settings.locator('.viewport-control__custom-viewport').getByRole('spinbutton');
        await expect(dimensions.first()).toBeFocused();
        await dimensions.first().fill('720');
        await dimensions.last().fill('480');
        await dimensions.last().press('Tab');
        await settings.getByRole('button', { name: 'Fit to window' }).click();
        await closeSettings(page);

        const viewport = page.locator('.renderer__content');
        const fitted = await box(viewport);
        const splitter = page.locator('.split-view:not(.split-view_vertical) > .split-view__splitter').first();
        await dragBy(page, splitter, 60, 0);
        await expect.poll(async() => (await box(viewport)).width).toBeLessThan(fitted.width);
        await selectOnCanvas(page, 'B');
        await expect(textProperty(page)).toHaveText('B');
        const selected = await box(renderedText(page, 'B'));
        const border = await box(page.locator('.renderer__highlight-border'));
        expect(border.x + 3).toBeCloseTo(selected.x, 0);
        expect(border.y + 3).toBeCloseTo(selected.y, 0);
        await resetZoom(page);
        expect(await box(viewport)).toMatchObject({ width: 720, height: 480 });
    });
});
