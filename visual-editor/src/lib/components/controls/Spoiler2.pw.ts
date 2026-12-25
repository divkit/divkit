import { expect, test } from '../../../../playwright/test';

test.describe('Spoiler2', () => {
    test('opens on click and closes from the keyboard', async({ mount, page }) => {
        const component = await mount('lib/components/controls/Spoiler2');
        const details = component.locator('details');
        const title = component.locator('summary');
        const content = component.getByText('Layout settings');

        await expect(details).not.toHaveAttribute('open');
        await expect(content).toBeHidden();
        await title.hover();
        await expect(component).toHaveScreenshot('Spoiler2-closed-hover.png');
        await page.mouse.down();
        await expect(component).toHaveScreenshot('Spoiler2-closed-active.png');
        await page.mouse.up();
        await expect(details).toHaveAttribute('open');
        await expect(content).toBeVisible();

        await page.mouse.move(0, 0);
        await title.press('Shift+Tab');
        await page.keyboard.press('Tab');
        await expect(title).toBeFocused();
        await expect(component).toHaveScreenshot('Spoiler2-open-focused.png');
        await title.press('Enter');
        await expect(details).not.toHaveAttribute('open');
        await expect(content).toBeHidden();
    });

    test('keeps content open after an interrupted close', async({ mount }) => {
        const component = await mount('lib/components/controls/Spoiler2', { open: true });
        const details = component.locator('details');
        const content = component.getByText('Layout settings');

        await content.click();
        await expect(details).toHaveAttribute('open');
        await component.locator('summary').dblclick();
        await expect(details).not.toHaveClass(/spoiler2_animated/);
        await expect(details).toHaveAttribute('open');
        await expect(content).toBeVisible();
    });
});
