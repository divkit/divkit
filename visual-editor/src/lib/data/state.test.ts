import { get } from 'svelte/store';
import { afterEach, describe, expect, test, vi } from 'vitest';
import { AddLeafCommand } from './commands/addLeaf';
import { MoveLeafCommand } from './commands/moveLeaf';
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

describe('Tree edits', () => {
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

    test('moving an only child inside its parent keeps the parent in the tree', () => {
        const state = createState();
        const original = documentWith(container(container({ type: 'text', text: 'Only child' })));
        state.setDivJson(original);
        const parent = get(state.tree).childs[0];

        state.pushCommand(new MoveLeafCommand(state, {
            leafId: parent.childs[0].id,
            newParentId: parent.id,
            insertIndex: 0
        }));
        expect(exportJson(state)).toEqual(original);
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
