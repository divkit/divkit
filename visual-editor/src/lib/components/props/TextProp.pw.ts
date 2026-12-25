import { expect, test } from '../../../../playwright/test';

test.describe('TextProp', () => {
    test('updates step and event value type when the subtype changes', async({ mount }) => {
        const component = await mount('lib/components/props/TextProp');
        const numeric = component.getByRole('spinbutton');
        const change = component.getByTestId('change');

        await expect(numeric).toHaveAttribute('step', '1');
        await component.update({ subtype: 'number' });
        await expect(numeric).toHaveAttribute('step', '0.01');
        await numeric.fill('3.5');
        await expect(change).toHaveValue(JSON.stringify({ value: 3.5, prop: 'size' }));

        await component.update({ subtype: 'text' });
        const text = component.getByRole('textbox');
        await expect(text).not.toHaveAttribute('step');
        await text.fill('auto');
        await expect(change).toHaveValue(JSON.stringify({ value: 'auto', prop: 'size' }));
    });
});
