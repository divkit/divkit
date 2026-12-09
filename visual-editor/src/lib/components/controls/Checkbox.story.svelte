<script lang="ts">
    import Checkbox from './Checkbox.svelte';

    export let disabled = false;
    let checked = false;
</script>

<Checkbox label="Show grid" bind:value={checked} {disabled} />
<input type="hidden" data-testid="bound-value" value={String(checked)} />
