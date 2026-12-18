import { describe, expect, test } from 'vitest';
import { colorToCss } from './palette';

describe('colorToCss', () => {
    const color = "@{getDictOptColor('#00ffffff', local_palette, 'accent', theme)}";
    const palette = [
        { id: 'text', name: 'Text', light: '#000', dark: '#fff' },
        { id: 'accent', name: 'Accent', light: '#80ff0000', dark: '#00ff00' }
    ];

    test('resolves a palette entry by id and preview theme with optional alpha', () => {
        expect(colorToCss(color, true, palette, 'light')).toBe('rgba(255,0,0,0.50)');
        expect(colorToCss(color, false, palette, 'light')).toBe('#ff0000');
        expect(colorToCss(color, true, palette, 'dark')).toBe('#00ff00');
    });

    test('returns an empty CSS value for a missing palette entry', () => {
        expect(colorToCss(color, true, [], 'light')).toBe('');
    });
});
