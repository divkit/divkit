import { get } from 'svelte/store';
import type { State } from '../state';
import { BaseCommand } from './base';

function captureDocument(state: State) {
    return {
        tree: get(state.tree),
        logId: get(state.rootLogId),
        templates: state.userTemplates,
        palette: get(state.palette),
        variables: get(state.customVariables),
        triggers: get(state.variableTriggers),
        timers: get(state.timers)
    };
}

type DocumentSnapshot = ReturnType<typeof captureDocument>;

function restoreDocument(state: State, snapshot: DocumentSnapshot) {
    state.setUserTemplates(snapshot.templates);
    state.rootLogId.set(snapshot.logId);
    state.palette.set(snapshot.palette);
    state.customVariables.set(snapshot.variables);
    state.variableTriggers.set(snapshot.triggers);
    state.timers.set(snapshot.timers);
    state.tree.set(snapshot.tree);
}

export class SetJsonCommand extends BaseCommand {
    private before: DocumentSnapshot;
    private after: string | DocumentSnapshot;

    constructor(state: State, json: string) {
        super();

        this.before = captureDocument(state);
        this.after = json;
    }

    undo(state: State): void {
        restoreDocument(state, this.before);
    }

    redo(state: State): void {
        if (typeof this.after === 'string') {
            state.setDivJson(JSON.parse(this.after));
            this.after = captureDocument(state);
        } else {
            restoreDocument(state, this.after);
        }
    }

    mergeMeWith(other: this): void {
        this.after = other.after;
    }

    toLangKey(): string {
        return 'commands.set_json';
    }
}
