<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../../ctx/appContext';
    import { LANGUAGE_CTX } from '../../ctx/languageContext';
    import SelectProp from './SelectProp.svelte';

    export let advanced = false;
    const options = [
        { rawName: 'Basic', value: 'basic' },
        { rawName: 'Advanced', value: 'advanced', show: { prop: 'advanced', equal: true } }
    ];
    setContext(APP_CTX, { state: { readOnly: readable(false) } });
    setContext(LANGUAGE_CTX, { l10nString: readable((key: string) => key) });
</script>

<SelectProp
    item={{ type: 'select', options }}
    {options}
    hasEmpty={false}
    processedJson={{ advanced }}
    value="basic"
/>
