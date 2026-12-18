import { describe, expect, test } from 'vitest';
import { gradientToList, isEqualDistribution, sortColorMap } from './background';

describe('gradient stops', () => {
    test('distributes colors evenly including both ends', () => {
        const stops = gradientToList({ type: 'gradient', colors: ['#f00', '#0f0', '#00f'] });

        expect(stops).toEqual([
            { color: '#f00', position: 0 },
            { color: '#0f0', position: 0.5 },
            { color: '#00f', position: 1 }
        ]);
        expect(isEqualDistribution(stops)).toBe(true);
    });

    test('preserves custom positions when converting a color map', () => {
        const stops = gradientToList({
            type: 'radial_gradient',
            color_map: [
                { color: '#000', position: 0 },
                { color: '#f00', position: 0.3 },
                { color: '#fff', position: 1 }
            ]
        });

        expect(stops.map(stop => stop.position)).toEqual([0, 0.3, 1]);
        expect(isEqualDistribution(stops)).toBe(false);
    });

    test('sorts a copy while preserving the order of colors at a hard transition', () => {
        const end = { color: '#fff', position: 1 };
        const before = { color: '#f00', position: 0.3 };
        const after = { color: '#00f', position: 0.3 };
        const colorMap = [end, before, after];

        expect(sortColorMap(colorMap)).toEqual([before, after, end]);
        expect(colorMap).toEqual([end, before, after]);
    });
});
