<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../../ctx/appContext';
    import { LANGUAGE_CTX } from '../../ctx/languageContext';
    import ColorInput from './ColorInput.svelte';

    const palette = readable([{ id: 'accent', name: 'Accent', light: '#ff0000', dark: '#0000ff' }]);
    let changes: string[] = [];
    let choose: (value: string, paletteId: string) => void;

    setContext(LANGUAGE_CTX, { l10nString: readable((key: string) => key) });
    setContext(APP_CTX, {
        state: { palette, previewThemeStore: readable('light') },
        color2Dialog: () => ({
            show({ callback }: { callback: typeof choose }) {
                choose = callback;
            }
        })
    });
</script>

<ColorInput
    value="#80ff0000"
    hasDialog
    on:change={event => changes = [...changes, event.detail.value]}
/>
{#if choose}
    <button on:click={() => choose('', 'accent')}>Use palette</button>
    <button on:click={() => choose('#0000ff', '')}>Use literal</button>
{/if}
<input type="hidden" data-testid="changes" value={changes.join(';')} />
