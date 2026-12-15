<script lang="ts">
    import { setContext } from 'svelte';
    import { writable } from 'svelte/store';
    import fillDark from '../../../assets/fillDark.svg?no-inline';
    import fillLight from '../../../assets/fillLight.svg?no-inline';
    import fitDark from '../../../assets/fitDark.svg?no-inline';
    import fitLight from '../../../assets/fitLight.svg?no-inline';
    import { APP_CTX } from '../../ctx/appContext';
    import RadioSelector from './RadioSelector.svelte';

    export let theme: 'light' | 'dark' = 'light';
    export let variant: 'normal' | 'secondary' | 'tertiary' = 'normal';
    export let disabled = false;
    const themeStore = writable(theme);
    setContext(APP_CTX, { state: { themeStore } });
    $: themeStore.set(theme);

    const options = [
        { text: 'Fill', value: 'fill', iconLight: fillLight, iconDark: fillDark },
        { text: 'Fit', value: 'fit', iconLight: fitLight, iconDark: fitDark }
    ];
    export let externalValue: string | undefined = undefined;
    $: value = externalValue;
    let changes = 0;
</script>

<div class="divkit-editor-theme" class:app_dark={theme === 'dark'}>
    <RadioSelector
        name="scale"
        theme={variant}
        {options}
        defaultValue="fit"
        {disabled}
        bind:value
        on:change={() => changes++}
    />
</div>
<input type="hidden" data-testid="changes" value={changes} />
<input type="hidden" data-testid="scale" value={value ?? ''} />

<style>
    .divkit-editor-theme {
        background: var(--background-primary);
    }
</style>
