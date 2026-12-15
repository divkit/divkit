<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import { APP_CTX } from '../ctx/appContext';
    import { LANGUAGE_CTX } from '../ctx/languageContext';
    import { l10nGetter } from '../data/l10n';
    import ViewportControl from './ViewportControl.svelte';

    let viewport = '320x480';
    setContext(LANGUAGE_CTX, { l10nString: readable((key: string) => l10nGetter('en', key)) });
    setContext(APP_CTX, {
        viewportList: ['320x480', '640x960'],
        cardLocales: [],
        state: { paletteEnabled: readable(false) }
    });
</script>

<ViewportControl bind:viewport scale={.75} />
<input type="hidden" data-testid="viewport" value={viewport} />
