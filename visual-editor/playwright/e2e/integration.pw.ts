import { expect, test, type Page } from '../test';
import type { Card, DivProEditor } from '../../src/lib';
import { box, dragBy, renderedText, resetZoom } from './geometry';
import {
    canvas, card, getValue, loadCard, openCode, openEditor, pair, preview, replaceCode, rootItems, rows, text, textProperty
} from './helpers';
import { addImage, expectImage, imageUrl, png } from './image';

declare global {
    interface Window {
        DivProEditor: typeof DivProEditor;
        savedCard?: Card;
        uploads: string[];
        finishUpload?: (url: string) => void;
    }
}

function setReadOnly(page: Page, readOnly: boolean) {
    return page.evaluate(value => window.editor.setReadOnly(value), readOnly);
}

function showPanel(page: Page, panel: 'code' | 'component-props') {
    return page.evaluate(item => window.editor.setLayout([
        { items: ['component-tree'] },
        { items: ['preview'] },
        { items: [item] }
    ]), panel);
}

test.describe('Editor API', () => {
    test.beforeEach(async({ page }) => {
        await openEditor(page);
    });

    test('J01 read-only mode prevents text editing, insertion and deletion until unlocked', { tag: '@P0' }, async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await expect(textProperty(page)).toHaveText('A');
        const original = await getValue(page);
        await setReadOnly(page, true);
        await expect(page.locator('.new-component')).toHaveCount(0);
        const locked = page.locator('.text-prop_disabled').filter({ hasText: /^\s*A\s*$/ });
        await locked.click();
        await page.keyboard.type('Ignored');
        await rows(page).first().click();
        await page.keyboard.press('Delete');
        await expect(locked).toHaveText('A');
        await expect(preview(page, 'A')).toBeVisible();
        expect(await getValue(page)).toEqual(original);

        await setReadOnly(page, false);
        await textProperty(page).fill('Unlocked');
        await expect(preview(page, 'Unlocked')).toBeVisible();
        expect((await rootItems(page))[0].items).toMatchObject([text('Unlocked'), text('B')]);
    });

    test('J02 read-only changes apply to the currently open code editor', async({ page }) => {
        await loadCard(page, pair());
        await openCode(page);
        const code = page.locator('.text-editor .cm-content');
        const before = await getValue(page);
        const replacement = JSON.stringify(card([text('Replacement')]));
        await setReadOnly(page, true);
        await replaceCode(page, replacement);
        await expect(code).toContainText('"A"');
        await expect(preview(page, 'A')).toBeVisible();
        expect(await getValue(page)).toEqual(before);

        await setReadOnly(page, false);
        await replaceCode(page, replacement);
        await expect(preview(page, 'Replacement')).toBeVisible();
        expect(await rootItems(page)).toMatchObject([text('Replacement')]);
    });

    test('J03 a locked canvas ignores dragging and keyboard resizing', async({ page }) => {
        await loadCard(page, canvas());
        await resetZoom(page);
        await setReadOnly(page, true);
        const node = renderedText(page, 'A');
        const start = await box(node);
        const before = await getValue(page);
        await dragBy(page, node, 34, 36);
        await page.keyboard.press('Control+ArrowRight');
        await expect.poll(() => node.boundingBox()).toEqual(start);
        expect(await getValue(page)).toEqual(before);

        await setReadOnly(page, false);
        await dragBy(page, node, 34, 36);
        await expect.poll(() => node.boundingBox()).toEqual({ ...start, x: start.x + 34, y: start.y + 36 });
        expect((await rootItems(page)).at(-1)).toMatchObject({ ...text('A'), margins: { left: 74, top: 96 } });
    });

    test('J04 replacing the properties panel preserves the document and undo history', async({ page }) => {
        await loadCard(page, pair());
        await rows(page).first().click();
        await textProperty(page).fill('After layout change');
        await expect(preview(page, 'After layout change')).toBeVisible();
        await showPanel(page, 'code');
        await expect(page.locator('.text-editor .cm-content')).toContainText('After layout change');
        await showPanel(page, 'component-props');
        await expect(textProperty(page)).toHaveText('After layout change');
        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(preview(page, 'A')).toBeVisible();
        expect((await rootItems(page))[0].items).toMatchObject([text('A'), text('B')]);
    });

    test('J05 column widths are restored on reload', async({ page }) => {
        await page.setViewportSize({ width: 1600, height: 900 });
        const columns = page.locator('.main > .split-view > .split-view__part');
        const widths = () => columns.evaluateAll(nodes => nodes.map(node => node.clientWidth));
        const first = page.locator('.main > .split-view > .split-view__splitter').first();
        const before = await widths();
        await dragBy(page, first, 80, 0);
        const saved = await widths();
        expect(saved[0]).toBeGreaterThan(before[0]);
        expect(saved[1]).toBeLessThan(before[1]);

        await page.reload();
        await expect.poll(widths).toEqual(saved);
    });

    test('J06 changing the preview state does not reorder the stored states', async({ page }) => {
        const states = [
            { state_id: 'summary', div: text('Summary') },
            { state_id: 'details', div: text('Details') }
        ];
        await loadCard(page, card([{ type: 'state', id: 'panel', states, margins: { top: 100 } }]));
        await expect(preview(page, 'Summary')).toBeVisible();
        await rows(page, 'State').click();
        const state = page.locator('.renderer__state-info').getByRole('combobox');
        await expect(state).toHaveText('summary');
        await state.click();
        await page.locator('.renderer__state-info').getByText('details', { exact: true }).click();
        await expect(preview(page, 'Details')).toBeVisible();
        await expect(state).toHaveText('details');
        expect((await rootItems(page))[0].states).toMatchObject(states);
    });
});

test.describe('Embedding the editor', () => {
    test.beforeEach(async({ page }) => {
        await page.goto('/playwright/e2e/host.html');
    });

    test('J11 the host can reopen the card saved by onChange after destroying the editor', { tag: '@P0' }, async({ page }) => {
        await page.evaluate(json => {
            window.editor = window.DivProEditor.init({
                renderTo: document.getElementById('app') as HTMLElement,
                card: { json },
                cardLocales: [{ id: 'en', text: { en: 'EN' } }],
                api: {
                    onChange() {
                        window.savedCard = window.editor.getCard();
                    }
                }
            });
        }, JSON.stringify(pair()));
        await expect(preview(page, 'A')).toBeVisible();
        expect(await page.evaluate(() => window.savedCard)).toBeUndefined();
        await rows(page).first().click();
        await textProperty(page).fill('Saved by host');
        await expect.poll(() => page.evaluate(() => window.savedCard?.json)).toContain('Saved by host');
        await page.evaluate(() => window.editor.destroy());
        await expect(page.getByRole('main')).toHaveCount(0);

        await page.evaluate(() => {
            window.editor = window.DivProEditor.init({
                renderTo: document.getElementById('app') as HTMLElement,
                card: window.savedCard,
                cardLocales: [{ id: 'en', text: { en: 'EN' } }]
            });
        });
        await expect(preview(page, 'Saved by host')).toBeVisible();
        await expect(preview(page, 'A')).toHaveCount(0);
        await rows(page).first().click();
        await expect(textProperty(page)).toHaveText('Saved by host');
    });

    test('J12 retrying a failed host upload renders the URL returned on the second attempt', async({ page }) => {
        const url = new URL('/upload.png', page.url()).href;
        const file = await png(page);
        await page.route(url, route => route.fulfill({ contentType: file.mimeType, body: file.buffer }));
        await page.evaluate(({ json, url }) => {
            window.uploads = [];
            window.editor = window.DivProEditor.init({
                renderTo: document.getElementById('app') as HTMLElement,
                card: { json },
                api: {
                    async uploadFile(file) {
                        window.uploads.push(file.name);
                        if (window.uploads.length === 1) {
                            throw new Error('Upload failed');
                        }
                        return url;
                    }
                }
            });
        }, { json: JSON.stringify(pair()), url });
        const input = await addImage(page);
        const before = await imageUrl(page);
        await input.setInputFiles(file);
        await expect(page.locator('.file2-dialog__error')).toHaveText('Unable to load an image');
        expect(await imageUrl(page)).toBe(before);
        await input.setInputFiles(file);
        await expect(page.locator('.file2-dialog__error')).toHaveCount(0);
        await expectImage(page, url);
        expect(await page.evaluate(() => window.uploads)).toEqual([file.name, file.name]);
    });

    test('J13 a pending upload cannot replace the image in a newly opened dialog', async({ page }) => {
        await page.evaluate(json => {
            window.editor = window.DivProEditor.init({
                renderTo: document.getElementById('app') as HTMLElement,
                card: { json },
                api: {
                    uploadFile() {
                        return new Promise<string>(resolve => {
                            window.finishUpload = resolve;
                        });
                    }
                }
            });
        }, JSON.stringify(pair()));
        const file = await png(page);
        const firstInput = await addImage(page);
        await firstInput.setInputFiles(file);
        await expect.poll(() => page.evaluate(() => typeof window.finishUpload)).toBe('function');
        await page.locator('.context-dialog__close').click();
        await expect(firstInput).toHaveCount(0);

        const secondInput = await addImage(page);
        await expect(secondInput).toHaveCount(1);
        const before = await rootItems(page);
        await page.evaluate(async url => {
            window.finishUpload?.(url);
            await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
        }, 'data:image/png;base64,' + file.buffer.toString('base64'));

        expect(await rootItems(page)).toEqual(before);
    });

    test('J14 a delayed size check after upload cannot put a warning in the next image dialog', async({ page }) => {
        const url = new URL('/size-delayed-upload.png', page.url()).href;
        const file = await png(page);
        const sizeResponse = Promise.withResolvers<void>();
        await page.route(url, async route => {
            const sizeCheck = route.request().resourceType() === 'fetch';
            if (sizeCheck) {
                await sizeResponse.promise;
            }
            await route.fulfill({ contentType: file.mimeType, body: sizeCheck ? Buffer.alloc(1024) : file.buffer });
        });
        await page.evaluate(({ json, url }) => {
            window.editor = window.DivProEditor.init({
                renderTo: document.getElementById('app') as HTMLElement,
                card: { json },
                fileLimits: { image: { error: 512 } },
                api: { uploadFile: () => Promise.resolve(url) }
            });
        }, { json: JSON.stringify(pair()), url });

        const firstInput = await addImage(page);
        const sizeRequest = page.waitForRequest(request => request.url() === url && request.resourceType() === 'fetch');
        await firstInput.setInputFiles(file);
        await sizeRequest;
        await expectImage(page, url);
        await page.locator('.context-dialog__close').click();
        await expect(firstInput).toHaveCount(0);

        const secondInput = await addImage(page);
        await expect(secondInput).toHaveCount(1);
        const before = await rootItems(page);
        const response = page.waitForResponse(item => item.url() === url && item.request().resourceType() === 'fetch');
        sizeResponse.resolve();
        await (await response).finished();
        await page.evaluate(() => new Promise<void>(resolve => requestAnimationFrame(() => {
            requestAnimationFrame(() => resolve());
        })));

        await expect(page.locator('.file2-dialog__error')).toHaveCount(0);
        expect(await rootItems(page)).toEqual(before);
    });

    for (const { title, mimeType, errorText } of [
        {
            title: 'J15 rejecting an upload preserves the pending size of the image being converted',
            mimeType: 'image/png',
            errorText: 'The file is too large'
        },
        {
            title: 'J16 a size warning cannot replace the error for an unsupported upload type',
            mimeType: 'text/plain',
            errorText: 'Unable to load an image'
        }
    ]) {
        test(title, async({ page }) => {
            const url = new URL('/size-delayed-conversion.png', page.url()).href;
            const file = await png(page);
            const fileLimit = file.buffer.length;
            const sizeResponse = Promise.withResolvers<void>();
            await page.route(url, async route => {
                if (route.request().resourceType() === 'fetch') {
                    await sizeResponse.promise;
                }
                await route.fulfill({ contentType: file.mimeType, body: file.buffer });
            });
            await page.evaluate(({ json, url, fileLimit }) => {
                window.editor = window.DivProEditor.init({
                    renderTo: document.getElementById('app') as HTMLElement,
                    card: { json },
                    fileLimits: { image: { warn: fileLimit - 1 }, upload: { error: fileLimit } },
                    imageConversion: { formats: { webp: true } },
                    api: { uploadFile: () => Promise.resolve(url) }
                });
            }, { json: JSON.stringify(pair()), url, fileLimit });

            const input = await addImage(page);
            const sizeRequest = page.waitForRequest(request => request.url() === url && request.resourceType() === 'fetch');
            await input.setInputFiles(file);
            await sizeRequest;
            await expectImage(page, url);

            const conversion = page.locator('.file2-dialog__conversion');
            await conversion.getByRole('combobox').click();
            await conversion.getByText('webp', { exact: true }).click();
            await input.setInputFiles({ ...file, mimeType, buffer: Buffer.alloc(fileLimit + 1) });
            const error = page.locator('.file2-dialog__error');
            await expect(error).toHaveText(errorText);

            sizeResponse.resolve();
            await expect(conversion.getByRole('button', { name: 'Save' })).toBeVisible();
            await expect(error).toHaveText(errorText);
            await expect(error).not.toHaveClass(/file2-dialog__error_warn/);
            expect(await imageUrl(page)).toBe(url);
        });
    }
});
