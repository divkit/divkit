<script lang="ts">
    import Checkbox from './Checkbox.svelte';

    export let disabled = false;
    export let label = 'Show grid';
    let changes: boolean[] = [];
    let checked = false;
</script>

<Checkbox
    {label}
    bind:value={checked}
    {disabled}
    on:change={event => changes = [...changes, event.detail]}
/>
<input type="hidden" data-testid="changes" value={changes.join(',')} />
<input type="hidden" data-testid="bound-value" value={String(checked)} />
