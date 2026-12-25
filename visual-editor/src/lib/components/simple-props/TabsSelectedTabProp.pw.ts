import { expect, test } from '../../../../playwright/test';

test.describe('TabsSelectedTabProp', () => {
    test('distinguishes the first option from an empty selection and refreshes the list', async({ mount }) => {
        const component = await mount('lib/components/simple-props/TabsSelectedTabProp');
        const select = component.getByRole('combobox');
        const change = component.getByTestId('change');

        await select.click();
        await component.getByRole('list').getByText('First').click();
        await expect(change).toHaveValue('0');
        await select.click();
        await component.getByRole('list').getByText('emptyValue').click();
        await expect(change).toHaveValue('undefined');
        await component.update({ names: ['Updated'] });
        await select.click();
        await expect(component.getByRole('listitem')).toHaveText(['emptyValue', 'Updated']);
    });
});
