import { expect, type Locator, type Page } from '@playwright/test';

export async function openEditor(page: Page) {
    // The sample card includes external images and an animation.
    await page.route('https://**/*', route => route.abort());
    await page.goto('/');
    await expect(page.locator('.tree')).toBeVisible();
}

export function text(value: string) {
    return { type: 'text', text: value };
}

export function card(items: object[]) {
    return {
        card: {
            log_id: 'div2_sample_card',
            states: [{
                state_id: 0,
                div: {
                    type: 'container',
                    orientation: 'overlap',
                    height: { type: 'fixed', value: 400 },
                    items
                }
            }]
        }
    };
}

export function pair() {
    return card([{ type: 'container', items: [text('A'), text('B')] }]);
}

export function branches() {
    return card([['A', 'B'], ['C', 'D']].map((labels, index) => ({
        type: 'container',
        width: { type: 'fixed', value: 120 },
        margins: { left: 16 + index * 160, top: 40 },
        items: labels.map(text)
    })));
}

export function canvas() {
    return card(['A', 'B'].map((value, index) => ({
        ...text(value),
        width: { type: 'fixed', value: 80 },
        height: { type: 'fixed', value: 50 },
        margins: { left: 40 + index * 140, top: 60 + index * 120 }
    })));
}

export function preview(page: Page, value: string) {
    return page.locator('.renderer__content').getByText(value, { exact: true });
}

export function textProperty(page: Page) {
    return page.getByRole('listitem')
        .filter({ has: page.getByRole('checkbox', { name: 'Tanker' }) })
        .locator('[contenteditable]');
}

export function getValue(page: Page) {
    return page.evaluate(() => JSON.parse(window.editor.getValue()));
}

export async function openCode(page: Page) {
    await page.getByRole('radio', { name: 'Code', exact: true }).check();
    await expect(page.locator('.text-editor .cm-content')).toBeVisible();
}

export async function openProps(page: Page) {
    await page.getByRole('radio', { name: 'Properties', exact: true }).check();
}

export async function replaceCode(page: Page, value: string) {
    const code = page.locator('.text-editor .cm-content');
    await code.focus();
    await code.press('ControlOrMeta+a');
    await page.keyboard.insertText(value);
}

export async function loadCard<T extends { card: { states: object[] } }>(page: Page, doc: T) {
    await openCode(page);
    await replaceCode(page, JSON.stringify(doc, null, 2));
    await expect.poll(async() => (await getValue(page)).card.states).toMatchObject(doc.card.states);
    await openProps(page);
}

export function rows(page: Page, name = 'Text') {
    return page.locator('.tree').getByText(name, { exact: true });
}

export async function selectOnCanvas(page: Page, value: string) {
    // The renderer handles hit testing on an overlay above the text.
    const label = preview(page, value);
    await expect(label).toBeVisible();
    await label.click({ force: true });
}

export async function treeAction(page: Page, row: Locator, action: string) {
    await row.hover();
    await row.getByLabel('Menu', { exact: true }).click();
    await page.locator('.menu').getByText(action, { exact: true }).click();
}

export async function addChild(page: Page, parent: Locator, name: string) {
    await parent.hover();
    await parent.getByLabel('Menu', { exact: true }).click();
    await page.locator('.menu').getByText('Add component', { exact: true }).hover();
    await page.locator('.menu_submenu').getByText(name, { exact: true }).click();
}

export async function rootItems(page: Page) {
    return (await getValue(page)).card.states[0].div.items;
}

export function longList() {
    return card([{ type: 'container', items: Array.from({ length: 32 }, (_, index) => text('Row ' + index)) }]);
}
