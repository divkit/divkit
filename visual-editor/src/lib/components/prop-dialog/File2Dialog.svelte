<script lang="ts" context="module">
    const SUBTYPE_TO_LIMIT = {
        '': 'image',
        image: 'image',
        gif: 'image',
        lottie: 'lottie',
        video: 'video',
        image_preview: 'preview'
    } as const;
</script>

<script lang="ts">
    import { getContext, onDestroy } from 'svelte';
    import { slide } from 'svelte/transition';

    import type { AnimationItem } from 'lottie-web';
    import type { VideoSource } from '@divkitframework/divkit/typings/common.d.ts';
    import type { FileDialogCallback, FileDialogShowProps, FileDialogValue } from '../../../lib';
    import Text from '../controls/Text.svelte';
    import ContextDialog from './ContextDialog.svelte';
    import { LANGUAGE_CTX, type LanguageContext } from '../../ctx/languageContext';
    import Button2 from '../controls/Button2.svelte';
    import { APP_CTX, type AppContext } from '../../ctx/appContext';
    import loaderImage from '../../../assets/loader.svg?raw';
    import trashIcon from '../../../assets/trash.svg?raw';
    import generateIcon from '../../../assets/generate.svg?raw';
    import { loadFileAsBase64 } from '../../utils/loadFileAsBase64';
    import { calcFileSizeMod, getFileSize } from '../../utils/fileSize';
    import { hasRequestVideoFrame } from '../../utils/hasRequestVideoFrame';
    import Select from '../Select.svelte';
    import { formatFileSize } from '../../utils/formatFileSize';
    import { Truthy } from '../../utils/truthy';
    import { convertedFileName } from '../../utils/convertedFileName';

    const { l10nString } = getContext<LanguageContext>(LANGUAGE_CTX);
    const {
        uploadFile,
        previewWarnFileLimit,
        previewErrorFileLimit,
        warnFileLimit,
        errorFileLimit,
        fileLimits,
        imageConversion
    } = getContext<AppContext>(APP_CTX);

    const FILE_FILTER = {
        image: 'image/png, image/jpeg, image/webp, image/avif, image/svg+xml',
        gif: 'image/gif',
        lottie: 'text/json, application/json',
        video: 'video/mp4, video/mpeg, video/ogg, video/quicktime, video/webm'
    };
    const FILE_FILTER_SETS = Object.keys(FILE_FILTER).reduce<Record<string, Set<string>>>((acc, item) => {
        acc[item] = new Set(FILE_FILTER[item as keyof typeof FILE_FILTER].split(',').map(it => it.trim()));
        return acc;
    }, {});

    function updateLottie(_url: string): void {
        if (lottieItem) {
            lottieItem.destroy();
            lottieItem = null;
            if (lottieWrapper) {
                lottieWrapper.parentNode?.removeChild(lottieWrapper);
            }
        }

        if (value.url) {
            const url = value.url;
            import('../../data/lottieApi').then(({ loadAnimation }) => {
                if (url !== value.url) {
                    return;
                }
                lottieWrapper = document.createElement('div');
                lottieWrapper.className = 'file2-dialog__lottie-wrapper';
                previewNode.appendChild(lottieWrapper);
                lottieItem = loadAnimation({
                    container: lottieWrapper,
                    path: url,
                    renderer: 'svg',
                    loop: true
                });

                playbackToggle = true;

                lottieItem.addEventListener('data_ready', () => {
                    if (!lottieItem) {
                        return;
                    }

                    playbackInfo = {
                        current: 0,
                        duration: lottieItem.totalFrames / lottieItem.frameRate
                    };

                    lottieItem.addEventListener('enterFrame', () => {
                        if (lottieItem) {
                            playbackInfo.current = lottieItem.currentFrame / lottieItem.frameRate;
                        }
                    });
                });
            });
        }
    }

    $: if (isShown) {
        if (!disabled) {
            callback(value);
        }

        if (subtype === 'lottie') {
            updateLottie(value.url || '');
        } else {
            imagePreviewError = false;
        }

        /* if (subtype === 'video') {
            updateVideo();
        } */
    }

    export function show(props: FileDialogShowProps): void {
        resetFileRequests();
        callback = props.callback;
        target = props.target;
        value = props.value;
        title = props.title;
        hasSize = props.hasSize;
        hasAlign = props.hasAlign;
        hasDelete = props.hasDelete;
        subtype = props.subtype;
        commonSubtype = subtype === 'image_preview' ? 'image' : subtype;
        imagePreviewError = false;
        direction = props.direction;
        onHide = props.onHide;
        disabled = props.disabled || false;
        generateFromVideo = props.generateFromVideo;
        generateFromLottie = props.generateFromLottie;
        showError = false;
        isShown = true;
        playbackToggle = true;
        playbackInfo = {
            current: 0,
            duration: 0
        };
        convertTo = '';
        originalSize = 0;
        convertedFile = undefined;

        loadFileSize();
    }

    export function hide(): void {
        dialog?.hide();
    }

    let target: HTMLElement;
    let isShown = false;
    let hasSize: boolean | undefined = false;
    let hasAlign: boolean | undefined = false;
    let hasDelete: boolean | undefined = false;
    let value: FileDialogValue = {
        url: '',
        width: 0,
        height: 0
    };
    let callback: FileDialogCallback;
    let title = '';
    let subtype: '' | 'image' | 'gif' | 'lottie' | 'video' | 'image_preview' = '';
    let commonSubtype = '';
    let lottieItem: AnimationItem | null;
    let previewNode: HTMLElement;
    let lottieWrapper: HTMLElement | null = null;
    let globalDragOver = false;
    let globalDragOverSet = new Set<HTMLElement>();
    let dragOver = false;
    let loading = false;
    let uploadRequest = 0;
    let sizeRequest = 0;
    let showError: false | 'load' | 'big' | 'big-warn' = false;
    let imagePreviewError = false;
    let direction: 'left' | 'right' | undefined;
    let onHide: (() => void) | undefined;
    let disabled = false;
    let generateFromVideo: VideoSource[] | undefined;
    let generateFromLottie: string | undefined;
    let dialog: ContextDialog | undefined;
    let playbackInfo = {
        duration: 0,
        current: 0
    };
    let playbackToggle = true;
    let playbackInput: HTMLInputElement;
    let playbackPointerDown = false;
    let videoElem: HTMLVideoElement;
    let convertTo = '';
    let originalSize = 0;
    let convertedFile: File | undefined;

    $: showFileSelect = !value.url;

    $: placeholder = subtype ? $l10nString(`file.${commonSubtype}_placeholder`) : '';

    $: fileFilter = subtype ? FILE_FILTER[commonSubtype as keyof typeof FILE_FILTER] : '';

    function onClose(): void {
        resetFileRequests();
        if (lottieItem) {
            lottieItem.destroy();
            lottieItem = null;
        }
        playbackInfo = {
            duration: 0,
            current: 0
        };

        isShown = false;
        onHide?.();
    }

    function resetFileRequests(): void {
        ++uploadRequest;
        ++sizeRequest;
        loading = false;
    }

    function upload(file: File): Promise<void> {
        if (fileLimits?.upload) {
            if (subtype !== 'image_preview' && fileLimits.upload.error !== undefined && file.size > fileLimits.upload.error) {
                showError = 'big';
                return Promise.resolve();
            }
        } else if (file.size > (subtype === 'image_preview' ? previewErrorFileLimit : errorFileLimit)) {
            showError = 'big';
            return Promise.resolve();
        }

        ++sizeRequest;
        loading = true;
        showError = false;
        convertedFile = undefined;
        convertTo = '';
        originalSize = 0;

        const func = subtype === 'image_preview' ? loadFileAsBase64 : uploadFile;
        const request = ++uploadRequest;

        return func(file).then(url => {
            if (request !== uploadRequest) {
                return;
            }
            value.url = url;
            loading = false;

            loadFileSize();
        }).catch(_err => {
            if (request !== uploadRequest) {
                return;
            }
            loading = false;
            showError = 'load';
        });
    }

    function getFile(list: FileList): File | undefined {
        return Array.from(list).find(it => {
            return it.type && FILE_FILTER_SETS[commonSubtype] && FILE_FILTER_SETS[commonSubtype].has(it.type);
        });
    }

    function onFilesChange(event: Event): void {
        const input = event.target as HTMLInputElement;
        const file = input.files && input.files.length > 0 && getFile(input.files);

        if (file) {
            upload(file);
        } else {
            showError = 'load';
        }

        input.value = '';
        input.type = '';
        input.type = 'file';
    }

    function onWindowDragEnter(event: DragEvent): void {
        if (!(event.target instanceof HTMLElement)) {
            return;
        }

        event.preventDefault();
        globalDragOverSet.add(event.target);
        globalDragOver = true;
    }

    function onWindowDragLeave(event: DragEvent): void {
        if (!(event.target instanceof HTMLElement)) {
            return;
        }

        event.preventDefault();
        globalDragOverSet.delete(event.target);
        globalDragOver = globalDragOverSet.size > 0;
    }

    function onWindowDrop(): void {
        globalDragOverSet = new Set();
        globalDragOver = false;
    }

    function onDragOver(event: DragEvent): void {
        event.preventDefault();
        if (event.dataTransfer) {
            event.dataTransfer.dropEffect = 'copy';
        }
    }

    function onDragEnter(event: DragEvent): void {
        event.preventDefault();
        dragOver = true;
    }

    function onDragLeave(event: DragEvent): void {
        event.preventDefault();
        dragOver = false;
    }

    function onDrop(event: DragEvent): void {
        event.preventDefault();
        dragOver = false;
        globalDragOver = false;
        globalDragOverSet = new Set();
        const file = event.dataTransfer?.files && getFile(event.dataTransfer.files);
        if (file) {
            upload(file);
        } else {
            showError = 'load';
        }
    }

    function onInputChange(): void {
        loadFileSize();
    }

    function onImageError(): void {
        imagePreviewError = true;
    }

    function onCleanup(): void {
        value.url = '';
        dialog?.hide();
    }

    function loadFileSize(): void {
        const request = ++sizeRequest;
        const url = value.url;
        showError = false;
        originalSize = 0;

        getFileSize(String(url), subtype).then(size => {
            if (request !== sizeRequest || url !== value.url) {
                return;
            }
            originalSize = size;
            if (showError === 'big' || showError === 'load') {
                return;
            }

            if (fileLimits) {
                const sizeMod = calcFileSizeMod(size, SUBTYPE_TO_LIMIT[subtype], Infinity, Infinity, fileLimits);

                if (sizeMod === 'error') {
                    showError = 'big';
                } else if (sizeMod === 'warn') {
                    showError = 'big-warn';
                }
            } else if (size > (subtype === 'image_preview' ? previewErrorFileLimit : errorFileLimit)) {
                showError = 'big';
            } else if (size > (subtype === 'image_preview' ? previewWarnFileLimit : warnFileLimit)) {
                showError = 'big-warn';
            }
        });
    }

    function generatePreview(): void {
        if (generateFromLottie) {
            Promise.all([
                import('../../data/lottieApi'),
                fetch(generateFromLottie)
                    .then(res => {
                        if (!res.ok) {
                            throw new Error('Response is not ok');
                        }
                        return res.json();
                    })
            ])
                .then(([{ loadAnimation }, json]) => {
                    if (!json.w || !json.h) {
                        throw new Error('Incorrect json');
                    }

                    const wrapper = document.createElement('div');
                    wrapper.style.width = json.w + 'px';
                    wrapper.style.height = json.h + 'px';

                    return new Promise((resolve, reject) => {
                        const animItem = loadAnimation({
                            container: wrapper,
                            animationData: json,
                            renderer: 'svg',
                            loop: false,
                            autoplay: false
                        });
                        const svg = wrapper.querySelector<SVGImageElement>('svg');
                        if (!svg) {
                            reject(new Error('Missing svg context'));
                            return;
                        }
                        const svgUrl = new XMLSerializer().serializeToString(svg);
                        const canvas = document.createElement('canvas');
                        const ctx = canvas.getContext('2d');
                        if (!ctx) {
                            reject(new Error('Missing canvas context'));
                            return;
                        }
                        canvas.width = json.w;
                        canvas.height = json.h;
                        const img = new Image();
                        img.onload = () => {
                            ctx.drawImage(img, 0, 0);
                            value.url = canvas.toDataURL();
                            loadFileSize();
                            resolve(value.url);
                        };
                        img.onerror = () => {
                            reject(new Error('Failed to load an image'));
                        };
                        img.src = 'data:image/svg+xml; charset=utf8, ' + encodeURIComponent(svgUrl);
                        animItem.addEventListener('error', () => {
                            reject(new Error('Lottie error'));
                        });
                    });
                })
                .catch(() => {
                    // todo
                });
        } else if (generateFromVideo) {
            const canvas = document.createElement('canvas');
            const ctx = canvas.getContext('2d');
            if (!ctx) {
                return;
            }

            const video = document.createElement('video');
            video.setAttribute('crossorigin', 'anonymous');
            for (const item of generateFromVideo) {
                if (
                    item.url && typeof item.url === 'string' &&
                    item.mime_type && typeof item.mime_type === 'string'
                ) {
                    const source = document.createElement('source');
                    source.setAttribute('src', item.url);
                    source.setAttribute('type', item.mime_type);
                    video.appendChild(source);
                }
            }
            video.requestVideoFrameCallback((_now, meta) => {
                canvas.width = meta.width;
                canvas.height = meta.height;
                ctx.drawImage(video, 0, 0);
                value.url = canvas.toDataURL();
                loadFileSize();
            });
            // todo on error
        }
    }

    function onPlaybackInput(): void {
        const value = Number(playbackInput.value);

        playbackInfo.current = value;

        if (lottieItem) {
            lottieItem[playbackToggle && !playbackPointerDown ? 'goToAndPlay' : 'goToAndStop'](value * lottieItem.frameRate, true);
        } else if (videoElem) {
            videoElem.currentTime = value;
        }
    }

    function onPlaybackPointerDown(): void {
        playbackPointerDown = true;

        if (playbackToggle) {
            if (lottieItem) {
                lottieItem.pause();
            } else if (videoElem) {
                videoElem.pause();
            }
        }
    }

    function onPointerUp(): void {
        playbackPointerDown = false;

        if (playbackToggle) {
            if (lottieItem) {
                lottieItem.play();
            } else if (videoElem) {
                videoElem.play();
            }
        }
    }

    function togglePlayback(): void {
        playbackToggle = !playbackToggle;

        if (lottieItem) {
            if (playbackToggle) {
                lottieItem.play();
            } else {
                lottieItem.pause();
            }
        } else if (videoElem) {
            if (playbackToggle) {
                videoElem.play();
            } else {
                videoElem.pause();
            }
        }
    }

    function onVideoMetadata(): void {
        playbackInfo = {
            current: videoElem.currentTime,
            duration: videoElem.duration
        };
    }

    function onVideoUpdate(): void {
        playbackInfo.current = videoElem.currentTime;
    }

    function onConvertChange(): void {
        if (!convertTo) {
            return;
        }

        const origUrl = value.url;
        if (!origUrl) {
            return;
        }

        const canvas = document.createElement('canvas');
        const ctx = canvas.getContext('2d');
        if (!ctx) {
            return;
        }

        const img = new Image();
        img.onload = () => {
            if (!convertTo) {
                return;
            }

            canvas.width = img.width;
            canvas.height = img.height;
            ctx.drawImage(img, 0, 0);

            const mime = {
                png: 'image/png',
                jpg: 'image/jpeg',
                webp: 'image/webp',
                avif: 'image/avif'
            }[convertTo];

            canvas.toBlob(blob => {
                if (blob) {
                    convertedFile = new File([blob], convertedFileName(origUrl, convertTo), {
                        type: mime
                    });
                }
            }, mime, imageConversion?.quality);
        };
        img.onerror = () => {
            // todo
        };
        img.crossOrigin = 'anonymous';
        img.src = origUrl;
    }

    function onConvertSave(): void {
        if (convertedFile) {
            upload(convertedFile);
        }
    }

    onDestroy(() => {
        resetFileRequests();
        if (lottieItem) {
            lottieItem.destroy();
            lottieItem = null;
        }
    });
</script>

<svelte:window
    on:dragenter={onWindowDragEnter}
    on:dragleave={onWindowDragLeave}
    on:drop={onWindowDrop}
    on:pointerup={onPointerUp}
    on:pointercancel={onPointerUp}
/>

{#if isShown && target && subtype}
    <ContextDialog
        bind:this={dialog}
        {target}
        hasClose={true}
        {direction}
        canMove={true}
        overflow="visible"
        on:close={onClose}
    >
        <div class="file2-dialog__title">
            {title}
        </div>
        <div
            class="file2-dialog__drop-area"
            class:file2-dialog__drop-area_global-drag={globalDragOver || loading}
            class:file2-dialog__drop-area_disabled={disabled}
        >
            <div class="file2-dialog__standard-content">
                <div
                    class="file2-dialog__file-preview"
                    class:file2-dialog__file-preview_error={showError}
                >
                    <div class="file2-dialog__file-preview-container" bind:this={previewNode}>
                        {#if value.url}
                            {#if value.url && !imagePreviewError && (commonSubtype === 'image' || commonSubtype === 'gif')}
                                <img
                                    class="file2-dialog__image-preview"
                                    src={value.url}
                                    alt=""
                                    on:error={onImageError}
                                />
                            {:else if commonSubtype === 'video'}
                                <video
                                    bind:this={videoElem}
                                    class="file2-dialog__video-preview"
                                    src={value.url}
                                    loop
                                    muted
                                    playsinline
                                    autoplay
                                    on:loadedmetadata={onVideoMetadata}
                                    on:timeupdate={onVideoUpdate}
                                ></video>
                            {/if}
                        {/if}
                    </div>

                    <div
                        class="file2-dialog__file-select"
                        class:file2-dialog__file-select_always-shown={showFileSelect}
                    >
                        <div class="file2-dialog__file-label">
                            {$l10nString(`file.${commonSubtype}_label`)}
                        </div>

                        <Button2 tag="div" theme="normal">
                            {$l10nString('file.select')}
                            <input type="file" class="file2-dialog__file" accept={fileFilter} on:change={onFilesChange}>
                        </Button2>
                    </div>
                </div>

                {#if showError}
                    <div
                        class="file2-dialog__error"
                        class:file2-dialog__error_warn={showError === 'big-warn'}
                    >
                        {$l10nString((showError === 'big' || showError === 'big-warn') ? 'file.too_big' : `file.${commonSubtype}_error`)}
                    </div>
                {/if}

                {#if playbackInfo.duration}
                    <div class="file2-dialog__playback">
                        <input
                            bind:this={playbackInput}
                            type="range"
                            class="file2-dialog__progress"
                            value={playbackInfo.current}
                            max={playbackInfo.duration}
                            step="0.01"
                            on:input={onPlaybackInput}
                            on:pointerdown={onPlaybackPointerDown}
                        />

                        <Button2
                            cls="file2-dialog__playback-toggle"
                            slim
                            title={$l10nString('file.toggle_playback')}
                            on:click={togglePlayback}
                        >
                            <div
                                class="file2-dialog__playback-toggle-icon"
                                class:file2-dialog__playback-toggle-icon_toggle={playbackToggle}
                            ></div>
                        </Button2>
                    </div>
                {/if}

                <Text
                    bind:value={value.url}
                    {placeholder}
                    hasButton={Boolean(value.url && hasDelete && !disabled)}
                    on:change={onInputChange}
                    {disabled}
                >
                    <div slot="button" class="file2-dialog__text-inline-buttons">
                        {#if value.url && hasDelete && !disabled}
                            <button
                                class="file2-dialog__text-inline-button file2-dialog__cleanup"
                                aria-label={$l10nString('delete')}
                                data-custom-tooltip={$l10nString('delete')}
                                on:click={onCleanup}
                            >
                                <!-- eslint-disable-next-line svelte/no-at-html-tags -->
                                {@html trashIcon}
                            </button>
                        {/if}

                        {#if generateFromVideo && hasRequestVideoFrame || generateFromLottie}
                            <button
                                class="file2-dialog__text-inline-button file2-dialog__generate"
                                aria-label={generateFromVideo ? $l10nString('file.generate_from_video') : $l10nString('file.generate_from_lottie')}
                                data-custom-tooltip={generateFromVideo ? $l10nString('file.generate_from_video') : $l10nString('file.generate_from_lottie')}
                                on:click={generatePreview}
                            >
                                <!-- eslint-disable-next-line svelte/no-at-html-tags -->
                                {@html generateIcon}
                            </button>
                        {/if}
                    </div>
                </Text>

                {#if subtype === 'image' && imageConversion}
                    <div class="file2-dialog__conversion">
                        <div class="file2-dialog__label">
                            {$l10nString('file.convert')}
                        </div>
                        <Select
                            theme="normal"
                            size="medium"
                            bind:value={convertTo}
                            items={[{
                                text: $l10nString('file.convert_orig'),
                                value: '',
                                isEmpty: true
                            }, imageConversion.formats.png && {
                                text: 'png',
                                value: 'png'
                            }, imageConversion.formats.jpg && {
                                text: 'jpg',
                                value: 'jpg'
                            }, imageConversion.formats.webp && {
                                text: 'webp',
                                value: 'webp'
                            }, imageConversion.formats.avif && {
                                text: 'avif',
                                value: 'avif'
                            }].filter(Truthy)}
                            on:change={onConvertChange}
                        />

                        {#if convertTo && originalSize && convertedFile}
                            <div transition:slide>
                                <div class="file2-dialog__size-label">
                                    {$l10nString('file.convert_orig_size')}: {formatFileSize(originalSize)}
                                    <br>
                                    {$l10nString('file.convert_converted_size')}: {formatFileSize(convertedFile.size)}
                                </div>

                                <Button2
                                    theme="normal"
                                    size="medium"
                                    on:click={onConvertSave}
                                >
                                    {$l10nString('file.convert_save')}
                                </Button2>
                            </div>
                        {/if}
                    </div>
                {/if}
            </div>

            <!-- svelte-ignore a11y_no_static_element_interactions -->
            <div
                class="file2-dialog__drop-target"
                class:file2-dialog__drop-target_over={dragOver}
                on:dragover={onDragOver}
                on:dragenter={onDragEnter}
                on:dragleave={onDragLeave}
                on:drop={onDrop}
            >
                {#if loading}
                    <!-- eslint-disable-next-line svelte/no-at-html-tags -->
                    {@html loaderImage}
                {:else}
                    {$l10nString(`file.${commonSubtype}_label`)}
                {/if}
            </div>
        </div>

        {#if hasSize}
            <div class="file2-dialog__size">
                <label class="file2-dialog__size-part">
                    <div class="file2-dialog__label">{$l10nString('props.width')}</div>
                    <Text
                        bind:value={value.width}
                        min={1}
                        max={1024}
                        subtype="integer"
                        inlineLabel="W"
                        {disabled}
                    />
                </label>
                <label class="file2-dialog__size-part">
                    <div class="file2-dialog__label">{$l10nString('props.height')}</div>
                    <Text
                        bind:value={value.height}
                        min={1}
                        max={1024}
                        subtype="integer"
                        inlineLabel="H"
                        {disabled}
                    />
                </label>
            </div>
        {/if}
        {#if hasAlign}
            <label class="file2-dialog__align">
                <div class="file2-dialog__label">{$l10nString('props.alignment')}</div>
                <Select
                    theme="normal"
                    size="medium"
                    {disabled}
                    bind:value={value.align}
                    items={[
                        { value: 'top', text: $l10nString('props.align_top') },
                        { value: 'center', text: $l10nString('props.align_center') },
                        { value: 'bottom', text: $l10nString('props.align_bottom') },
                        { value: 'baseline', text: $l10nString('props.align_baseline') },
                    ]}
                />
            </label>
        {/if}
    </ContextDialog>
{/if}

<style>
    .file2-dialog__title {
        margin: 16px 64px 12px 20px;
        font-size: 14px;
        font-weight: 500;
    }

    .file2-dialog__drop-area {
        position: relative;
        margin: 0 20px 20px;
    }

    .file2-dialog__standard-content {
        transition: opacity .15s ease-in-out;
    }

    .file2-dialog__drop-area_global-drag .file2-dialog__standard-content {
        opacity: 0;
    }

    .file2-dialog__drop-target {
        position: absolute;
        top: 0;
        left: 0;
        box-sizing: border-box;
        display: flex;
        align-items: center;
        justify-content: center;
        width: 100%;
        height: 100%;
        padding: 32px;
        font-size: 14px;
        line-height: 20px;
        color: var(--text-secondary);
        border-radius: 8px;
        border: 1px dashed var(--fill-accent-3);
        background: var(--fill-accent-1);
        opacity: 0;
        text-align: center;
        transition: .15s ease-in-out;
        transition-property: border, opacity;
        visibility: hidden;
    }

    .file2-dialog__drop-area_global-drag .file2-dialog__drop-target {
        opacity: 1;
        visibility: visible;
    }

    .file2-dialog__drop-target_over {
        border: 1px solid var(--accent-purple);
    }

    .file2-dialog__file-preview {
        position: relative;
        box-sizing: border-box;
        height: 138px;
        margin-bottom: 16px;
        border: 1px dashed var(--fill-accent-3);
        border-radius: 8px;
        overflow: hidden;
    }

    .file2-dialog__file-preview_error {
        margin-bottom: 8px;
    }

    .file2-dialog__file-preview-container,
    :global(.file2-dialog__lottie-wrapper) {
        position: absolute;
        top: 0;
        left: 0;
        width: 100%;
        height: 100%;
    }

    .file2-dialog__file-preview-container {
        transition: opacity .15s ease-in-out;
    }

    .file2-dialog__image-preview {
        width: 100%;
        height: 100%;
        object-fit: contain;
    }

    .file2-dialog__video-preview {
        width: 100%;
        height: 100%;
    }

    .file2-dialog__file-select {
        position: absolute;
        top: 0;
        left: 0;
        box-sizing: border-box;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 18px;
        width: 100%;
        height: 100%;
        padding: 24px;
        background-color: var(--fill-accent-1);
        opacity: 0;
        transition: opacity .15s ease-in-out;
        will-change: opacity;
    }

    .file2-dialog__drop-area_disabled .file2-dialog__file-select {
        visibility: hidden;
    }

    .file2-dialog__drop-area:not(.file2-dialog__drop-area_disabled)
    .file2-dialog__file-preview:hover
    .file2-dialog__file-preview-container {
        opacity: .2;
    }

    .file2-dialog__drop-area:not(.file2-dialog__drop-area_disabled)
    .file2-dialog__file-preview:hover
    .file2-dialog__file-select {
        opacity: 1;
    }

    .file2-dialog__drop-area:not(.file2-dialog__drop-area_disabled) .file2-dialog__file-select_always-shown {
        opacity: 1;
    }

    .file2-dialog__file-label {
        font-size: 14px;
        line-height: 20px;
        color: var(--text-secondary);
        user-select: none;
        text-align: center;
        cursor: default;
    }

    .file2-dialog__file {
        position: absolute;
        top: 0;
        left: 0;
        width: 100%;
        height: 100%;
        opacity: 0;
        font-size: 1024px;
    }

    :global(.file2-dialog__loader) {
        width: 28px;
        height: 28px;
        color: var(--fill-accent-3);
        animation: file2-dialog__rotate 1s infinite linear;
    }

    .file2-dialog__error {
        margin-bottom: 12px;
        font-size: 12px;
        line-height: 18px;
        color: var(--accent-red);
    }

    .file2-dialog__error_warn {
        color: var(--accent-orange);
    }

    .file2-dialog__size {
        display: flex;
        gap: 16px;
        margin: 0 20px 20px;
    }

    .file2-dialog__size-part {
        flex: 1 0 0;
        min-width: 0;
    }

    .file2-dialog__label {
        margin-bottom: 6px;
        font-size: 14px;
        line-height: 20px;
        color: var(--text-secondary);
    }

    .file2-dialog__text-inline-buttons {
        display: flex;
        gap: 8px;
        align-items: center;
        justify-content: center;
        height: 32px;
        margin: auto 4px;
    }

    .file2-dialog__text-inline-button {
        box-sizing: border-box;
        display: flex;
        flex: 0 0 auto;
        align-items: center;
        justify-content: center;
        width: 32px;
        height: 32px;
        margin: 0;
        border: none;
        border-radius: 4px;
        background: none;
        color: var(--icons-gray);
        transition: .15s ease-in-out;
        transition-property: color;
        cursor: pointer;
    }

    .file2-dialog__text-inline-button:hover {
        color: var(--accent-red);
    }

    .file2-dialog__playback {
        display: flex;
        gap: 12px;
        margin-bottom: 12px;
    }

    .file2-dialog__progress {
        flex: 1 0 0;
        margin: 0;
        accent-color: var(--accent-purple);
        border-radius: 4px;
        background: none;
    }

    .file2-dialog__progress::-moz-range-track {
        width: 100%;
        height: 8px;
        background: var(--background-primary);
        border-radius: 4px;
    }

    .file2-dialog__progress::-moz-range-progress {
        width: 100%;
        height: 8px;
        background: var(--accent-purple);
        border-radius: 4px;
        transition: background-color .15s ease-in-out;
    }

    .file2-dialog__progress::-moz-range-thumb {
        height: 16px;
        width: 16px;
        background: var(--accent-purple);
        border: none;
        border-radius: 50%;
        transition: background-color .15s ease-in-out;
    }

    .file2-dialog__progress:hover::-moz-range-progress,
    .file2-dialog__progress:hover::-moz-range-thumb {
        background: var(--accent-purple-hover);
    }

    .file2-dialog__progress:focus-visible {
        outline: 2px solid var(--accent-purple);
    }

    .file2-dialog__playback-toggle-icon {
        display: block;
        flex: 0 0 auto;
        width: 20px;
        height: 20px;
        background: no-repeat 50% 50% url(../../../assets/play.svg);
        background-size: 20px;
        filter: var(--icon-filter);
    }

    .file2-dialog__playback-toggle-icon_toggle {
        background-image: url(../../../assets/pause.svg);
    }

    .file2-dialog__conversion {
        margin-top: 12px;
    }

    .file2-dialog__size-label {
        padding: 6px 0;
        font-size: 14px;
        line-height: 20px;
    }

    .file2-dialog__align {
        margin: 0 20px 20px;
    }

    @keyframes file2-dialog__rotate {
        from {
            transform: rotate(0deg);
        }
        to {
            transform: rotate(360deg);
        }
    }
</style>
