<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../../ctx/appContext';
    import TextProp from './TextProp.svelte';

    export let subtype = 'integer';
    let change: unknown;
    setContext(APP_CTX, { state: { readOnly: readable(false) } });
</script>

<TextProp
    id="property"
    prop="size"
    value="2"
    flags={{ subtype }}
    on:change={event => change = event.detail}
/>
<input type="hidden" data-testid="change" value={JSON.stringify(change)} />
