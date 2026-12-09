<script lang="ts">
    import { setContext } from 'svelte';
    import { readable } from 'svelte/store';
    import iconStrike from '../../../assets/strike2.svg?url';
    import iconUnderline from '../../../assets/underline2.svg?url';
    import { APP_CTX } from '../../ctx/appContext';
    import CheckboxGroup from './CheckboxGroup.svelte';

    export let disabled = false;
    setContext(APP_CTX, { state: { themeStore: readable('light') } });

    let list = [
        { text: 'Underline', name: 'underline', value: true, icon: iconUnderline },
        { text: 'Strike', name: 'strike', value: false, icon: iconStrike }
    ];
    let lastChange = '';

    function onChange(event: CustomEvent<{ name: string; value: boolean }>) {
        const { name, value } = event.detail;
        list = list.map(item => item.name === name ? { ...item, value } : item);
        lastChange = `${name}=${value}`;
    }
</script>

<CheckboxGroup {list} {disabled} on:change={onChange} />
<input type="hidden" data-testid="last-change" value={lastChange} />
