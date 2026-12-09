<script lang="ts">
    import Switcher from './Switcher.svelte';

    export let disabled = false;
    let checked = false;
</script>

<Switcher bind:checked {disabled} />
<input type="hidden" data-testid="bound-value" value={String(checked)} />
