import { afterEach, describe, expect, test, vi } from 'vitest';
import { calcFileSizeMod, getFileSize } from './fileSize';

describe('calcFileSizeMod', () => {
    test.each([
        [100, ''],
        [101, 'warn'],
        [200, 'warn'],
        [201, 'error']
    ] as const)('reports the level when the file size is %i bytes', (size, level) => {
        expect(calcFileSizeMod(size, 'image', 100, 200, undefined)).toBe(level);
        expect(calcFileSizeMod(size, 'image', 10, 20, { image: { warn: 100, error: 200 } })).toBe(level);
    });
});

describe('getFileSize', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
    });

    test('shares an in-flight download for the same URL', async() => {
        const fetchFile = vi.fn(async() => new Response(new Uint8Array(42)));
        vi.stubGlobal('fetch', fetchFile);
        const url = 'https://example.com/image.png';

        const sizes = await Promise.all([getFileSize(url, 'image'), getFileSize(url, 'image')]);

        expect(sizes).toEqual([42, 42]);
        expect(fetchFile).toHaveBeenCalledTimes(1);
    });

    test('skips downloading an empty placeholder', async() => {
        const fetchFile = vi.fn();
        vi.stubGlobal('fetch', fetchFile);

        expect(await getFileSize('empty://', 'image')).toBe(0);
        expect(fetchFile).not.toHaveBeenCalled();
    });
});
