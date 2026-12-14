import { expect, test } from '@playwright/test';

test.describe('Visual editor', () => {
    test.beforeEach(async({ page }) => {
        // The sample card includes external images and an animation.
        await page.route('https://**/*', route => route.abort());
        await page.goto('/');
    });

    test('editing a text component updates the card preview', async({ page }) => {
        await page.getByRole('group').getByText('Text', { exact: true }).click();

        const textProperty = page.getByRole('listitem').filter({ has: page.getByRole('checkbox', { name: 'Tanker' }) });
        await textProperty.locator('[contenteditable]').fill('Hello from the editor');

        await expect(page.locator('.renderer__content').getByText('Hello from the editor', { exact: true })).toBeVisible();
    });

    test('a component can be added, undone and restored', async({ page }) => {
        const gallery = page.locator('.tree').getByText('Gallery', { exact: true });
        await page.getByRole('group').getByText('Gallery', { exact: true }).click();
        await expect(gallery).toBeVisible();

        await page.getByRole('button', { name: /^Undo/ }).click();
        await expect(gallery).toHaveCount(0);

        await page.getByRole('button', { name: /^Redo/ }).click();
        await expect(gallery).toBeVisible();
    });

    test('the preview and palette theme controls stay in sync', async({ page }) => {
        const light = page.getByRole('radio', { name: 'Light theme' });
        const dark = page.getByRole('radio', { name: 'Dark theme' });

        await page.getByRole('button', { name: 'Light theme' }).click();
        await expect(dark).toBeChecked();

        await light.check();
        await expect(page.getByRole('button', { name: 'Light theme' })).toBeVisible();
    });
});
