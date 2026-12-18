import { afterEach, describe, expect, test, vi } from 'vitest';
import type { EditorOptions } from '../../lib';
import { createEditor } from './editor';
import { editorFabric } from './editorWrapper';

vi.mock('./editor', () => ({ createEditor: vi.fn() }));

describe('editorFabric', () => {
    const options: EditorOptions = {
        node: {} as HTMLElement,
        value: 'initial',
        theme: 'light',
        readOnly: true,
        onChange: vi.fn(),
        onOver: vi.fn(),
        onClick: vi.fn()
    };

    afterEach(() => {
        vi.clearAllMocks();
    });

    test('applies the last updates made during loading even when clearing the text and enabling editing', async() => {
        const state: Partial<EditorOptions> = {};
        vi.mocked(createEditor).mockImplementationOnce(opts => {
            state.value = opts.value;
            state.readOnly = opts.readOnly;
            return {
                setValue(value) {
                    state.value = value;
                },
                setReadOnly(readOnly) {
                    state.readOnly = readOnly;
                },
                setTheme: vi.fn(),
                revealLoc: vi.fn(),
                decorateRanges: vi.fn(),
                isFocused: vi.fn(),
                destroy: vi.fn()
            };
        });

        const editor = editorFabric(options);
        editor.setValue('intermediate');
        editor.setValue('');
        editor.setReadOnly(true);
        editor.setReadOnly(false);
        await vi.dynamicImportSettled();

        expect(state).toEqual({ value: '', readOnly: false });
    });

    test('skips creation if destroyed before loading completes', async() => {
        const editor = editorFabric(options);
        editor.destroy();
        await vi.dynamicImportSettled();

        expect(createEditor).not.toHaveBeenCalled();
    });
});
