import { expect, test } from '../../../../playwright/test';

test.describe('SelectProp', () => {
    test('rechecks conditional choices when the document changes', async({ mount }) => {
        const component = await mount('lib/components/simple-props/SelectProp');
        const options = component.getByRole('listitem');

        await component.getByRole('combobox').click();
        await expect(options).toHaveText(['Basic']);
        await component.update({ advanced: true });
        await expect(options).toHaveText(['Basic', 'Advanced']);
        await component.update({ advanced: false });
        await expect(options).toHaveText(['Basic']);
    });
});
