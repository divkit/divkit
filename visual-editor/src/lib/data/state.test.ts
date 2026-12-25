import { render } from '@divkitframework/divkit/server';
import { get } from 'svelte/store';
import { afterEach, describe, expect, test, vi } from 'vitest';
import { AddLeafCommand } from './commands/addLeaf';
import { DeletePaletteItemCommand } from './commands/deletePaletteItem';
import { MoveLeafCommand } from './commands/moveLeaf';
import { ReorderPaletteItemCommand } from './commands/reorderPaletteItem';
import { ReplaceLeafsCommand } from './commands/replaceLeafs';
import { SetJsonCommand } from './commands/setJson';
import { SetPropertyCommand } from './commands/setProperty';
import { State } from './state';

function createState() {
    return new State({ locale: 'en', fileLimits: undefined, getTranslationKey: undefined });
}

function documentWith(div: object) {
    return {
        templates: {},
        card: {
            log_id: 'div2_sample_card',
            states: [{ state_id: 0, div }]
        }
    };
}

function exportJson(state: State) {
    return JSON.parse(get(state.divjsonStore).fullString);
}

function container(...items: object[]) {
    return { type: 'container', items };
}

afterEach(() => {
    vi.useRealTimers();
});

describe('State', () => {
    test('keeps an unused template cycle visible across tree edits until the JSON is corrected', () => {
        const state = createState();
        const doc = documentWith({ type: 'text', text: 'Original' });
        const cyclic = { ...doc, templates: { A: { type: 'B' }, B: { type: 'A' } } };
        state.setDivJson(doc);
        state.pushCommand(new SetJsonCommand(state, JSON.stringify(cyclic)));
        const error = { level: 'error', message: 'Cyclic template dependency: A -> B -> A' };
        expect(state.getEditorErrors()).toEqual([error]);

        const root = get(state.tree);
        state.pushCommand(new SetPropertyCommand(root, [{ leafId: root.id, property: 'text', value: 'Edited' }]));
        expect(state.getEditorErrors()).toEqual([error]);
        state.pushCommand(new SetJsonCommand(state, JSON.stringify(doc)));
        expect(state.getEditorErrors()).toEqual([]);
    });

    test('keeps cyclic templates and their instance data editable until the cycle is fixed', () => {
        const state = createState();
        const doc = documentWith({ type: 'A', items: [{ type: 'text', text: 'Keep me' }] });
        const cyclic = { ...doc, templates: { A: { type: 'B' }, B: { type: 'A' } } };
        state.setDivJson(cyclic);
        expect(state.getBaseType('A')).toBeNull();
        expect(exportJson(state)).toEqual(cyclic);

        const fixed = { ...doc, templates: { A: { type: 'B' }, B: { type: 'container' } } };
        state.pushCommand(new SetJsonCommand(state, JSON.stringify(fixed)));
        expect(state.getBaseType('A')).toBe('container');
        expect(get(state.tree).childs[0].props.json.text).toBe('Keep me');
        expect(exportJson(state)).toEqual(fixed);
    });

    test('preserves nested states, tabs and child order without exporting editor keys', () => {
        const state = createState();
        const tab = {
            title: 'Details',
            title_click_action: { log_id: 'details', url: 'https://example.com' },
            div: { type: 'text', text: 'Tab content' }
        };
        const item = { state_id: 'expanded', div: { type: 'tabs', items: [tab] } };
        const footer = { type: 'text', text: 'Footer' };
        state.setDivJson(documentWith({
            type: 'container',
            items: [{ type: 'state', states: [{ ...item, __key: 'internal' }] }, footer]
        }));

        expect(exportJson(state)).toEqual(documentWith({
            type: 'container',
            items: [{ type: 'state', states: [item] }, footer]
        }));
    });

    test('rejects a missing root div before replacing the document', () => {
        const state = createState();
        const original = documentWith({ type: 'text', text: 'Original' });
        state.setDivJson(original);

        expect(() => state.setDivJson({ card: { states: [{ state_id: 0 }] } })).toThrow();
        expect(exportJson(state)).toEqual(original);
    });
});

describe('SetJsonCommand', () => {
    function mergedEdits() {
        vi.useFakeTimers();
        const state = createState();
        state.setDivJson(documentWith({ type: 'text', text: 'Original' }));
        for (const text of ['Draft', 'Final']) {
            const doc = documentWith(container({ type: 'text', text }));
            state.pushCommand(new SetJsonCommand(state, JSON.stringify(doc)));
        }
        return state;
    }

    test('undo restores the tree and all card data, redo restores the replacement', () => {
        const state = createState();
        const original = {
            templates: { label: { type: 'text', $text: 'caption' } },
            card: {
                ...documentWith({ type: 'label', caption: 'Original' }).card,
                log_id: 'original',
                variables: [
                    {
                        type: 'dict',
                        name: 'local_palette',
                        value: { brand: { name: 'Brand', light: '#ffffff', dark: '#000000' } }
                    },
                    { type: 'integer', name: 'count', value: 1 }
                ],
                variable_triggers: [{
                    condition: '@{count > 0}',
                    actions: [{ log_id: 'start', url: 'div-action://timer?id=refresh&action=start' }]
                }],
                timers: [{
                    id: 'refresh',
                    duration: 1000,
                    end_actions: [{ log_id: 'finished', url: 'https://example.com' }]
                }]
            }
        };
        const replacement = {
            templates: {},
            card: {
                ...documentWith({ type: 'text', text: 'Replacement' }).card,
                log_id: 'replacement',
                variables: [{
                    type: 'dict',
                    name: 'local_palette',
                    value: { accent: { name: 'Accent', light: '#ff0000', dark: '#ff8800' } }
                }]
            }
        };
        state.setDivJson(original);
        expect(exportJson(state)).toEqual(original);

        state.pushCommand(new SetJsonCommand(state, JSON.stringify(replacement)));
        expect(exportJson(state)).toEqual(replacement);
        state.undo();
        expect(exportJson(state)).toEqual(original);

        state.redo();
        expect(exportJson(state)).toEqual(replacement);
    });

    test('redo after merged JSON edits retains the target of a later property change', () => {
        const state = mergedEdits();
        const root = get(state.tree);
        state.pushCommand(new SetPropertyCommand(root, [{ leafId: root.childs[0].id, property: 'text', value: 'Edited' }]));

        state.undo();
        state.undo();
        expect(exportJson(state)).toEqual(documentWith({ type: 'text', text: 'Original' }));
        state.redo();
        expect(exportJson(state)).toEqual(documentWith(container({ type: 'text', text: 'Final' })));
        state.redo();
        expect(exportJson(state)).toEqual(documentWith(container({ type: 'text', text: 'Edited' })));
    });

    test('undoing a new insertion after redo keeps the previously inserted child', () => {
        const state = mergedEdits();
        const add = (text: string) => {
            const root = get(state.tree);
            state.pushCommand(new AddLeafCommand({
                parentId: root.id,
                insertIndex: root.childs.length,
                leaf: state.divToLeaf({ type: 'text', text })
            }));
        };
        add('First');
        state.undo();
        state.undo();
        state.redo();
        state.redo();
        add('Second');
        state.undo();

        expect(exportJson(state)).toEqual(documentWith(container(
            { type: 'text', text: 'Final' },
            { type: 'text', text: 'First' }
        )));
    });

    test('redo reproduces the final document after merged edits to the palette and text', () => {
        vi.useFakeTimers();
        const state = createState();
        const withPalette = (name: string) => ({
            card: {
                ...documentWith({ type: 'text', text: 'Original' }).card,
                variables: [{
                    type: 'dict',
                    name: 'local_palette',
                    value: { brand: { name, light: '#ffffff', dark: '#000000' } }
                }]
            }
        });
        state.setDivJson(withPalette('Original'));
        state.pushCommand(new SetJsonCommand(state, JSON.stringify(withPalette('Edited'))));
        const replacement = documentWith({ type: 'text', text: 'New text' });
        state.pushCommand(new SetJsonCommand(state, JSON.stringify(replacement)));
        const edited = exportJson(state);
        expect(edited).toEqual(replacement);

        state.undo();
        state.redo();
        expect(exportJson(state)).toEqual(edited);
    });

    test('clears the old palette and resets a missing log ID even when other variables remain', () => {
        const state = createState();
        const { card } = documentWith({ type: 'text', text: 'Default' });
        state.setDivJson({
            card: {
                ...card,
                log_id: 'previous',
                variables: [{
                    type: 'dict',
                    name: 'local_palette',
                    value: { brand: { name: 'Brand', light: '#ffffff', dark: '#000000' } }
                }]
            }
        });
        const variables = [{ type: 'integer', name: 'count', value: 0 }];
        const replacement = { card: { states: card.states, variables } };
        state.pushCommand(new SetJsonCommand(state, JSON.stringify(replacement)));
        expect(exportJson(state).card).toEqual({ ...card, variables });
    });
});

describe('Property history', () => {
    test.each([
        { elapsed: 9999, expected: 'Original' },
        { elapsed: 10000, expected: 'Draft' }
    ])('undo after editing the same property $elapsed ms apart returns $expected', ({ elapsed, expected }) => {
        vi.useFakeTimers();
        const state = createState();
        state.setDivJson(documentWith({ type: 'text', text: 'Original' }));
        const root = get(state.tree);
        const edit = (value: string) => {
            state.pushCommand(new SetPropertyCommand(root, [{ leafId: root.id, property: 'text', value }]));
        };

        edit('Draft');
        vi.advanceTimersByTime(elapsed);
        edit('Final');
        state.undo();
        expect(root.props.json.text).toBe(expected);
        state.redo();
        expect(root.props.json.text).toBe('Final');
    });

    test('separates edits by leaf and property, then drops the old redo branch after a new edit', () => {
        vi.useFakeTimers();
        const state = createState();
        state.setDivJson(documentWith(container({ type: 'text', text: 'A' }, { type: 'text', text: 'B' })));
        const root = get(state.tree);
        const [first, second] = root.childs;
        const edit = (leafId: string, property: string, value: string | number) => {
            state.pushCommand(new SetPropertyCommand(root, [{ leafId, property, value }]));
        };

        edit(first.id, 'text', 'First');
        edit(second.id, 'text', 'Second');
        edit(second.id, 'font_size', 20);
        state.undo();
        expect(second.props.json).toEqual({ type: 'text', text: 'Second' });
        state.undo();
        expect(second.props.json.text).toBe('B');
        expect(first.props.json.text).toBe('First');

        edit(second.id, 'text', 'New');
        expect(get(state.currentRedoStore)).toBeUndefined();
        state.undo();
        expect(second.props.json.text).toBe('B');
        state.redo();
        expect(second.props.json.text).toBe('New');
    });
});

describe('State.renameState', () => {
    const summary = { state_id: 'summary', div: { type: 'text', text: 'Summary' } };
    const details = { state_id: 'details', div: { type: 'text', text: 'Details' } };

    test('keeps state identity and restores the inherited default when undo removes its override', () => {
        const state = createState();
        const component = { type: 'panel', initial_state: 'details', states: [summary, details] };
        const original = {
            ...documentWith(component),
            templates: { panel: { type: 'state', $default_state_id: 'initial_state' } }
        };
        state.setDivJson(structuredClone(original));
        const parent = get(state.tree);
        const [summaryLeaf, detailsLeaf] = parent.childs;
        parent.props.processedJson = { default_state_id: 'details' };
        state.selectedLeaf.set(parent);
        const snapshots: unknown[][] = [];
        const unsubscribe = state.selectedLeaf.subscribe(() => {
            snapshots.push([detailsLeaf.props.info.state_id, parent.props.json.default_state_id]);
        });

        state.renameState(detailsLeaf.id, 'expanded');
        state.renameState(detailsLeaf.id, 'full');
        expect(exportJson(state).card.states[0].div).toEqual({
            ...component, default_state_id: 'full', states: [summary, { ...details, state_id: 'full' }]
        });

        state.undo();
        state.undo();
        expect(exportJson(state)).toEqual(original);
        expect(Object.hasOwn(parent.props.json, 'default_state_id')).toBe(false);
        parent.props.processedJson = { default_state_id: 'summary' };
        state.redo();
        state.redo();
        unsubscribe();

        expect(snapshots).toEqual([
            ['details', undefined], ['expanded', 'expanded'], ['full', 'full'], ['expanded', 'expanded'],
            ['details', undefined], ['expanded', 'expanded'], ['full', 'full']
        ]);
        expect(get(state.tree)).toBe(parent);
        expect(get(state.selectedLeaf)).toBe(parent);
        expect(parent.childs[0]).toBe(summaryLeaf);
        expect(parent.childs[1]).toBe(detailsLeaf);
    });

    test.each([
        { firstId: 'summary', override: undefined, generatedId: '1', templateDefault: undefined },
        { firstId: '1', override: 'expanded', generatedId: 'state_0', templateDefault: '1' }
    ])('clearing an inherited default state ID keeps its serialized reference (override: $override)', ({
        firstId, override, generatedId, templateDefault
    }) => {
        const state = createState();
        const first = { ...summary, state_id: firstId };
        const component = { type: 'panel', initial_state: 'details', states: [first, details] };
        const original = {
            ...documentWith(component),
            templates: {
                panel: {
                    type: 'state',
                    $default_state_id: 'initial_state',
                    ...(templateDefault !== undefined ? { default_state_id: templateDefault } : {})
                }
            }
        };
        state.setDivJson(structuredClone(original));
        const parent = get(state.tree);
        const [, detailsLeaf] = parent.childs;
        parent.props.processedJson = { default_state_id: 'details' };
        if (override) {
            state.renameState(detailsLeaf.id, override);
        }
        const beforeClear = exportJson(state);

        state.renameState(detailsLeaf.id, '');
        const renamed = {
            ...component, default_state_id: generatedId, states: [first, { ...details, state_id: generatedId }]
        };
        const result = exportJson(state);
        expect(result.card.states[0].div).toEqual(renamed);
        const reopened = createState();
        reopened.setDivJson(result);
        expect(exportJson(reopened).card.states[0].div).toEqual(renamed);

        state.undo();
        expect(exportJson(state)).toEqual(beforeClear);
        expect(Object.hasOwn(parent.props.json, 'default_state_id')).toBe(override !== undefined);
        state.redo();
        expect(exportJson(state).card.states[0].div).toEqual(renamed);
    });

    test('clearing the default state ID removes its override until undo', () => {
        const state = createState();
        const component = { type: 'state', default_state_id: 'details', states: [summary, details] };
        state.setDivJson(structuredClone(documentWith(component)));
        const [, detailsLeaf] = get(state.tree).childs;

        state.renameState(detailsLeaf.id, '');
        expect(exportJson(state).card.states[0].div).not.toHaveProperty('default_state_id');
        state.undo();
        expect(exportJson(state).card.states[0].div).toEqual(component);
    });

    test('rejects a no-op and keeps the configured default when renaming another state', () => {
        const state = createState();
        const component = { type: 'state', default_state_id: 'details', states: [summary, details] };
        state.setDivJson(structuredClone(documentWith(component)));
        const [summaryLeaf] = get(state.tree).childs;

        state.renameState(summaryLeaf.id, 'summary');
        expect(get(state.currentUndoStore)).toBeUndefined();

        state.renameState(summaryLeaf.id, 'overview');
        expect(exportJson(state).card.states[0].div).toEqual({
            ...component, states: [{ ...summary, state_id: 'overview' }, details]
        });
        state.undo();
        expect(exportJson(state).card.states[0].div).toEqual(component);
    });

    test('ignores a missing leaf and components without a state parent', () => {
        const state = createState();
        const original = documentWith(container({ type: 'text', text: 'Child' }));
        state.setDivJson(structuredClone(original));
        const root = get(state.tree);

        state.renameState('missing', 'renamed');
        state.renameState(root.id, 'renamed');
        state.renameState(root.childs[0].id, 'renamed');

        expect(get(state.currentUndoStore)).toBeUndefined();
        expect(exportJson(state)).toEqual(original);
    });
});

describe('Deleting a State slot', () => {
    const summary = { state_id: 'summary', div: { type: 'text', text: 'Summary' } };
    const fallback = { state_id: 'fallback', div: { type: 'text', text: 'Fallback' } };
    const details = { state_id: 'details', div: { type: 'text', text: 'Details' } };

    test.each([
        { defaultId: 'details', nextDefault: undefined },
        { defaultId: 'fallback', nextDefault: 'fallback' },
        { defaultId: '@{state_selector}', nextDefault: '@{state_selector}' },
        { defaultId: 'unknown', nextDefault: 'unknown' }
    ])('changes only the local default that references the removed slot ($defaultId)', ({ defaultId, nextDefault }) => {
        const state = createState();
        const component = { type: 'state', default_state_id: defaultId, states: [summary, fallback, details] };
        const original = documentWith(component);
        const reduced = documentWith({
            type: 'state', ...(nextDefault ? { default_state_id: nextDefault } : {}), states: [summary, fallback]
        });
        state.setDivJson(structuredClone(original));
        const root = get(state.tree);

        state.pushCommand(new ReplaceLeafsCommand({ parentId: root.id, leafs: root.childs.slice(0, 2) }));
        expect(exportJson(state)).toEqual(reduced);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        state.redo();
        expect(exportJson(state)).toEqual(reduced);
    });

    function expectRenderedState(state: State, text: string) {
        const errors: unknown[] = [];
        const html = render({ json: exportJson(state), id: 'preview', onError: error => errors.push(error) });
        expect(errors).toEqual([]);
        expect(html).toContain(text);
    }

    test('uses the first surviving slot when a template instance loses its local default', () => {
        const state = createState();
        const component = { type: 'panel', id: 'panel', default_state_id: 'details', states: [summary, fallback, details] };
        const original = {
            ...documentWith(component),
            templates: { panel: { type: 'state', default_state_id: 'fallback' } }
        };
        const reduced = {
            ...original,
            card: documentWith({ ...component, default_state_id: 'summary', states: [summary, fallback] }).card
        };
        state.setDivJson(structuredClone(original));
        expectRenderedState(state, 'Details');
        const root = get(state.tree);

        expect(state.deleteLeaf(root.childs[2])).toBe(true);
        expect(exportJson(state)).toEqual(reduced);
        expectRenderedState(state, 'Summary');
        state.undo();
        expect(exportJson(state)).toEqual(original);
        state.redo();
        expect(exportJson(state)).toEqual(reduced);
        expectRenderedState(state, 'Summary');
    });

    test.each([
        {
            name: 'direct State',
            div: { type: 'state', default_state_id: 'd\\@{x}' },
            templates: {},
            nextDefault: undefined
        },
        {
            name: 'State template with a local default',
            div: { type: 'panel', default_state_id: 'd\\@{x}' },
            templates: { panel: { type: 'state', default_state_id: 'd\\@{x}' } },
            nextDefault: 's\\@{x}'
        }
    ])('updates a $name when removing an escaped default that contains expression syntax', ({
        div, templates, nextDefault
    }) => {
        const state = createState();
        const original = {
            ...documentWith({
                ...div, id: 'panel', states: [{ ...summary, state_id: 's@{x}' }, { ...details, state_id: 'd@{x}' }]
            }),
            templates
        };
        state.setDivJson(structuredClone(original));
        expectRenderedState(state, 'Details');
        const parent = get(state.tree);

        state.pushCommand(new ReplaceLeafsCommand({ parentId: parent.id, leafs: parent.childs.slice(0, 1) }));
        expectRenderedState(state, 'Summary');
        expect(exportJson(state).card.states[0].div.default_state_id).toBe(nextDefault);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        expectRenderedState(state, 'Details');
        state.redo();
        expectRenderedState(state, 'Summary');
    });

    test.each([
        { id: '0', otherStates: [] },
        {
            id: 'state_1',
            otherStates: [{ ...fallback, state_id: '0' }, { ...fallback, state_id: 'state_0' }]
        }
    ])('assigns the first unnamed slot the string ID $id when replacing a deleted local default', ({
        id, otherStates
    }) => {
        const state = createState();
        const original = {
            ...documentWith({ type: 'panel', id: 'panel', default_state_id: 'details', states: [summary, ...otherStates, details] }),
            templates: { panel: { type: 'state', default_state_id: 'details' } }
        };
        state.setDivJson(structuredClone(original));
        const root = get(state.tree);
        state.renameState(root.childs[0].id, '');
        expectRenderedState(state, 'Details');
        const beforeRemoval = exportJson(state);
        expect(beforeRemoval.card.states[0].div.states[0].state_id).toBe(0);

        expect(state.deleteLeaf(root.childs[root.childs.length - 1])).toBe(true);
        const reduced = {
            type: 'panel', id: 'panel', default_state_id: id, states: [{ ...summary, state_id: id }, ...otherStates]
        };
        expectRenderedState(state, 'Summary');
        expect(exportJson(state).card.states[0].div).toEqual(reduced);
        state.undo();
        expect(exportJson(state)).toEqual(beforeRemoval);
        expect(root.childs[0].props.info.state_id).toBe('');
        expectRenderedState(state, 'Details');
        state.redo();
        expect(exportJson(state).card.states[0].div).toEqual(reduced);
        expectRenderedState(state, 'Summary');
    });

    test('undo restores the prior slot metadata after a list deletion assigns its ID', () => {
        const state = createState();
        state.setDivJson({
            ...documentWith({ type: 'panel', id: 'panel', default_state_id: 'details', states: [summary, details] }),
            templates: { panel: { type: 'state', default_state_id: 'details' } }
        });
        const parent = get(state.tree);
        const [first] = parent.childs;
        state.renameState(first.id, '');
        const before = structuredClone(first.props.info);
        const replacement = { ...first, props: { ...first.props, info: { ...before, __key: 1 } } };

        state.pushCommand(new ReplaceLeafsCommand({ parentId: parent.id, leafs: [replacement] }));
        expect(parent.childs[0].props.info).toEqual({ ...before, __key: 1, state_id: '0' });
        state.undo();
        expect(parent.childs[0].props.info).toEqual(before);
        state.redo();
        expect(parent.childs[0].props.info).toEqual({ ...before, __key: 1, state_id: '0' });
    });

    test('removes a dangling default when moving the only child out of its slot', () => {
        const state = createState();
        const text = { type: 'text', text: 'Moved' };
        const original = documentWith(container({
            type: 'state', default_state_id: 'details', states: [summary, { ...details, div: container(text) }]
        }, container(fallback.div)));
        const moved = documentWith(container({ type: 'state', states: [summary] }, container(fallback.div, text)));
        state.setDivJson(structuredClone(original));
        const [source, target] = get(state.tree).childs;

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: source.childs[1].childs[0].id,
            newParentId: target.id,
            insertIndex: 1,
            indexBasis: 'final'
        }));
        expect(exportJson(state)).toEqual(moved);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        state.redo();
        expect(exportJson(state)).toEqual(moved);
    });
});

describe('Tree edits', () => {
    test('replacing nested tabs preserves the remaining subtree and its edit target across undo and redo', () => {
        const state = createState();
        const action = { log_id: 'details', url: 'https://example.com' };
        const details = {
            title: 'Details',
            title_click_action: action,
            div: { type: 'state', states: [{ state_id: 'expanded', div: { type: 'text', text: 'Nested' } }] }
        };
        const summary = { title: 'Summary', div: { type: 'text', text: 'Short' } };
        const obsolete = { title: 'Obsolete', div: { type: 'text', text: 'Old' } };
        const original = documentWith({ type: 'tabs', items: [summary, obsolete, details] });
        const replacement = documentWith({ type: 'tabs', items: [details, summary] });
        state.setDivJson(original);
        const root = get(state.tree);
        const [summaryLeaf, , detailsLeaf] = root.childs;
        const nestedId = detailsLeaf.childs[0].id;

        state.pushCommand(new ReplaceLeafsCommand({ parentId: root.id, leafs: [detailsLeaf, summaryLeaf] }));
        expect(exportJson(state)).toEqual(replacement);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        state.redo();
        expect(exportJson(state)).toEqual(replacement);

        const [restoredDetails] = root.childs;
        const [restoredText] = restoredDetails.childs;
        expect(restoredDetails.parent).toBe(root);
        expect(restoredText.parent).toBe(restoredDetails);
        expect(restoredText.id).toBe(nestedId);
        state.pushCommand(new SetPropertyCommand(root, [{ leafId: nestedId, property: 'text', value: 'Edited' }]));
        expect(exportJson(state).card.states[0].div.items[0].div.states[0].div.text).toBe('Edited');
    });

    test('undoing deletion preserves unparsed items of a cyclic template instance', () => {
        const state = createState();
        const unresolved = { type: 'A', items: [{ type: 'text', text: 'Keep me' }] };
        const original = {
            ...documentWith(container(unresolved, { type: 'text', text: 'Sibling' })),
            templates: { A: { type: 'A' } }
        };
        state.setDivJson(original);
        state.deleteLeaf(get(state.tree).childs[0]);
        state.undo();
        expect(exportJson(state)).toEqual(original);
    });

    test('moving the last child removes empty ancestors and undo restores their order and links', () => {
        const state = createState();
        const sibling = { type: 'text', text: 'Sibling' };
        const child = { type: 'text', text: 'Moved', font_size: 12 };
        const original = documentWith(container(container(sibling), container(container(child))));
        state.setDivJson(original);
        const root = get(state.tree);
        const [target, source] = root.childs;
        const leaf = source.childs[0].childs[0];
        const moved = documentWith(container(container({ ...child, font_size: 20 }, sibling)));

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: leaf.id,
            newParentId: target.id,
            insertIndex: 0,
            indexBasis: 'beforeRemoval',
            changes: [{ property: 'font_size', value: 20 }]
        }));
        expect(exportJson(state)).toEqual(moved);
        expect(target.childs[0].parent).toBe(target);

        state.undo();
        expect(exportJson(state)).toEqual(original);
        const restored = root.childs[1];
        expect(restored.parent).toBe(root);
        expect(restored.childs[0].parent).toBe(restored);
        expect(restored.childs[0].childs[0].parent).toBe(restored.childs[0]);
        state.redo();
        expect(exportJson(state)).toEqual(moved);
    });

    test('moving a child before a sibling accounts for an earlier removed branch', () => {
        const state = createState();
        const child = { type: 'text', text: 'Moved' };
        const first = { type: 'text', text: 'First' };
        const last = { type: 'text', text: 'Last' };
        const original = documentWith(container(container(container(child), first, last)));
        const moved = documentWith(container(container(first, child, last)));
        state.setDivJson(original);
        const target = get(state.tree).childs[0];

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: target.childs[0].childs[0].id,
            newParentId: target.id,
            insertIndex: 2,
            indexBasis: 'beforeRemoval'
        }));
        expect(exportJson(state)).toEqual(moved);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        state.redo();
        expect(exportJson(state)).toEqual(moved);
    });

    test('moving an only child inside its parent keeps the parent in the tree', () => {
        const state = createState();
        const original = documentWith(container(container({ type: 'text', text: 'Only child' })));
        state.setDivJson(original);
        const parent = get(state.tree).childs[0];

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: parent.childs[0].id,
            newParentId: parent.id,
            insertIndex: 0,
            indexBasis: 'beforeRemoval'
        }));
        expect(exportJson(state)).toEqual(original);
    });

    test.each([
        {
            name: 'state', field: 'states', component: { type: 'state', default_state_id: 'details' },
            info: { state_id: 'details' }
        },
        {
            name: 'tab', field: 'items', component: { type: 'tabs' },
            info: { title: 'Details', title_click_action: { log_id: 'details', url: 'https://example.com' } }
        }
    ])('moving into an ancestor keeps the $name slot metadata through undo and redo', ({ field, component, info }) => {
        const state = createState();
        const child = { type: 'text', text: 'Moved' };
        const withSlot = (div: object) => documentWith(container({ ...component, [field]: [{ ...info, div }] }));
        const original = withSlot(container(child));
        const moved = withSlot(child);
        state.setDivJson(structuredClone(original));
        const target = get(state.tree).childs[0];
        const slot = target.childs[0];
        const leaf = slot.childs[0];
        slot.props.info = { ...slot.props.info, __key: 'slot-key' };
        const slotInfo = structuredClone(slot.props.info);
        const leafInfo = structuredClone(leaf.props.info);

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: leaf.id,
            newParentId: target.id,
            insertIndex: 0,
            indexBasis: 'beforeRemoval'
        }));
        expect(exportJson(state)).toEqual(moved);
        expect(target.childs[0].props.info).toEqual(slotInfo);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        expect(target.childs[0].props.info).toEqual(slotInfo);
        expect(target.childs[0].childs[0].props.info).toEqual(leafInfo);
        state.redo();
        expect(exportJson(state)).toEqual(moved);
        expect(target.childs[0].props.info).toEqual(slotInfo);
    });

    test.each([
        { indexBasis: 'beforeRemoval', expected: ['B', 'A', 'C'] },
        { indexBasis: 'final', expected: ['B', 'C', 'A'] }
    ] as const)('moving forward within one parent interprets a $indexBasis index', ({ indexBasis, expected }) => {
        const state = createState();
        const item = (text: string) => ({ type: 'text', text });
        const original = documentWith(container(...['A', 'B', 'C'].map(item)));
        const moved = documentWith(container(...expected.map(item)));
        state.setDivJson(original);
        const target = get(state.tree);

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: target.childs[0].id,
            newParentId: target.id,
            insertIndex: 2,
            indexBasis
        }));
        expect(exportJson(state)).toEqual(moved);
        state.undo();
        expect(exportJson(state)).toEqual(original);
        state.redo();
        expect(exportJson(state)).toEqual(moved);
    });

    test('undoing deletion restores a template subtree with its custom items field', () => {
        const state = createState();
        const templates = { group: { type: 'container', $items: 'children' } };
        const group = { type: 'group', children: [{ type: 'text', text: 'Nested' }] };
        const sibling = { type: 'text', text: 'Sibling' };
        const original = { templates, card: documentWith(container(group, sibling)).card };
        state.setDivJson(original);
        const root = get(state.tree);

        state.deleteLeaf(root.childs[0]);
        expect(exportJson(state).card.states[0].div).toEqual(container(sibling));
        state.undo();
        expect(exportJson(state)).toEqual(original);
        expect(root.childs[0].childs[0].parent).toBe(root.childs[0]);
    });
});

describe('Palette history', () => {
    test('restores a deleted color at its reordered position through undo and redo', () => {
        const state = createState();
        const color = "@{getDictOptColor('#00ffffff', local_palette, 'accent', theme)}";
        const doc = documentWith({ type: 'text', text: 'Accent', text_color: color });
        const palette = {
            primary: { name: 'Primary', light: '#000000', dark: '#ffffff' },
            secondary: { name: 'Secondary', light: '#4169e1', dark: '#ff00ff' },
            accent: { name: 'Accent', light: '#ff0000', dark: '#00ff00' }
        };
        state.setDivJson({
            ...doc,
            card: {
                ...doc.card,
                variables: [{ type: 'dict', name: 'local_palette', value: palette }]
            }
        });
        const [, , accent] = get(state.palette);
        const paletteIds = () => get(state.palette).map(item => item.id);

        state.pushCommand(new ReorderPaletteItemCommand(['secondary', 'accent', 'primary']));
        state.pushCommand(new DeletePaletteItemCommand(accent));
        expect(paletteIds()).toEqual(['secondary', 'primary']);
        state.undo();
        expect(paletteIds()).toEqual(['secondary', 'accent', 'primary']);
        expect(get(state.palette)[1]).toEqual({ id: 'accent', ...palette.accent });
        expect(exportJson(state).card.states).toEqual(doc.card.states);
        state.undo();
        expect(paletteIds()).toEqual(['primary', 'secondary', 'accent']);
        state.redo();
        expect(paletteIds()).toEqual(['secondary', 'accent', 'primary']);
        state.redo();
        expect(paletteIds()).toEqual(['secondary', 'primary']);
    });
});
