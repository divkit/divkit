<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../../ctx/appContext';
    import { LANGUAGE_CTX } from '../../ctx/languageContext';
    import StateDefaultIdProp from './StateDefaultIdProp.svelte';

    export let names = ['First', 'Second'];
    let lastChange = '';
    setContext(APP_CTX, { state: { readOnly: readable(false) } });
    setContext(LANGUAGE_CTX, { l10nString: readable((key: string) => key) });
</script>

<StateDefaultIdProp
    item={{ type: 'state-default-id' }}
    value="Second"
    processedJson={{ states: names.map(name => ({ state_id: name })) }}
    on:change={event => lastChange = JSON.stringify(event.detail.value) ?? 'undefined'}
/>
<input type="hidden" data-testid="change" value={lastChange} />
