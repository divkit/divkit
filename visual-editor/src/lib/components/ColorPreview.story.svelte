<script lang="ts">
    import { setContext } from 'svelte';
    import { readable, writable } from 'svelte/store';
    import { APP_CTX } from '../ctx/appContext';
    import { paletteIdToValue } from '../data/palette';
    import ColorPreview from './ColorPreview.svelte';

    export let theme: 'light' | 'dark' = 'light';
    export let paletteId = 'accent';
    export let color: string | undefined = undefined;
    const previewThemeStore = writable(theme);
    const palette = readable([
        { id: 'surface', name: 'Surface', light: '#ffffff', dark: '#000000' },
        { id: 'accent', name: 'Accent', light: '#80ff0000', dark: '#800000ff' }
    ]);
    setContext(APP_CTX, { state: { palette, previewThemeStore } });
    $: previewThemeStore.set(theme);
</script>

<ColorPreview color={color ?? paletteIdToValue(paletteId)} mix="swatch" />

<style>
    :global(.swatch) {
        width: 32px;
        height: 32px;
    }
</style>
