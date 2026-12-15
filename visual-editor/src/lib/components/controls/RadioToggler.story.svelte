<script lang="ts">
    import RadioToggler from './RadioToggler.svelte';

    export let disabled = false;
    export let externalValue: string | undefined = undefined;
    $: value = externalValue;
    let changes = 0;
    const directions = [{ text: 'LTR', value: 'ltr' }, { text: 'RTL', value: 'rtl' }];
</script>

<RadioToggler
    name="direction"
    theme="tertiary"
    options={directions}
    defaultValue="ltr"
    {disabled}
    bind:value
    on:change={() => changes++}
/>
<input type="hidden" data-testid="changes" value={changes} />
<input type="hidden" data-testid="direction" value={value ?? ''} />
