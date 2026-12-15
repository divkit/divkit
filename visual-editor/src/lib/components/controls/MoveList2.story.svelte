<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { LANGUAGE_CTX } from '../../ctx/languageContext';
    import MoveList2 from './MoveList2.svelte';
    import MoveListItem from './MoveListItem.fixture.svelte';

    export let readOnly = false;
    export let names = ['A', 'B', 'C'];

    setContext(LANGUAGE_CTX, { l10nString: readable((key: string) => key) });

    let events: string[] = [];

    function record(type: string, values?: { name: string }[]) {
        events = [...events, type + ':' + values?.map(item => item.name).join(',')];
    }
</script>

<MoveList2
    values={names.map(name => ({ name }))}
    itemView={MoveListItem}
    {readOnly}
    on:change={event => record('change', event.detail.values)}
    on:reorder={event => record('reorder', event.detail.values)}
    on:delete={event => record('delete', [event.detail.item])}
/>
<input type="hidden" data-testid="events" value={events.join(';')} />
