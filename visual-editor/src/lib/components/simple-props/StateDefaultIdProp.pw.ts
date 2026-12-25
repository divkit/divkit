import { expect, test } from '../../../../playwright/test';

test.describe('StateDefaultIdProp', () => {
    test('distinguishes the first option from an empty selection and refreshes the list', async({ mount }) => {
        const component = await mount('lib/components/simple-props/StateDefaultIdProp');
        const select = component.getByRole('combobox');
        const change = component.getByTestId('change');

        await select.click();
        await component.getByRole('list').getByText('First').click();
        await expect(change).toHaveValue('"First"');
        await select.click();
        await component.getByRole('list').getByText('emptyValue').click();
        await expect(change).toHaveValue('""');
        await component.update({ names: ['Updated'] });
        await select.click();
        await expect(component.getByRole('listitem')).toHaveText(['emptyValue', 'Updated']);
    });
});
