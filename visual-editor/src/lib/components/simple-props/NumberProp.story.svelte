<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../../ctx/appContext';
    import NumberProp from './NumberProp.svelte';

    export let readOnly = false;
    export let disabled = false;
    export let min: number | undefined = undefined;
    export let max: number | undefined = undefined;

    setContext(APP_CTX, { state: { readOnly: readable(readOnly) } });
</script>

<NumberProp
    value={5}
    item={{ type: 'number', enabled: disabled ? false : undefined }}
    constraint="number >= 1 and number <= 10"
    {min}
    {max}
/>
