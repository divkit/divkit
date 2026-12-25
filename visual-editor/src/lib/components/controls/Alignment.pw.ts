import { expect, test } from '../../../../playwright/test';

test.describe('Alignment', () => {
    for (const [direction, horizontal] of [['ltr', 'start'], ['rtl', 'end']]) {
        test(`maps the left edge to ${horizontal} in ${direction}`, async({ mount }) => {
            const component = await mount('lib/components/controls/Alignment', { direction });
            const grid = component.locator('.alignment__grid');
            const change = component.getByTestId('change');

            await grid.press('ArrowLeft');
            await expect(change).toHaveValue(JSON.stringify({ horizontal, vertical: 'center' }));
            await expect(component).toHaveScreenshot(`Alignment-left-${direction}.png`);
            await grid.press('ArrowLeft');
            await expect(change).toHaveValue(JSON.stringify({ horizontal, vertical: 'center' }));
            await grid.press('Delete');
            await expect(change).toHaveValue(JSON.stringify({ horizontal: '', vertical: '' }));
        });
    }

    for (const [axis, key, expected] of [
        ['width', 'ArrowDown', { vertical: 'bottom' }],
        ['height', 'ArrowRight', { horizontal: 'end' }]
    ] as const) {
        test(`omits the axis with match_parent ${axis}`, async({ mount }) => {
            const component = await mount('lib/components/controls/Alignment', { [axis]: 'match_parent' });

            await component.locator('.alignment__grid').press(key);
            await expect(component.getByTestId('change')).toHaveValue(JSON.stringify(expected));
            await expect(component).toHaveScreenshot(`Alignment-match-${axis}.png`);
        });
    }

    test('does not emit changes when disabled', async({ mount }) => {
        const component = await mount('lib/components/controls/Alignment', { disabled: true });

        await component.locator('.alignment__grid').dispatchEvent('keydown', { key: 'ArrowDown', code: 'ArrowDown' });
        await expect(component.getByTestId('change')).toHaveValue('');
    });
});
