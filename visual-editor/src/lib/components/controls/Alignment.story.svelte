<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../../ctx/appContext';
    import { LANGUAGE_CTX } from '../../ctx/languageContext';
    import { l10nGetter } from '../../data/l10n';
    import Alignment from './Alignment.svelte';

    export let direction = 'ltr';
    export let width = 'wrap_content';
    export let height = 'wrap_content';
    export let disabled = false;

    setContext(APP_CTX, { state: { direction: readable(direction) }, directionSelector: true });
    setContext(LANGUAGE_CTX, { l10n: readable((key: string) => l10nGetter('en', key)) });

    let change: unknown;
</script>

<div style="width: 240px">
    <Alignment
        horizontal="center"
        vertical="center"
        width={{ type: width }}
        height={{ type: height }}
        isSelfAlign
        {disabled}
        on:change={event => change = event.detail}
    />
</div>
<input type="hidden" data-testid="change" value={JSON.stringify(change)} />
