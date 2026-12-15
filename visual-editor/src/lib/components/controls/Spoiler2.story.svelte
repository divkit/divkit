<script lang="ts">
    import Spoiler2 from './Spoiler2.svelte';

    export let open = false;
</script>

<Spoiler2 {open}>
    <span slot="title">Details</span>
    <p>Layout settings</p>
</Spoiler2>
