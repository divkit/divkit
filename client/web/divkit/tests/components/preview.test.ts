// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest';
import { tick } from 'svelte';
import { render } from '../../src/client';
import type { DivBase, DivkitInstance, DivVariable } from '../../typings/common';

const PREVIEW_URL = 'https://example.com/preview.png?size=100&version=2';
const MAIN_URL = 'https://example.com/image.png';
const BASE64 = 'R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';

let instance: DivkitInstance | undefined;
let target: HTMLElement;
let previewImage: HTMLImageElement;

beforeEach(() => {
    previewImage = document.createElement('img');
    vi.stubGlobal('Image', function Image() {
        return previewImage;
    });
    target = document.createElement('div');
    document.body.append(target);
    vi.stubGlobal('ResizeObserver', class {
        observe = vi.fn();
        unobserve = vi.fn();
        disconnect = vi.fn();
    });
});

afterEach(() => {
    instance?.$destroy();
    instance = undefined;
    target.remove();
    vi.unstubAllGlobals();
});

function renderPreview(div: DivBase, variables?: DivVariable[]): void {
    instance = render({ target, id: 'preview', json: {
        card: { log_id: 'test', variables, states: [{ state_id: 0, div }] }
    } });
}

describe('Media previews', () => {
    test.each([
        { type: 'image', urlProperty: 'image_url', event: 'error', expected: `url(${PREVIEW_URL})` },
        { type: 'gif', urlProperty: 'gif_url', event: 'load', expected: '' }
    ] as const)('updates the $type URL preview after a $event event', async({
        type, urlProperty, event, expected
    }) => {
        renderPreview({ type, [urlProperty]: MAIN_URL, preview: PREVIEW_URL });

        const image = target.querySelector('img')!;
        expect(image.style.backgroundImage).toBe('');
        expect(image.style.backgroundColor).toBe('rgba(0, 0, 0, 0.08)');
        expect(previewImage.src).toBe(PREVIEW_URL);

        previewImage.dispatchEvent(new Event('load'));
        await tick();
        expect(image.style.backgroundImage).toBe(`url(${PREVIEW_URL})`);
        expect(image.style.backgroundColor).toBe('');

        image.dispatchEvent(new Event(event));
        await tick();

        expect(image.style.backgroundImage).toBe(expected);
    });

    test('reuses the last valid placeholder color when the image URL changes', async() => {
        renderPreview({
            type: 'image',
            image_url: `@{reload ? '${PREVIEW_URL}' : '${MAIN_URL}'}`,
            placeholder_color: "@{reload ? 'invalid' : '#ff0000'}"
        }, [{ type: 'boolean', name: 'reload', value: false }]);
        const image = target.querySelector('img')!;
        expect(image.style.backgroundColor).toBe('rgb(255, 0, 0)');

        image.dispatchEvent(new Event('load'));
        await tick();
        expect(image.style.backgroundColor).toBe('');

        instance?.execAction({ log_id: 'reload', typed: {
            type: 'set_variable', variable_name: 'reload', value: { type: 'boolean', value: true }
        } });
        await tick();

        expect(image.src).toBe(PREVIEW_URL);
        expect(image.style.backgroundColor).toBe('rgb(255, 0, 0)');
    });

    test('keeps the placeholder color if the preview fails to load', async() => {
        renderPreview({ type: 'image', image_url: MAIN_URL, preview: PREVIEW_URL, placeholder_color: '#ff0000' });
        const image = target.querySelector('img')!;
        expect(image.style.backgroundColor).toBe('rgb(255, 0, 0)');

        previewImage.dispatchEvent(new Event('error'));
        await tick();

        expect(image.style.backgroundColor).toBe('rgb(255, 0, 0)');
        expect(image.style.backgroundImage).toBe('');
    });

    test.each([
        { source: 'raw Base64', preview: BASE64, expected: `data:image/jpg;base64,${BASE64}` },
        { source: 'data URL', preview: `data:image/gif;base64,${BASE64}`, expected: `data:image/gif;base64,${BASE64}` },
        { source: 'preview_url alone', preview_url: MAIN_URL, expected: MAIN_URL },
        { source: 'preview when both fields are set', preview: PREVIEW_URL, preview_url: MAIN_URL, expected: PREVIEW_URL }
    ])('displays a GIF preview from $source', async({ preview, preview_url, expected }) => {
        renderPreview({ type: 'gif', gif_url: 'empty://', preview, preview_url });

        if (expected.startsWith('https:')) {
            expect(previewImage.src).toBe(expected);
            previewImage.dispatchEvent(new Event('load'));
            await tick();
        }
        expect(target.querySelector('img')?.style.backgroundImage).toBe(`url(${expected})`);
    });

    test.each([
        { source: 'direct URL', preview: PREVIEW_URL, expected: PREVIEW_URL },
        { source: 'raw Base64', preview: BASE64, expected: `data:image/jpg;base64,${BASE64}` }
    ])('sets the video poster from $source', ({ preview, expected }) => {
        renderPreview({ type: 'video', preview, video_sources: [{
            type: 'video_source', url: 'https://example.com/video.mp4', mime_type: 'video/mp4'
        }] });

        expect(target.querySelector('video')?.getAttribute('poster')).toBe(expected);
    });
});
