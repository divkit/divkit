import { expect, test } from '../../../../playwright/test';

test.describe('Text', () => {
    test('displays percentages and reports fractions', async({ mount }) => {
        const component = await mount('lib/components/controls/Text', { subtype: 'percent', value: .25 });
        const input = component.getByRole('spinbutton');

        await expect(input).toHaveValue('25');
        await expect(component).toHaveScreenshot('Text-percent.png');
        await input.fill('40');
        await expect(component.getByTestId('last-change')).toHaveValue('0.4');
    });

    for (const { subtype, valid, wrongType, fixed } of [
        { subtype: 'dict', valid: '{"a":1}', wrongType: '[]', fixed: '{"a":2}' },
        { subtype: 'array', valid: '[1]', wrongType: '{}', fixed: '[2]' }
    ] as const) {
        test(`preserves the last valid ${subtype} until JSON is corrected`, async({ mount }) => {
            const component = await mount('lib/components/controls/Text', { subtype });
            const input = component.getByRole('textbox');
            const change = component.getByTestId('last-change');
            const field = component.locator('.text');

            await input.fill(valid);
            await expect(change).toHaveValue(valid);
            for (const invalid of [wrongType, valid.slice(0, -1)]) {
                await input.fill(invalid);
                await expect(field).toHaveClass(/text_error/);
                await expect(change).toHaveValue(valid);
                await input.fill(fixed);
                await expect(field).not.toHaveClass(/text_error/);
                await expect(change).toHaveValue(fixed);
                await input.fill(valid);
            }
        });
    }

    test('accepts external changes only outside an edit', async({ mount }) => {
        const component = await mount('lib/components/controls/Text');
        const input = component.getByRole('textbox');

        await input.fill('draft');
        await component.update({ value: 'external' });
        await expect(input).toHaveValue('draft');
        await input.blur();
        await component.update({ value: 'saved' });
        await expect(input).toHaveValue('saved');
        await expect(component.getByTestId('last-change')).toHaveValue('"draft"');
    });

    test('revalidates required and filtered input on each edit', async({ mount }) => {
        const component = await mount('lib/components/controls/Text', {
            value: 'abc',
            required: true,
            lettersOnly: true
        });
        const input = component.getByRole('textbox');
        const field = component.locator('.text');

        await input.clear();
        await expect(field).toHaveClass(/text_error/);
        await expect(component).toHaveScreenshot('Text-required-empty.png');
        await input.fill('ok');
        await expect(field).not.toHaveClass(/text_error/);
        await input.fill('123');
        await expect(field).toHaveClass(/text_error/);
        await input.fill('fixed');
        await expect(field).not.toHaveClass(/text_error/);
    });

    test('keeps an explicit zero in a required numeric field', async({ mount }) => {
        const component = await mount('lib/components/controls/Text', {
            subtype: 'number',
            required: true,
            value: 0,
            defaultValue: 5
        });

        expect(await component.getByRole('spinbutton').inputValue()).toBe('0');
        await expect(component.locator('.text')).not.toHaveClass(/text_error/);
    });

    test('keeps an explicit zero percent when the default is fully opaque', async({ mount }) => {
        const component = await mount('lib/components/controls/Text', {
            subtype: 'percent',
            value: 0,
            defaultValue: 1
        });

        await expect(component.getByRole('spinbutton')).toHaveValue('0');
    });
});
