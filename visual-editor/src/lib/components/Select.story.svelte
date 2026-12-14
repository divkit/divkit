<script lang="ts">
    import Select, { type Item, type Separator } from './Select.svelte';

    export let theme: 'normal' | 'canvas' | 'transparent' | 'preview' = 'normal';
    export let disabled = false;
    export let required = false;
    export let value = 'left';
    export let items: (Item | Separator)[] = [
        { value: 'left', text: 'Left' },
        { type: 'separator' },
        { value: 'center', text: 'Center' },
        { value: 'right', text: 'Right' }
    ];
    let changes: string[] = [];
</script>

<Select
    title="Alignment"
    {theme}
    {disabled}
    {required}
    {items}
    {value}
    on:change={event => changes = [...changes, event.detail]}
/>
<input type="hidden" data-testid="changes" value={changes.join(',')} />
