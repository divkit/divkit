import type { DivAction } from '../../types/divjson';
import type { TreeLeaf } from '../ctx/tree';

export interface ItemStates {
    div: {
        type: string;
        __leafId?: string;
    };
    state_id: string;
}

export interface ItemTabs {
    div: {
        type: string;
        __leafId?: string;
    };
    title: string;
    title_click_action?: DivAction;
}

export type Item = ItemStates | ItemTabs;

export function getNewStateId(parent: TreeLeaf): string {
    let counter = 0;
    let stateId = 'state_' + counter;
    while (parent.childs.some(child => child.props?.info?.state_id === stateId)) {
        ++counter;
        stateId = 'state_' + counter;
    }
    return stateId;
}

export function getStateIdForUnnamedSlot(parent: TreeLeaf, slotIndex: number): string {
    const indexId = String(slotIndex);
    const indexIdTaken = parent.childs.some((child, index) => {
        return index !== slotIndex && String(child.props.info?.state_id || index) === indexId;
    });
    return indexIdTaken ? getNewStateId(parent) : indexId;
}
