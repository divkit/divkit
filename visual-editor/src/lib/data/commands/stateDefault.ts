import type { TreeLeaf } from '../../ctx/tree';
import { escapeExpression, getExpressionLiteral } from '../../utils/expressions';
import { getStateIdForUnnamedSlot } from '../../utils/items';
import { findLeaf, type RemoveLeafData } from '../../utils/tree';
import type { State } from '../state';

export interface StateDefaultChange {
    parentId: string;
    before: string;
    slot?: {
        leafId: string;
        info: unknown;
    };
}

function setFirstDefaultState(parent: TreeLeaf, change: StateDefaultChange): void {
    const first = parent.childs[0];
    const firstId: unknown = first.props.info?.state_id;
    if (typeof firstId === 'string' && firstId) {
        parent.props.json.default_state_id = escapeExpression(firstId);
        return;
    }

    const stateId = getStateIdForUnnamedSlot(parent, 0);
    change.slot = { leafId: first.id, info: first.props.info };
    first.props.info = { ...first.props.info, state_id: stateId };
    parent.props.json.default_state_id = stateId;
}

function hasStateId(children: TreeLeaf[], stateId: string): boolean {
    return children.some(child => child.props.info?.state_id === stateId);
}

export function updateDefaultStateAfterRemoval(
    state: State,
    parent: TreeLeaf,
    previousChildren: TreeLeaf[]
): StateDefaultChange | undefined {
    const before: unknown = parent.props.json.default_state_id;
    if (typeof before !== 'string' || !parent.childs.length || state.getBaseType(parent.props.json.type) !== 'state') {
        return;
    }
    const current = getExpressionLiteral(before);
    if (!current || hasStateId(parent.childs, current) || !hasStateId(previousChildren, current)) {
        return;
    }

    const change: StateDefaultChange = { parentId: parent.id, before };
    if (parent.props.json.type === 'state') {
        delete parent.props.json.default_state_id;
    } else {
        // A local ID keeps the first surviving slot selected on a template instance.
        setFirstDefaultState(parent, change);
    }
    return change;
}

export function updateDefaultStateAfterCascade(
    state: State,
    root: TreeLeaf,
    removals: RemoveLeafData[]
): StateDefaultChange | undefined {
    const finalRemoval = removals.at(-1);
    const parent = finalRemoval && findLeaf(root, finalRemoval.parentId);
    if (parent) {
        return updateDefaultStateAfterRemoval(state, parent, [finalRemoval.leaf]);
    }
}

export function restoreStateDefault(root: TreeLeaf, change: StateDefaultChange | undefined): void {
    if (!change) {
        return;
    }

    const parent = findLeaf(root, change.parentId);
    if (!parent) {
        return;
    }
    const slot = change.slot;
    const leaf = slot && parent.childs.find(child => child.id === slot.leafId);
    if (leaf) {
        leaf.props.info = slot.info;
    }
    parent.props.json.default_state_id = change.before;
}
