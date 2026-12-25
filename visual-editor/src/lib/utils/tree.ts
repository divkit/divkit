import type { TreeLeaf } from '../ctx/tree';

export function treeLeafContains(leafA: TreeLeaf, leafB: TreeLeaf): boolean {
    if (leafA === leafB) {
        return true;
    }

    for (const child of leafA.childs) {
        if (treeLeafContains(child, leafB)) {
            return true;
        }
    }

    return false;
}

export function walk(root: TreeLeaf, cb: (leaf: TreeLeaf) => void): void {
    const queue = [root];

    while (queue.length) {
        const item = queue.shift() as TreeLeaf;
        cb(item);
        queue.push(...item.childs);
    }
}

export function findLeaf(root: TreeLeaf, childId: string): TreeLeaf | undefined {
    let res: TreeLeaf | undefined;

    walk(root, leaf => {
        if (leaf.id === childId) {
            res = leaf;
        }
    });

    return res;
}

export function structuredCopyLeaf(leaf: TreeLeaf, parent?: TreeLeaf): TreeLeaf {
    const res: TreeLeaf = {
        ...leaf,
        props: {
            info: leaf.props.info,
            fromDataField: leaf.props.fromDataField,
            json: {
                ...leaf.props.json,
                items: leaf.childs.length ? undefined : leaf.props.json.items
            }
        },
        parent: parent ? parent : undefined
    };

    res.childs = leaf.childs.map(child => structuredCopyLeaf(child, res));

    return res;
}

export interface RemoveLeafData {
    parentId: string;
    insertIndex: number;
    leaf: TreeLeaf
}

export function getRemovalCascade(
    leaf: TreeLeaf | undefined,
    preserveParent?: TreeLeaf
): { leaf: TreeLeaf; parent: TreeLeaf }[] {
    const removals = [];
    while (leaf?.parent) {
        const parent: TreeLeaf = leaf.parent;
        removals.push({ leaf, parent });
        if (parent === preserveParent || parent.childs.length !== 1) {
            break;
        }
        leaf = parent;
    }
    return removals;
}

export function cascadeRemoveLeaf(root: TreeLeaf, leafId: string, preserveParent?: TreeLeaf): RemoveLeafData[] {
    return getRemovalCascade(findLeaf(root, leafId), preserveParent).map(({ leaf, parent }) => {
        const data = {
            insertIndex: parent.childs.indexOf(leaf),
            parentId: parent.id,
            leaf: structuredCopyLeaf(leaf)
        };
        parent.childs = parent.childs.filter(it => it.id !== leaf.id);
        return data;
    });
}
