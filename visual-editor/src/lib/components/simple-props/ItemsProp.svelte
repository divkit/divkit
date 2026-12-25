<script lang="ts">
    import { getContext } from 'svelte';
    import { LANGUAGE_CTX, type LanguageContext } from '../../ctx/languageContext';
    import MoveList2 from '../controls/MoveList2.svelte';
    import AddButton from '../controls/AddButton.svelte';
    import { APP_CTX, type AppContext } from '../../ctx/appContext';
    import { getNewStateId, type Item, type ItemStates, type ItemTabs } from '../../utils/items';
    import ItemsListItem from './ItemsListItem.svelte';
    import { ReplaceLeafsCommand } from '../../data/commands/replaceLeafs';
    import type { TreeLeaf } from '../../ctx/tree';

    export let value: Item[];
    export let subtype: 'state' | 'tabs';

    let list = value;

    const { l10n } = getContext<LanguageContext>(LANGUAGE_CTX);
    const { state } = getContext<AppContext>(APP_CTX);
    const { readOnly, selectedLeaf, tree } = state;

    $: if (value) {
        updateValue();
    }

    function updateValue(): void {
        list = value;
    }

    function onChange(event: CustomEvent<{
        values?: (Item & {
            __key?: string;
        })[];
    }>): void {
        const leaf = $selectedLeaf;
        if ($readOnly || !leaf) {
            return;
        }
        const { values } = event.detail;
        if (!values?.length) {
            state.deleteLeaf(leaf);
            return;
        }
        const valueMap = new Map<string, TreeLeaf>();
        list.forEach((it, index) => {
            if (it.div?.__leafId) {
                valueMap.set(it.div.__leafId, leaf.childs[index]);
            }
        });

        const newLeafs = values.map(it => {
            const foundLeaf = it.div?.__leafId !== undefined && valueMap.get(it.div.__leafId);
            if (foundLeaf) {
                const info = { ...foundLeaf.props.info, __key: it.__key };
                if (subtype === 'tabs') {
                    info.title = (it as ItemTabs).title;
                }
                return { ...foundLeaf, props: { ...foundLeaf.props, info } };
            }

            const newLeaf = state.getChild(`_new:${it.div.type}`, true);

            if (newLeaf) {
                newLeaf.props.info = {
                    state_id: (it as ItemStates).state_id,
                    title: (it as ItemTabs).title,
                    __key: it.__key
                };

                return newLeaf;
            }
        }) as TreeLeaf[];
        state.pushCommand(new ReplaceLeafsCommand({
            parentId: leaf.id,
            leafs: newLeafs
        }));
        list = values;
    }

    function onAdd(): void {
        if ($readOnly) {
            return;
        }

        const leaf = $selectedLeaf;
        if (!leaf) {
            return;
        }

        const newLeaf = state.getChild(`_new:${'text'}`, true);
        if (!newLeaf) {
            return;
        }
        if (subtype === 'state') {
            newLeaf.props.info = {
                state_id: getNewStateId(leaf)
            };
        } else if (subtype === 'tabs') {
            newLeaf.props.info = {
                title: 'New tab'
            };
        }

        const newLeafs = [
            ...leaf.childs,
            newLeaf
        ] as TreeLeaf[];
        state.pushCommand(new ReplaceLeafsCommand({
            parentId: leaf.id,
            leafs: newLeafs
        }));
    }
</script>

<svelte:options immutable={true} />

<div class="items-list">
    <div class="items-list__list">
        <MoveList2
            values={list.slice()}
            itemView={ItemsListItem}
            readOnly={$readOnly}
            minItems={state.canDeleteLeaf($selectedLeaf, $tree) ? 0 : 1}
            additionalProps={{ subtype }}
            on:change={onChange}
            on:reorder={onChange}
        />
    </div>

    <AddButton
        cls="items-list__add"
        disabled={$readOnly}
        on:click={onAdd}
    >
        {subtype === 'state' ? $l10n('add_state') : $l10n('add_tabs')}
    </AddButton>
</div>

<style>
    .items-list__list {
        margin-left: -20px;
    }
</style>
