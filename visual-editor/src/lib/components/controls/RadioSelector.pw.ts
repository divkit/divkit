import { expect, test } from '@playwright/test';

test.describe('RadioSelector', () => {
    test('uses the default and preserves the new selection when the icon theme changes', async({ mount }) => {
        const component = await mount('lib/components/controls/RadioSelector');
        const fit = component.getByRole('radio', { name: 'Fit' });
        const fill = component.getByRole('radio', { name: 'Fill' });
        const fillIcon = fill.locator('~ .radio-selector__item-icon');

        await expect(fit).toBeChecked();
        await fill.check();
        await expect(component.getByTestId('scale')).toHaveValue('fill');
        await expect(fillIcon).toHaveCSS('background-image', /fillLight\.svg/);
        await expect(component).toHaveScreenshot('RadioSelector-selected-light.png');

        await component.update({ theme: 'dark' });
        await expect(fillIcon).toHaveCSS('background-image', /fillDark\.svg/);
        await expect(fill).toBeChecked();
        await expect(fit).not.toBeChecked();
        await expect(component).toHaveScreenshot('RadioSelector-selected-dark.png');
    });

    test('shows hover, press, keyboard focus and disabled states', async({ mount, page }) => {
        const component = await mount('lib/components/controls/RadioSelector', { variant: 'tertiary' });
        const fill = component.getByRole('radio', { name: 'Fill' });
        const fit = component.getByRole('radio', { name: 'Fit' });

        await fill.hover();
        await expect(component).toHaveScreenshot('RadioSelector-hover.png');
        await page.mouse.down();
        await expect(component).toHaveScreenshot('RadioSelector-active.png');
        await page.mouse.up();
        await expect(fill).toBeChecked();

        await page.mouse.move(0, 0);
        await fill.press('ArrowRight');
        await expect(fit).toBeChecked();
        await expect(fit).toBeFocused();
        await expect(component).toHaveScreenshot('RadioSelector-selected-focused.png');
        await component.update({ variant: 'tertiary', disabled: true });
        await expect(fit).toBeDisabled();
        await expect(component).toHaveScreenshot('RadioSelector-disabled.png');
    });
});
