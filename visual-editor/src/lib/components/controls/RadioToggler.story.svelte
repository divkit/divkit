<script lang="ts">
    import RadioToggler from './RadioToggler.svelte';

    export let disabled = false;
    let value: string | undefined;
    const directions = [{ text: 'LTR', value: 'ltr' }, { text: 'RTL', value: 'rtl' }];
</script>

<RadioToggler name="direction" theme="tertiary" options={directions} defaultValue="ltr" bind:value {disabled} />
<input type="hidden" data-testid="direction" value={value ?? ''} />
