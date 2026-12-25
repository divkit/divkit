import { expect, test } from '../../../../playwright/test';

test.describe('NumberProp', () => {
    test('applies explicit limits before constraint bounds, including zero', async({ mount }) => {
        const component = await mount('lib/components/simple-props/NumberProp');
        const field = component.getByRole('spinbutton');

        await expect(field).toHaveAttribute('min', '1');
        await expect(field).toHaveAttribute('max', '10');
        await component.update({ min: 0, max: 8 });
        await expect(field).toHaveAttribute('min', '0');
        await expect(field).toHaveAttribute('max', '8');
    });

    for (const flag of ['readOnly', 'disabled']) {
        test(`prevents input when ${flag}`, async({ mount }) => {
            const component = await mount('lib/components/simple-props/NumberProp', { [flag]: true });
            await expect(component.getByRole('spinbutton')).not.toBeEditable();
        });
    }
});
