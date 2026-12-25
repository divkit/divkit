import { expect, test } from '../../../../playwright/test';

test.describe('MoveList2', () => {
    test('deletes only the selected item and reports its identity', async({ mount }) => {
        const component = await mount('lib/components/controls/MoveList2');
        const items = component.getByRole('listitem');

        await items.nth(1).hover();
        await expect(component).toHaveScreenshot('MoveList2-hover.png');

        await items.filter({ hasText: 'B' }).getByRole('button').click();
        await expect(items).toHaveText(['A', 'C']);
        await expect(component.getByTestId('events')).toHaveValue('change:A,C;delete:B');
    });

    test('has no handle for a single item and clears the value on deletion', async({ mount }) => {
        const component = await mount('lib/components/controls/MoveList2', { names: ['A'] });

        await expect(component.locator('.move-item__move')).toHaveCount(0);
        await component.getByRole('button').click();
        await expect(component.getByRole('listitem')).toHaveCount(0);
        await expect(component.getByTestId('events')).toHaveValue('change:undefined;delete:A');
    });

    for (const end of ['pointerup', 'pointercancel']) {
        test(`reorders once and stops tracking after ${end}`, async({ mount, page }) => {
            const component = await mount('lib/components/controls/MoveList2');
            const items = component.getByRole('listitem');
            const handles = component.locator('.move-item__move');
            const first = await handles.first().boundingBox();
            const second = await handles.nth(1).boundingBox();
            if (!first || !second) {
                throw new Error('Expected two visible drag handles');
            }
            const x = first.x + first.width / 2;
            const y = first.y + first.height / 2;
            await page.mouse.move(x, y);
            await page.mouse.down();
            await page.mouse.move(x, y + 1);
            await expect(component.getByTestId('events')).toHaveValue('');
            await page.mouse.move(x, second.y + second.height / 2);
            await expect(items).toHaveText(['B', 'A', 'C']);
            if (end === 'pointercancel') {
                await page.locator('body').dispatchEvent('pointercancel');
            } else {
                await page.mouse.up();
            }
            await page.mouse.move(x, y);
            await page.mouse.up();
            await expect(items).toHaveText(['B', 'A', 'C']);
            await expect(component.getByTestId('events')).toHaveValue('change:B,A,C;reorder:B,A,C');
        });
    }

    test('prevents deletion and reordering in read-only mode', async({ mount }) => {
        const component = await mount('lib/components/controls/MoveList2', { readOnly: true });
        const items = component.getByRole('listitem');
        await expect(component.getByRole('button')).toHaveCount(0);
        await items.nth(1).hover();
        await expect(component).toHaveScreenshot('MoveList2-read-only.png');
        await items.first().dragTo(items.last(), { sourcePosition: { x: 5, y: 5 } });
        expect(await component.getByTestId('events').inputValue()).toBe('');
        await expect(items).toHaveText(['A', 'B', 'C']);
    });
});
