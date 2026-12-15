<script lang="ts">
    import Rotation from './Rotation.svelte';

    export let inverse = false;
    export let disabled = false;
    let changes: number[] = [];
</script>

<Rotation
    value={45}
    {inverse}
    {disabled}
    on:change={event => changes = [...changes, event.detail.value]}
/>
<input type="hidden" data-testid="changes" value={changes.join(',')} />
