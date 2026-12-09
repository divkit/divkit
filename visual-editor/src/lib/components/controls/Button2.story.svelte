<script lang="ts">
    import Button2 from './Button2.svelte';

    let saved = false;
</script>

<Button2 title="Save" disabled={saved} on:click={() => saved = true}>
    {saved ? 'Saved' : 'Save'}
</Button2>
