import { expect, test } from '../../../../playwright/test';

test.describe('Rotation', () => {
    for (const { inverse, expected, end } of [
        { inverse: false, expected: '0,90,270', end: 'pointerup' },
        { inverse: true, expected: '90,0,180', end: 'pointercancel' }
    ]) {
        test(`tracks angles until ${end} with inverse=${inverse}`, async({ mount, page }) => {
            const component = await mount('lib/components/controls/Rotation', { inverse });
            const slider = component.getByRole('slider');
            const box = await slider.boundingBox();
            if (!box) {
                throw new Error('Expected a visible rotation control');
            }
            const x = box.x + box.width / 2;
            const y = box.y + box.height / 2;

            await page.mouse.move(x, box.y + 2);
            await page.mouse.down();
            await page.mouse.move(box.x + box.width - 2, y);
            await page.mouse.move(box.x + 2, y);
            await slider.dispatchEvent(end);
            await page.mouse.move(x, box.y + box.height - 2);
            await page.mouse.up();
            await expect(component.getByTestId('changes')).toHaveValue(expected);
            await expect(component).toHaveScreenshot('Rotation-left.png');
        });
    }

    test('ignores pointer gestures when disabled', async({ mount }) => {
        const component = await mount('lib/components/controls/Rotation', { disabled: true });
        const slider = component.getByRole('slider');

        await slider.dispatchEvent('pointerdown');
        await slider.dispatchEvent('pointermove');
        await slider.dispatchEvent('pointerup');
        await expect(component.getByTestId('changes')).toHaveValue('');
        await expect(component).toHaveScreenshot('Rotation-disabled.png');
    });
});
