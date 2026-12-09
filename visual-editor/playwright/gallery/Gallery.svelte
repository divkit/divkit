<script lang="ts">
    import { tick, type Component } from 'svelte';
    import '../../src/main.css';
    import '../../src/theme.css';

    const files = import.meta.glob<Component>('../../src/**/*.story.svelte', { eager: true, import: 'default' });
    const stories = Object.fromEntries(Object.entries(files).map(([path, component]) => [
        path.slice('../../src/'.length, -'.story.svelte'.length), component
    ]));
    const ids = Object.keys(stories).sort();
    let selected = $state(ids[0]);
    let props = $state.raw<Record<string, unknown>>({});
    const Story = $derived(stories[selected]);

    Object.assign(window, {
        async mount(params: { story: string; props?: Record<string, unknown> }) {
            if (!Object.hasOwn(stories, params.story)) {
                throw new Error(`Unknown story: ${params.story}`);
            }
            selected = params.story;
            props = params.props ?? {};
            await tick();
        },
        async unmount() {
            selected = '';
            props = {};
            await tick();
        }
    });
</script>

<label>
    Story
    <select bind:value={selected} onchange={() => props = {}}>
        {#each ids as id (id)}
            <option value={id}>{id}</option>
        {/each}
    </select>
</label>

<div id="root" class="divkit-editor-theme">
    {#if Story}
        <Story {...props} />
    {/if}
</div>

<style>
    :global(#gallery) {
        padding: 16px;
        font-family: system-ui, sans-serif;
    }

    #root {
        width: fit-content;
        margin-top: 16px;
        padding: 8px;
        color: var(--text-primary);
        background: var(--background-primary);
    }
</style>
