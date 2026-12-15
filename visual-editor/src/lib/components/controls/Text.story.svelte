<script lang="ts">
    import { setContext, type ComponentProps } from 'svelte';
    import { APP_CTX } from '../../ctx/appContext';
    import { LANGUAGE_CTX } from '../../ctx/languageContext';
    import Text from './Text.svelte';

    export let value: string | number = '';
    export let subtype: ComponentProps<typeof Text>['subtype'] = '';
    export let required = false;
    export let lettersOnly = false;
    export let defaultValue: string | number | undefined = undefined;

    setContext(APP_CTX, {});
    setContext(LANGUAGE_CTX, {});

    let lastChange: unknown;
</script>

<Text
    {value}
    {subtype}
    {required}
    {defaultValue}
    filter={lettersOnly ? /^[a-z]+$/ : undefined}
    on:change={event => lastChange = event.detail.value}
/>
<input type="hidden" data-testid="last-change" value={JSON.stringify(lastChange)} />
