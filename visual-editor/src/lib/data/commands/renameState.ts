import { get } from 'svelte/store';
import type { TreeLeaf } from '../../ctx/tree';
import { getStateIdForUnnamedSlot } from '../../utils/items';
import type { State } from '../state';
import { BaseCommand } from './base';

interface StateSnapshot {
    stateId: string | number | undefined;
    defaultStateId: string | undefined;
}

function hasTemplateDefaultStateId(state: State, parent: TreeLeaf): boolean {
    let type = parent.props.json.type;
    while (typeof type === 'string') {
        const template = state.userTemplates.get(type);
        if (!template) {
            break;
        }
        if (typeof template.default_state_id === 'string' || typeof template.$default_state_id === 'string') {
            return true;
        }
        type = template.type;
    }
    return false;
}

export class RenameStateCommand extends BaseCommand {
    private readonly leafId: string;
    private readonly before: StateSnapshot;
    private readonly after: StateSnapshot;

    constructor(state: State, leaf: TreeLeaf, parent: TreeLeaf, stateId: string) {
        super();

        const previousStateId = leaf.props.info?.state_id;
        const rawDefaultStateId = parent.props.json.default_state_id;
        const defaultStateId = rawDefaultStateId ?? parent.props.processedJson?.default_state_id;
        const renamesDefault = defaultStateId !== undefined && defaultStateId === previousStateId;

        let nextStateId = stateId;
        if (
            renamesDefault && !stateId &&
            (rawDefaultStateId === undefined || hasTemplateDefaultStateId(state, parent))
        ) {
            nextStateId = getStateIdForUnnamedSlot(parent, parent.childs.indexOf(leaf));
        }

        this.leafId = leaf.id;
        this.before = {
            stateId: previousStateId,
            defaultStateId: rawDefaultStateId
        };
        this.after = {
            stateId: nextStateId,
            defaultStateId: renamesDefault ? nextStateId || undefined : rawDefaultStateId
        };
    }

    private apply(state: State, snapshot: StateSnapshot): void {
        const leaf = state.getChild(this.leafId);
        if (!leaf?.parent) {
            return;
        }

        const parent = leaf.parent;
        const info = { ...leaf.props.info };
        if (snapshot.stateId === undefined) {
            delete info.state_id;
        } else {
            info.state_id = snapshot.stateId;
        }
        leaf.props.info = info;

        if (this.before.defaultStateId !== this.after.defaultStateId) {
            if (snapshot.defaultStateId === undefined) {
                delete parent.props.json.default_state_id;
            } else {
                parent.props.json.default_state_id = snapshot.defaultStateId;
            }
        }

        const selected = get(state.selectedLeaf);
        if (selected === parent || selected === leaf) {
            state.selectedLeaf.set(selected);
        }
    }

    undo(state: State): void {
        this.apply(state, this.before);
    }

    redo(state: State): void {
        this.apply(state, this.after);
    }

    canMerge(_other: BaseCommand): boolean {
        return false;
    }

    mergeMeWith(_other: this): void {
        throw new Error('Cannot merge RenameStateCommand');
    }

    toLangKey(): string {
        return 'commands.rename_state';
    }
}
