<script lang="ts">
    import ContextDialog from './ContextDialog.svelte';

    let target: HTMLButtonElement;
    let open = false;
    let closes = 0;
</script>

<div class="scene" data-testid="scene">
    <button bind:this={target} on:click={() => open = true}>Open</button>
</div>
{#if open}
    <ContextDialog {target} on:close={() => {
        open = false;
        closes++;
    }}>
        <p>Dialog content</p>
    </ContextDialog>
{/if}
<input type="hidden" data-testid="closes" value={closes} />

<style>
    .scene {
        position: fixed;
        right: 0;
        width: 420px;
        height: 110px;
        box-sizing: border-box;
        padding: 20px 8px;
        text-align: right;
    }
</style>
