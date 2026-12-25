import { expect, test } from '../../../../playwright/test';

test.describe('RadioSelector', () => {
    test('uses the default and preserves the new selection when the icon theme changes', async({ mount }) => {
        const component = await mount('lib/components/controls/RadioSelector');
        const fit = component.getByRole('radio', { name: 'Fit' });
        const fill = component.getByRole('radio', { name: 'Fill' });

        await expect(fit).toBeChecked();
        await fill.check();
        await expect(component.getByTestId('scale')).toHaveValue('fill');
        await expect(component).toHaveScreenshot('RadioSelector-selected-light.png', { threshold: .02 });

        await component.update({ theme: 'dark' });
        await expect(fill).toBeChecked();
        await expect(fit).not.toBeChecked();
        await expect(component).toHaveScreenshot('RadioSelector-selected-dark.png', { threshold: .02 });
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

    test('reports only user changes when an explicit value overrides the default', async({ mount }) => {
        const component = await mount('lib/components/controls/RadioSelector', { externalValue: 'fill' });
        const option = component.locator('input[type="radio"][value="fill"]');
        const changes = component.getByTestId('changes');

        await expect(option).toBeChecked();
        await component.update({ externalValue: 'fit' });
        await expect(component.locator('input[type="radio"][value="fit"]')).toBeChecked();
        await expect(changes).toHaveValue('0');
        await option.check();
        await expect(component.getByTestId('scale')).toHaveValue('fill');
        await expect(changes).toHaveValue('1');
    });
});
