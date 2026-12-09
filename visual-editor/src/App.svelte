<script lang="ts">
    import './theme.css';
    import { setContext } from 'svelte';
    import { get } from 'svelte/store';
    import SplitView, { type State as SplitViewState } from './lib/components/SplitView.svelte';
    import type { LanguageContext } from './lib/ctx/languageContext';
    import { LANGUAGE_CTX } from './lib/ctx/languageContext';
    import ContextMenu from './lib/components/ContextMenu.svelte';
    import type { CardLocale, EditorInstance, EditorOptions, FileDialogApi, FileLimits, FontFaceDesc, GetTranslationKey, GetTranslationSuggest, ImageConversion, Layout } from './lib';
    import LayoutColumn from './lib/components/LayoutColumn.svelte';
    import { APP_CTX, type AppContext, type ContextMenuApi, type RendererApi, type ShowErrors } from './lib/ctx/appContext';
    import { editorFabric as editorFabricInternal } from './lib/data/editorWrapper';
    import CustomTooltip from './lib/components/CustomTooltip.svelte';
    import Background2Dialog from './lib/components/prop-dialog/Background2Dialog.svelte';
    import Color2Dialog from './lib/components/prop-dialog/Color2Dialog.svelte';
    import File2Dialog from './lib/components/prop-dialog/File2Dialog.svelte';
    import Link2Dialog from './lib/components/prop-dialog/Link2Dialog.svelte';
    import Actions2Dialog from './lib/components/prop-dialog/Actions2Dialog.svelte';
    import TextAlign2Dialog from './lib/components/prop-dialog/TextAlign2Dialog.svelte';
    import InplaceEditorDialog from './lib/components/InplaceEditorDialog.svelte';
    import Tanker2Dialog from './lib/components/prop-dialog/Tanker2Dialog.svelte';
    import Expression2Dialog from './lib/components/prop-dialog/Expression2Dialog.svelte';
    import { onGlobalKeydown } from './lib/utils/keybinder/keybinder';
    import { loadFileAsBase64 } from './lib/utils/loadFileAsBase64';
    import VideoSourcesDialog from './lib/components/prop-dialog/VideoSourcesDialog.svelte';
    import type { State } from './lib/data/state';
    import SelectOptionsDialog from './lib/components/prop-dialog/SelectOptionsDialog.svelte';
    import ItemsListDialog from './lib/components/prop-dialog/ItemsListDialog.svelte';

    export let state: State;

    export let layout: Layout = [
        {
            items: ['new-component', 'component-tree']
        },
        {
            items: ['preview'],
            weight: 3
        },
        {
            items: ['component-props:code']
        }
    ];

    export let shadowRoot: ShadowRoot | undefined = undefined;

    export let actionLogUrlVariable = '';

    export let cardLocales: CardLocale[] = [];

    export let previewWarnFileLimit = 10000;
    export let previewErrorFileLimit = Infinity;
    export let warnFileLimit = Infinity;
    export let errorFileLimit = Infinity;

    export let fileLimits: FileLimits | undefined = undefined;

    export let rootConfigurable = false;

    export let customFontFaces: FontFaceDesc[] = [];

    export let directionSelector = false;

    export let perThemeProps = get(state.paletteEnabled);

    export let imageConversion: ImageConversion | undefined;

    export let viewportList: string[] = [
        '320x568',
        '360x640',
        '375x667',
        '414x896',
        '768x1024'
    ];

    export let storedState: string | undefined = undefined;
    export let onStoredStateChange: ((storedState: string) => void) | undefined = undefined;

    export let uploadFile: (file: File) => Promise<string> = loadFileAsBase64;

    export let editorFabric: (opts: EditorOptions) => EditorInstance = editorFabricInternal;

    export let getTranslationSuggest: GetTranslationSuggest | undefined = undefined;

    export let getTranslationKey: GetTranslationKey | undefined = undefined;

    export let fileDialogApi: FileDialogApi | undefined = undefined;

    export function setLayout(newLayout: Layout): void {
        layout = newLayout;
    }

    const {
        themeStore,
        lang,
        l10n,
        l10nString
    } = state;

    let rendererApi: RendererApi = {
        containerProps() {
            return {
                width: 0,
                height: 0
            };
        },
        evalJson(_json) {
            return {};
        },
        focus() {
        },
        selectedElemProps() {
            return null;
        },
    };

    let splitViewStoredState: SplitViewState | undefined;
    if (storedState) {
        try {
            splitViewStoredState = JSON.parse(storedState).splitView;
        } catch {
            // to nothing
        }
    }

    let showErrors: ShowErrors = () => {};

    let contextMenu: ContextMenuApi = {
        toggle() {},
        hide() {},
    };

    let splitView: SplitView;
    let inplaceEditor: InplaceEditorDialog;
    let actions2Dialog: Actions2Dialog;
    let background2Dialog: Background2Dialog;
    let color2Dialog: Color2Dialog;
    let expression2Dialog: Expression2Dialog;
    let file2Dialog: File2Dialog;
    let link2Dialog: Link2Dialog;
    let tanker2Dialog: Tanker2Dialog;
    let textAlign2Dialog: TextAlign2Dialog;
    let videoSourcesDialog: VideoSourcesDialog;
    let selectOptionsDialog: SelectOptionsDialog;
    let itemsListDialog: ItemsListDialog;

    let isCustomFileDialogShown = false;

    setContext<LanguageContext>(LANGUAGE_CTX, {
        lang,
        getLanguage(): string {
            return get(lang);
        },
        l10n,
        l10nString,
    });

    setContext<AppContext>(APP_CTX, {
        state,
        uploadFile,
        editorFabric,
        shadowRoot,
        ownerDocument: shadowRoot || document,
        getSelection() {
            // Incorrect TypeScript DOM typings
            if (shadowRoot && 'getSelection' in shadowRoot && typeof shadowRoot.getSelection === 'function') {
                return shadowRoot.getSelection();
            }
            return window.getSelection();
        },
        actionLogUrlVariable,
        cardLocales,
        getTranslationSuggest,
        getTranslationKey,
        previewWarnFileLimit,
        previewErrorFileLimit,
        warnFileLimit,
        errorFileLimit,
        fileLimits,
        rootConfigurable,
        customFontFaces,
        directionSelector,
        perThemeProps,
        imageConversion,
        viewportList,

        rendererApi() {
            return rendererApi;
        },
        setRendererApi(api) {
            rendererApi = api;
        },

        showErrors: (...args) => {
            showErrors(...args);
        },
        setShowErrors(fn) {
            showErrors = fn;
        },

        contextMenu() {
            return contextMenu;
        },

        setContextMenuApi(api) {
            contextMenu = api;
        },

        inplaceEditor() {
            return {
                show(props) {
                    inplaceEditor.show(props);
                },
                hide() {
                    inplaceEditor.hide();
                },
                setPosition(left, top) {
                    inplaceEditor.setPosition(left, top);
                }
            };
        },

        actions2Dialog() {
            return {
                show(props) {
                    actions2Dialog.show(props);
                },
                hide() {
                    actions2Dialog.hide();
                }
            };
        },

        background2Dialog() {
            return {
                show(props) {
                    background2Dialog.show(props);
                },
                hide() {
                    background2Dialog.hide();
                }
            };
        },

        color2Dialog() {
            return {
                show(props) {
                    color2Dialog.show(props);
                },
                hide() {
                    color2Dialog.hide();
                }
            };
        },

        expression2Dialog() {
            return {
                show(props) {
                    expression2Dialog.show(props);
                },
                hide() {
                    expression2Dialog.hide();
                },
            };
        },

        file2Dialog() {
            return {
                show(props) {
                    if (fileDialogApi?.canShow(props)) {
                        fileDialogApi.show(props);
                        isCustomFileDialogShown = true;
                    } else {
                        file2Dialog.show(props);
                        isCustomFileDialogShown = false;
                    }
                },
                hide() {
                    if (isCustomFileDialogShown) {
                        fileDialogApi?.hide();
                    } else {
                        file2Dialog.hide();
                    }
                }
            };
        },

        link2Dialog() {
            return {
                show(props) {
                    link2Dialog.show(props);
                },
                hide() {
                    link2Dialog.hide();
                }
            };
        },

        tanker2Dialog() {
            return {
                show(props) {
                    tanker2Dialog.show(props);
                },
                hide() {
                    tanker2Dialog.hide();
                }
            };
        },

        textAlign2Dialog() {
            return {
                show(props) {
                    textAlign2Dialog.show(props);
                },
                hide() {
                    textAlign2Dialog.hide();
                }
            };
        },

        videoSource2Dialog() {
            return {
                show(props) {
                    videoSourcesDialog.show(props);
                },
                hide() {
                    videoSourcesDialog.hide();
                }
            };
        },

        selectOptionsDialog() {
            return {
                show(props) {
                    selectOptionsDialog.show(props);
                },
                hide() {
                    selectOptionsDialog.hide();
                }
            };
        },

        itemsListDialog() {
            return {
                show(props) {
                    itemsListDialog.show(props);
                },
                hide() {
                    itemsListDialog.hide();
                }
            };
        },
    });

    $: components = layout.map(column => {
        return {
            component: LayoutColumn,
            weight: column.weight || 1,
            minSize: column.minWidth,
            key: column.items.join(','),
            props: {
                items: column.items
            }
        };
    });

    let currentTooltipOwner: HTMLElement | null = null;

    function onMouseOver(event: MouseEvent): void {
        const target = event.target;
        if (!(target instanceof HTMLElement)) {
            return;
        }
        const owner = target.closest('[data-custom-tooltip]');
        if (owner && owner instanceof HTMLElement && owner !== currentTooltipOwner) {
            currentTooltipOwner = owner;
        }
    }

    function onMouseOut(event: MouseEvent): void {
        const target = event.target;

        if (!(target instanceof Node)) {
            return;
        }

        if (currentTooltipOwner && !currentTooltipOwner.contains(target)) {
            currentTooltipOwner = null;
        }
    }

    function onSplitViewStateChange(event: CustomEvent<SplitViewState>): void {
        onStoredStateChange?.(JSON.stringify({
            splitView: event.detail
        }));
    }
</script>

<!-- svelte-ignore a11y_no_static_element_interactions -->
<!-- svelte-ignore a11y_mouse_events_have_key_events -->
<div
    class="app divkit-editor-theme"
    class:app_dark={$themeStore === 'dark'}
    on:mouseover={onMouseOver}
    on:mouseout={onMouseOut}
    on:keydown={onGlobalKeydown}
>
    <main class="main">
        <SplitView
            bind:this={splitView}
            {components}
            storedState={splitViewStoredState}
            on:stateChange={onSplitViewStateChange}
        />
    </main>

    <ContextMenu />
    <Background2Dialog bind:this={background2Dialog} />
    <Color2Dialog bind:this={color2Dialog} />
    <File2Dialog bind:this={file2Dialog} />
    <Link2Dialog bind:this={link2Dialog} />
    <Actions2Dialog bind:this={actions2Dialog} />
    <TextAlign2Dialog bind:this={textAlign2Dialog} />
    <Tanker2Dialog bind:this={tanker2Dialog} />
    <Expression2Dialog bind:this={expression2Dialog} />
    <InplaceEditorDialog bind:this={inplaceEditor} />
    <VideoSourcesDialog bind:this={videoSourcesDialog} />
    <SelectOptionsDialog bind:this={selectOptionsDialog} />
    <ItemsListDialog bind:this={itemsListDialog} />

    <CustomTooltip owner={currentTooltipOwner} />
</div>

<style>
    .app {
        position: relative;
        z-index: 0;
        width: 100%;
        height: 100%;
    }

    .main {
        display: flex;
        flex-direction: column;
        flex: 1 1 auto;
        width: 100%;
        height: 100%;
        color: var(--text-primary);
        background-color: var(--background-primary);
    }

    /* ::backgrop doesn't inherit vars */
    .app :global(dialog::backdrop) {
        /* applied-overlay */
        --dialog-backdrop: rgba(0, 0, 0, 0.12);
    }

    .app_dark :global(dialog::backdrop) {
        /* applied-overlay */
        --dialog-backdrop: rgba(0, 0, 0, 0.4);
    }

    .app :global(::-webkit-scrollbar) {
        display: block;
        width: 6px;
        height: 6px;
    }

    .app :global(::-webkit-scrollbar-button) {
        display: none;
    }

    .app :global(::-webkit-scrollbar-track) {
        background-color: transparent;
    }

    .app :global(::-webkit-scrollbar-track-piece) {
        background-color: transparent;
    }

    .app :global(::-webkit-scrollbar-thumb) {
        background-color: var(--fill-transparent-2);
    }

    .app :global(:hover::-webkit-scrollbar-thumb) {
        background-color: var(--fill-transparent-25);
    }

    .app :global(::-webkit-scrollbar-thumb:hover) {
        background-color: var(--fill-transparent-3);
    }

    .app :global(::-webkit-scrollbar-thumb:active) {
        background-color: var(--fill-transparent-4);
    }
</style>
