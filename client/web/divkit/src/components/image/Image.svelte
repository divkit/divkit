<script lang="ts" context="module">
    const FALLBACK_IMAGE = 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';
    const EMPTY_IMAGE = 'empty://';
    // const DEFAULT_PLACEHOLDER_COLOR = correctColor('#14000000');
    const DEFAULT_PLACEHOLDER_COLOR = 'rgba(0,0,0,0.08)';

    const STATE_LOADING = 0;
    const STATE_LOADED = 1;
    const STATE_ERROR = 2;

    const GIF_RE = /\.gif($|\?)/i;
    const GIF_BASE64 = 'data:image/gif';
    const GIF_URL_ERROR = 'A Gif image was used for the "Image" component. The animation will be played on the web platform, but it does not match the behavior of other platforms.';
</script>

<script lang="ts">
    import { getContext, onDestroy } from 'svelte';

    import css from './Image.module.css';

    import type { LayoutParams } from '../../types/layoutParams';
    import type { DivImageData, TintMode } from '../../types/image';
    import type { AlignmentHorizontal, AlignmentVertical } from '../../types/alignment';
    import type { ComponentContext } from '../../types/componentContext';
    import { makeStyle } from '../../utils/makeStyle';
    import { genClassName } from '../../utils/genClassName';
    import { ROOT_CTX, type RootCtxValue } from '../../context/root';
    import { wrapError } from '../../utils/wrapError';
    import { imageSize, objectFitToBackgroundSize } from '../../utils/background';
    import { correctImagePosition } from '../../utils/correctImagePosition';
    import { isPositiveNumber } from '../../utils/isPositiveNumber';
    import { correctColor } from '../../utils/correctColor';
    import { correctCSSInterpolator } from '../../utils/correctCSSInterpolator';
    import { correctNonNegativeNumber } from '../../utils/correctNonNegativeNumber';
    import { correctTintMode } from '../../utils/correctTintMode';
    import { getCssFilter } from '../../utils/filters';
    import { preparePreview } from '../../utils/preparePreview';
    import { correctBooleanInt } from '../../utils/correctBooleanInt';
    import Outer from '../utilities/Outer.svelte';

    export let componentContext: ComponentContext<DivImageData>;
    export let layoutParams: LayoutParams | undefined = undefined;

    const rootCtx = getContext<RootCtxValue>(ROOT_CTX);

    const direction = rootCtx.direction;

    let img: HTMLImageElement;
    let state = STATE_LOADING;
    let isEmpty = false;
    let placeholderColor = DEFAULT_PLACEHOLDER_COLOR;

    let imageUrl: string | undefined;
    let backgroundImage = '';
    let previewLoader: HTMLImageElement | undefined;
    let loadedPreview: string | undefined;
    // Exactly "none", "scale-down" would not match android
    let scale = 'none';
    let position = '50% 50%';
    let aspectContent = false;
    let aspectContentVAlign = 'center';
    let aspectRatio: number | undefined = undefined;
    let tintColor: string | undefined = undefined;
    let tintMode: TintMode = 'source_in';
    let svgFilterId = '';
    let animationInterpolator = '';
    let animationFadeStart = 0;
    let animationDelay = 0;
    let animationDuration = 0;
    let filter = '';
    let filterClipPath = '';
    let isRTLMirror = false;
    let highPriorityPreview = false;
    let highPrority = false;

    $: origJson = componentContext.origJson;

    function rebind(): void {
        aspectRatio = undefined;
        aspectContent = false;
        scale = 'none';
        position = '50% 50%';
        tintMode = 'source_in';
        highPriorityPreview = false;
        highPrority = false;
    }

    $: if (origJson) {
        rebind();
    }

    $: jsonImageUrl = componentContext.getDerivedFromVars(componentContext.json.image_url);
    $: jsonGifUrl = componentContext.getDerivedFromVars(componentContext.json.gif_url);
    $: jsonWidth = componentContext.getDerivedFromVars(componentContext.json.width);
    $: jsonHeight = componentContext.getDerivedFromVars(componentContext.json.height);
    $: jsonPreview = componentContext.getDerivedFromVars(componentContext.json.preview);
    $: jsonPreviewUrl = componentContext.getDerivedFromVars(componentContext.json.preview_url);
    $: jsonPlaceholderColor = componentContext.getDerivedFromVars(componentContext.json.placeholder_color);
    $: jsonScale = componentContext.getDerivedFromVars(componentContext.json.scale);
    $: jsonPosition = componentContext.getDerivedFromVars({
        content_alignment_horizontal: componentContext.json.content_alignment_horizontal,
        content_alignment_vertical: componentContext.json.content_alignment_vertical
    });
    $: jsonA11y = componentContext.getDerivedFromVars(componentContext.json.accessibility);
    $: jsonAspect = componentContext.getDerivedFromVars(componentContext.json.aspect);
    $: jsonTintColor = componentContext.getDerivedFromVars(componentContext.json.tint_color);
    $: jsonTintMode = componentContext.getDerivedFromVars(componentContext.json.tint_mode);
    $: jsonAppearanceAnimation = componentContext.getDerivedFromVars(componentContext.json.appearance_animation);
    $: jsonFilters = componentContext.getDerivedFromVars(componentContext.json.filters);
    $: jsonPreloadRequired = componentContext.getDerivedFromVars(componentContext.json.preload_required);
    $: jsonHighPriorityPreviewShow =
        componentContext.getDerivedFromVars(componentContext.json.high_priority_preview_show);

    $: {
        const isGif = componentContext.json.type === 'gif';
        let img = isGif ? $jsonGifUrl : $jsonImageUrl;
        isEmpty = img === EMPTY_IMAGE || !img;
        if (isEmpty) {
            img = FALLBACK_IMAGE;
        }
        imageUrl = img;
        if (!isGif && imageUrl && GIF_RE.test(imageUrl)) {
            componentContext.logError(wrapError(new Error(GIF_URL_ERROR), {
                level: 'warn',
            }));
        }
    }

    function updateImageUrl(_url: string | undefined): void {
        state = STATE_LOADING;
    }
    $: updateImageUrl(imageUrl);

    $: {
        highPriorityPreview = correctBooleanInt($jsonHighPriorityPreviewShow, highPriorityPreview);
    }

    $: isWidthContent = $jsonWidth?.type === 'wrap_content';

    $: isHeightContent = $jsonHeight?.type === 'wrap_content';

    $: preview = preparePreview($jsonPreview);
    $: previewUrl = typeof $jsonPreviewUrl === 'string' ? $jsonPreviewUrl : undefined;
    $: previewSource = preview || previewUrl;

    function loadPreview(url: string | undefined): void {
        if (previewLoader) {
            previewLoader.onload = null;
            previewLoader = undefined;
        }
        if (!url || url.startsWith('data:')) {
            loadedPreview = url;
            return;
        }

        loadedPreview = undefined;
        if (typeof Image !== 'undefined') {
            previewLoader = new Image();
            previewLoader.onload = () => {
                loadedPreview = url;
            };
            previewLoader.src = url;
        }
    }
    $: loadPreview(previewSource);

    $: showPlaceholder = state === STATE_LOADING || state === STATE_ERROR || isEmpty;

    $: {
        if (showPlaceholder && loadedPreview) {
            const escapedUrl = loadedPreview.replace(/["\\\n\r\f]/g, char => `\\${char.charCodeAt(0).toString(16)} `);
            backgroundImage = `url("${escapedUrl}")`;
        } else {
            backgroundImage = '';
        }
        highPrority = Boolean(previewSource && showPlaceholder && highPriorityPreview);
    }

    $: {
        const isGif = componentContext.json.type === 'gif';
        if (!isGif && (
            previewUrl && GIF_RE.test(previewUrl) ||
            preview && (GIF_RE.test(preview) || preview.startsWith(GIF_BASE64))
        )) {
            componentContext.logError(wrapError(new Error(GIF_URL_ERROR), {
                level: 'warn',
            }));
        }
    }

    $: placeholderColor = correctColor($jsonPlaceholderColor, 1, placeholderColor);

    $: {
        scale = imageSize($jsonScale) || scale;
    }

    function updatePosition(pos: {
        content_alignment_horizontal?: AlignmentHorizontal;
        content_alignment_vertical?: AlignmentVertical;
    }): void {
        position = correctImagePosition(pos, $direction, position);
    }
    $: updatePosition($jsonPosition);

    $: alt = $jsonA11y?.description || '';

    $: {
        aspectContentVAlign = 'center';

        const newRatio = $jsonAspect?.ratio;
        if (newRatio && isPositiveNumber(newRatio)) {
            aspectRatio = newRatio;
            aspectContent = componentContext.json.width?.type === 'wrap_content';

            if (aspectContent) {
                if ($jsonPosition.content_alignment_vertical === 'top') {
                    aspectContentVAlign = 'top';
                } else if ($jsonPosition.content_alignment_vertical === 'bottom') {
                    aspectContentVAlign = 'bottom';
                }
            }
        } else {
            aspectRatio = undefined;
        }
    }

    $: {
        const val = $jsonTintColor;
        const newTintColor = val ? correctColor(val) : undefined;
        const newTintMode = correctTintMode($jsonTintMode, tintMode);
        if (newTintColor !== tintColor || newTintMode !== tintMode) {
            rootCtx.removeSvgFilter(tintColor, tintMode);
            svgFilterId = newTintColor ? rootCtx.addSvgFilter(newTintColor, newTintMode) : '';
            tintColor = newTintColor;
            tintMode = newTintMode;
        }
    }

    $: if ($jsonAppearanceAnimation && $jsonAppearanceAnimation.type === 'fade') {
        const animation = $jsonAppearanceAnimation;

        animationInterpolator = correctCSSInterpolator(animation.interpolator, 'ease_in_out').replace(/_/g, '-');
        animationDuration = correctNonNegativeNumber(animation.duration, 300);
        animationDelay = correctNonNegativeNumber(animation.start_delay, 0);
        animationFadeStart = correctNonNegativeNumber(animation.alpha, 0);
    }

    $: {
        let newFilter = '';
        let newClipPath = '';
        if (Array.isArray($jsonFilters) && $jsonFilters.length) {
            newFilter = getCssFilter($jsonFilters, componentContext.logError);
        }
        if (newFilter) {
            newClipPath = 'polygon(0% 0%, 0% 100%, 100% 100%, 100% 0%)';
        }
        filter = newFilter;
        filterClipPath = newClipPath;
        isRTLMirror = $direction === 'rtl' && Array.isArray($jsonFilters) && $jsonFilters.some(it => it.type === 'rtl_mirror');
    }

    $: mods = {
        aspect: aspectRatio !== undefined,
        'aspect-content': aspectContent,
        'aspect-valign': aspectContentVAlign !== 'center' ? aspectContentVAlign : undefined,
        'is-width-content': isWidthContent,
        'is-height-content': isHeightContent,
        loaded: state === STATE_LOADED,
        'before-appearance': Boolean(animationInterpolator) && state === STATE_LOADING,
        'is-rtl-mirror': isRTLMirror
    };

    $: style = {
        // Image preview shows, if loading of original image is failed
        'background-image': backgroundImage,
        'background-color': showPlaceholder && !backgroundImage ? placeholderColor : undefined,
        'background-size': objectFitToBackgroundSize(scale),
        'clip-path': filterClipPath || undefined,
        'object-fit': scale,
        'object-position': position,
        'aspect-ratio': aspectRatio,
        filter: [
            state === STATE_LOADED && svgFilterId ? `url(#${svgFilterId})` : '',
            filter
        ].filter(Boolean).join(' '),
        '--divkit-appearance-interpolator': animationInterpolator || undefined,
        '--divkit-appearance-fade-start': animationInterpolator ? animationFadeStart : undefined,
        '--divkit-appearance-delay': animationInterpolator ? `${animationDelay}ms` : undefined,
        '--divkit-appearance-duration': animationInterpolator ? `${animationDuration}ms` : undefined
    };

    function onLoad(): void {
        if (state === STATE_LOADING) {
            state = STATE_LOADED;
        }
    }

    function onError(): void {
        if (state === STATE_LOADING) {
            state = STATE_ERROR;
        }
    }

    onDestroy(() => {
        if (previewLoader) {
            previewLoader.onload = null;
        }
        rootCtx.removeSvgFilter(tintColor, tintMode);
    });
</script>

<Outer
    cls={genClassName('image', css, mods)}
    {componentContext}
    {layoutParams}
    customDescription={true}
    style={{
        'aspect-ratio': aspectRatio
    }}
    let:widthMin
    let:widthMax
    let:heightMin
    let:heightMax
    heightByAspect={aspectRatio !== undefined}
>
    <!-- Safari does not redraw images when changing the svg filter, a complete reconstruction of the DOM is required -->
    {#key svgFilterId}
        <img
            bind:this={img}
            class={css.image__image}
            src={state === STATE_ERROR ? FALLBACK_IMAGE : imageUrl}
            loading={($jsonPreloadRequired || highPrority) ? 'eager' : 'lazy'}
            decoding={highPrority ? 'sync' : 'async'}
            style={makeStyle({
                ...style,
                'min-width': isWidthContent ? widthMin : undefined,
                'max-width': isWidthContent ? widthMax : undefined,
                'min-height': isHeightContent ? heightMin : undefined,
                'max-height': isHeightContent ? heightMax : undefined
            })}
            {alt}
            aria-hidden={alt ? null : 'true'}
            on:load={onLoad}
            on:error={onError}
        >
    {/key}
</Outer>
