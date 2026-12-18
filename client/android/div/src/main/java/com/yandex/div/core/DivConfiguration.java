package com.yandex.div.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.yandex.div.core.annotations.InternalApi;
import com.yandex.div.core.dagger.ExperimentFlag;
import com.yandex.div.core.dagger.Names;
import com.yandex.div.core.downloader.DivDownloader;
import com.yandex.div.core.network.DivNetworkClient;
import com.yandex.div.core.network.DivNetworkClientHolder;
import com.yandex.div.core.network.DivNetworkDivDownloader;
import com.yandex.div.core.experiments.Experiment;
import com.yandex.div.core.expression.variables.DivVariableController;
import com.yandex.div.core.expression.variables.GlobalVariableController;
import com.yandex.div.core.extension.DivExtensionHandler;
import com.yandex.div.core.font.DivTypefaceProvider;
import com.yandex.div.core.images.DivImageLoader;
import com.yandex.div.core.player.DivPlayerFactory;
import com.yandex.div.core.player.DivPlayerPreloader;
import com.yandex.div.core.state.DivStateChangeListener;
import com.yandex.div.core.view2.divs.widgets.DivRecyclerView;
import com.yandex.div.internal.viewpool.ViewPoolProfiler;
import com.yandex.div.internal.viewpool.ViewPreCreationProfile;
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider;
import com.yandex.div.state.DivStateCache;
import com.yandex.div.state.InMemoryDivStateCache;
import com.yandex.yatagan.Module;
import com.yandex.yatagan.Provides;

import javax.inject.Named;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import kotlin.OptIn;

/**
 * Holds {@link com.yandex.div.core.view2.Div2View} configuration.
 * Create instance using {@link Builder} class.
 */
@Module
public class DivConfiguration {

    @NonNull
    private final DivImageLoader mImageLoader;
    @NonNull
    private final DivActionHandler mActionHandler;
    @NonNull
    private final Div2Logger mDiv2Logger;
    @NonNull
    private final DivErrorsReporter mDivErrorsReporter;
    @NonNull
    private final DivDataChangeListener mDivDataChangeListener;
    @NonNull
    private final DivStateChangeListener mDivStateChangeListener;
    @NonNull
    private final DivStateCache mDivStateCache;
    @NonNull
    private final Div2ImageStubProvider mDiv2ImageStubProvider;
    @NonNull
    private final List<DivVisibilityChangeListener> mDivVisibilityChangeListeners;
    @NonNull
    private final DivCustomContainerViewAdapter mDivCustomContainerViewAdapter;
    @NonNull
    private final DivPlayerFactory mDivPlayerFactory;
    @NonNull
    private final DivPlayerPreloader mDivPlayerPreloader;
    @NonNull
    private final DivTooltipRestrictor mTooltipRestrictor;
    @NonNull
    private final List<DivExtensionHandler> mExtensionHandlers;
    @NonNull
    private final List<DivExtensionHandler> mWildcardExtensionHandlers;
    @Nullable
    private final DivDownloader mDivDownloader;
    @NonNull
    private final DivTypefaceProvider mTypefaceProvider;
    @NonNull
    private final Map<String, DivTypefaceProvider> mTypefaceProviders;
    @NonNull
    private final ViewPreCreationProfile mViewPreCreationProfile;
    @NonNull
    private final ViewPoolProfiler.Reporter mViewPoolReporter;
    @NonNull
    private final DivVariableController mDivVariableController;
    @NonNull
    private final DivAnimationsEnabledProvider mAnimationsEnabledProvider;
    @NonNull
    private final DivCompatibilityFeatures mCompatibilityFeatures;

    private final boolean mTapBeaconsEnabled;
    private final boolean mVisibilityBeaconsEnabled;
    private final boolean mVisibilityTokenIndexEnabled;
    private final boolean mSwipeOutBeaconsEnabled;
    private final boolean mLongtapActionsPassToChild;
    private final boolean mShouldIgnoreMenuItemsInActions;
    private final boolean mVisualErrors;
    private final boolean mSupportHyphenation;
    private final boolean mAccessibilityEnabled;
    private final boolean mForceAccessibilityEnable;
    private final boolean mConsumeTouchesToClearInputFocus;
    private boolean mViewPoolEnabled;
    private boolean mViewPoolProfilingEnabled;
    private boolean mViewPoolOptimizationDebug;
    private boolean mResourceCacheEnabled;
    private boolean mMultipleStateChangeEnabled;
    private boolean mBindOnAttachEnabled;
    private boolean mComplexRebindEnabled;
    private boolean mStrictItemBuilderViewReuseEnabled;
    private boolean mPagerPageClipEnabled;
    private boolean mPermanentDebugPanelEnabled;
    private boolean mRenderEffectEnabled;
    private boolean mDeferredVideoPlayerCreationEnabled;
    private final boolean mImageLayoutOptimizationEnabled;

    private float mRecyclerScrollInterceptionAngle;

    private DivConfiguration(
            @NonNull DivImageLoader imageLoader,
            @NonNull DivActionHandler actionHandler,
            @NonNull Div2Logger div2Logger,
            @NonNull DivErrorsReporter divErrorsReporter,
            @NonNull DivDataChangeListener divDataChangeListener,
            @NonNull DivStateChangeListener divStateChangeListener,
            @NonNull DivStateCache divStateCache,
            @NonNull Div2ImageStubProvider div2ImageStubProvider,
            @NonNull List<DivVisibilityChangeListener> divVisibilityChangeListeners,
            @NonNull DivCustomContainerViewAdapter divCustomContainerViewAdapter,
            @NonNull DivPlayerFactory divPlayerFactory,
            @NonNull DivPlayerPreloader divPlayerPreloader,
            @NonNull DivTooltipRestrictor tooltipRestrictor,
            @NonNull List<DivExtensionHandler> extensionHandlers,
            @NonNull List<DivExtensionHandler> wildcardExtensionHandlers,
            @Nullable DivDownloader divDownloader,
            @NonNull DivTypefaceProvider typefaceProvider,
            @NonNull Map<String, DivTypefaceProvider> typefaceProviders,
            @NonNull ViewPreCreationProfile viewPreCreationProfile,
            @NonNull ViewPoolProfiler.Reporter reporter,
            @NonNull DivVariableController divVariableController,
            boolean tapBeaconsEnabled,
            boolean visibilityBeaconsEnabled,
            boolean visibilityTokenIndexEnabled,
            boolean swipeOutBeaconsEnabled,
            boolean longtapActionsPassToChild,
            boolean shouldIgnoreMenuItemsInActions,
            boolean visualErrors,
            boolean supportHyphenation,
            boolean accessibilityEnabled,
            boolean forceAccessibilityEnable,
            boolean consumeTouchesToClearInputFocus,
            boolean viewPoolEnabled,
            boolean viewPoolProfilingEnabled,
            boolean viewPoolOptimizationDebug,
            boolean resourceCacheEnabled,
            boolean multipleStateChangeEnabled,
            boolean bindOnAttachEnabled,
            boolean complexRebindEnabled,
            boolean strictItemBuilderViewReuseEnabled,
            boolean pagerChildrenClipEnabled,
            boolean permanentDebugPanelEnabled,
            float recyclerScrollInterceptionAngle,
            boolean renderEffectEnabled,
            boolean deferredVideoPlayerCreationEnabled,
            boolean imageLayoutOptimizationEnabled,
            @NonNull DivAnimationsEnabledProvider animationsEnabledProvider,
            @NonNull DivCompatibilityFeatures compatibilityFeatures
    ) {
        mImageLoader = imageLoader;
        mActionHandler = actionHandler;
        mDiv2Logger = div2Logger;
        mDivErrorsReporter = divErrorsReporter;
        mDivDataChangeListener = divDataChangeListener;
        mDivStateChangeListener = divStateChangeListener;
        mDivStateCache = divStateCache;
        mDiv2ImageStubProvider = div2ImageStubProvider;
        mDivVisibilityChangeListeners = divVisibilityChangeListeners;
        mDivCustomContainerViewAdapter = divCustomContainerViewAdapter;
        mDivPlayerFactory = divPlayerFactory;
        mDivPlayerPreloader = divPlayerPreloader;
        mTooltipRestrictor = tooltipRestrictor;
        mExtensionHandlers = extensionHandlers;
        mWildcardExtensionHandlers = wildcardExtensionHandlers;
        mDivDownloader = divDownloader;
        mTypefaceProvider = typefaceProvider;
        mTypefaceProviders = typefaceProviders;
        mViewPoolReporter = reporter;
        mTapBeaconsEnabled = tapBeaconsEnabled;
        mVisibilityBeaconsEnabled = visibilityBeaconsEnabled;
        mVisibilityTokenIndexEnabled = visibilityTokenIndexEnabled;
        mSwipeOutBeaconsEnabled = swipeOutBeaconsEnabled;
        mLongtapActionsPassToChild = longtapActionsPassToChild;
        mShouldIgnoreMenuItemsInActions = shouldIgnoreMenuItemsInActions;
        mVisualErrors = visualErrors;
        mSupportHyphenation = supportHyphenation;
        mAccessibilityEnabled = accessibilityEnabled;
        mForceAccessibilityEnable = forceAccessibilityEnable;
        mConsumeTouchesToClearInputFocus = consumeTouchesToClearInputFocus;
        mViewPoolEnabled = viewPoolEnabled;
        mViewPreCreationProfile = viewPreCreationProfile;
        mViewPoolProfilingEnabled = viewPoolProfilingEnabled;
        mViewPoolOptimizationDebug = viewPoolOptimizationDebug;
        mResourceCacheEnabled = resourceCacheEnabled;
        mMultipleStateChangeEnabled = multipleStateChangeEnabled;
        mBindOnAttachEnabled = bindOnAttachEnabled;
        mComplexRebindEnabled = complexRebindEnabled;
        mStrictItemBuilderViewReuseEnabled = strictItemBuilderViewReuseEnabled;
        mPermanentDebugPanelEnabled = permanentDebugPanelEnabled;
        mDivVariableController = divVariableController;
        mRecyclerScrollInterceptionAngle = recyclerScrollInterceptionAngle;
        mPagerPageClipEnabled = pagerChildrenClipEnabled;
        mRenderEffectEnabled = renderEffectEnabled;
        mDeferredVideoPlayerCreationEnabled = deferredVideoPlayerCreationEnabled;
        mImageLayoutOptimizationEnabled = imageLayoutOptimizationEnabled;
        mAnimationsEnabledProvider = animationsEnabledProvider;
        mCompatibilityFeatures = compatibilityFeatures;
    }

    @Provides
    @NonNull
    public DivActionHandler getActionHandler() {
        return mActionHandler;
    }

    @Provides
    @NonNull
    @Named(Names.UNWRAPPED_IMAGE_LOADER)
    public DivImageLoader getImageLoader() {
        return mImageLoader;
    }

    @Provides
    @NonNull
    public Div2Logger getDiv2Logger() {
        return mDiv2Logger;
    }

    @Provides
    @NonNull
    public DivErrorsReporter getDivErrorsReporter() {
        return mDivErrorsReporter;
    }

    @Provides
    @NonNull
    public DivDataChangeListener getDivDataChangeListener() {
        return mDivDataChangeListener;
    }

    @Provides
    @NonNull
    public DivStateChangeListener getDivStateChangeListener() {
        return mDivStateChangeListener;
    }

    @Provides
    @NonNull
    public DivStateCache getDivStateCache() {
        return mDivStateCache;
    }

    @Provides
    @NonNull
    public Div2ImageStubProvider getDiv2ImageStubProvider() {
        return mDiv2ImageStubProvider;
    }

    @Provides
    @NonNull
    public List<? extends DivVisibilityChangeListener> getDivVisibilityChangeListeners() {
        return mDivVisibilityChangeListeners;
    }

    @Provides
    @NonNull
    public DivCustomContainerViewAdapter getDivCustomContainerViewAdapter() {
        return mDivCustomContainerViewAdapter;
    }

    @Provides
    @NonNull
    public DivPlayerFactory getDivPlayerFactory() {
        return mDivPlayerFactory;
    }

    @Provides
    @NonNull
    public DivPlayerPreloader getDivPlayerPreloader() {
        return mDivPlayerPreloader;
    }

    @Provides
    @NonNull
    public DivTooltipRestrictor getTooltipRestrictor() {
        return mTooltipRestrictor;
    }

    @Provides
    @NonNull
    public List<? extends DivExtensionHandler> getExtensionHandlers() {
        return mExtensionHandlers;
    }

    @Provides
    @NonNull
    @Named(Names.WILDCARD_EXTENSION_HANDLERS)
    public List<? extends DivExtensionHandler> getWildcardExtensionHandlers() {
        return mWildcardExtensionHandlers;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.TAP_BEACONS_ENABLED)
    public boolean isTapBeaconsEnabled() {
        return mTapBeaconsEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.VISIBILITY_BEACONS_ENABLED)
    public boolean isVisibilityBeaconsEnabled() {
        return mVisibilityBeaconsEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.VISIBILITY_TOKEN_INDEX_ENABLED)
    public boolean isVisibilityTokenIndexEnabled() {
        return mVisibilityTokenIndexEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.IMAGE_LAYOUT_OPTIMIZATION_ENABLED)
    public boolean isImageLayoutOptimizationEnabled() {
        return mImageLayoutOptimizationEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.SWIPE_OUT_BEACONS_ENABLED)
    public boolean isSwipeOutBeaconsEnabled() {
        return mSwipeOutBeaconsEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.LONGTAP_ACTIONS_PASS_TO_CHILD_ENABLED)
    public boolean isLongtapActionsPassToChild() {
        return mLongtapActionsPassToChild;
    }

    /**
     * {@see DivConfiguration.Builder#isContextMenuHandlerOverridden()}.
     */
    @Provides
    @ExperimentFlag(experiment = Experiment.IGNORE_ACTION_MENU_ITEMS_ENABLED)
    public boolean isContextMenuHandlerOverridden() {
        return mShouldIgnoreMenuItemsInActions;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.HYPHENATION_SUPPORT_ENABLED)
    public boolean isHyphenationSupported() {
        return mSupportHyphenation;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.VIEW_POOL_ENABLED)
    public boolean isViewPoolEnabled() {
        return mViewPoolEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.PAGER_PAGE_CLIP_ENABLED)
    public boolean isPagerPageClipEnabled() {
        return mPagerPageClipEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.VIEW_POOL_PROFILING_ENABLED)
    public boolean isViewPoolProfilingEnabled() {
        return mViewPoolProfilingEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.VIEW_POOL_OPTIMIZATION_DEBUG)
    public boolean isDebuggingViewPoolOptimization() {
        return mViewPoolOptimizationDebug;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.RESOURCE_CACHE_ENABLED)
    public boolean isResourceCacheEnabled() {
        return mResourceCacheEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.MULTIPLE_STATE_CHANGE_ENABLED)
    public boolean isMultipleStateChangeEnabled() {
        return mMultipleStateChangeEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.RENDER_EFFECT_ENABLED)
    public boolean isRenderEffectEnabled() {
        return mRenderEffectEnabled;
    }

    /**
     * Returns whether video player creation is deferred while a parent RecyclerView is scrolling.
     */
    @Provides
    @ExperimentFlag(experiment = Experiment.DEFER_VIDEO_PLAYER_CREATION_ENABLED)
    public boolean isDeferredVideoPlayerCreationEnabled() {
        return mDeferredVideoPlayerCreationEnabled;
    }

    @Provides
    @NonNull
    @OptIn(markerClass = InternalApi.class)
    public DivDownloader getDivDownloader(@NonNull DivNetworkClientHolder networkClientHolder) {
        if (mDivDownloader != null) {
            return mDivDownloader;
        }
        DivNetworkClient networkClient = networkClientHolder.getClient();
        return networkClient == null
                ? DivDownloader.STUB
                : new DivNetworkDivDownloader(networkClient);
    }

    @Provides
    @NonNull
    public DivTypefaceProvider getTypefaceProvider() {
        return mTypefaceProvider;
    }

    @Provides
    @NonNull
    public Map<String, ? extends DivTypefaceProvider> getAdditionalTypefaceProviders() {
        return mTypefaceProviders;
    }

    @Provides
    @NonNull
    public ViewPreCreationProfile getViewPreCreationProfile() {
        return mViewPreCreationProfile;
    }

    @Provides
    @NonNull
    public ViewPoolProfiler.Reporter getViewPoolReporter() {
        return mViewPoolReporter;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.VISUAL_ERRORS_ENABLED)
    public boolean getAreVisualErrorsEnabled() {
        return mVisualErrors;
    }

    @Provides
    @kotlin.Deprecated(message = "Accessibility is always enabled")
    @ExperimentFlag(experiment = Experiment.ACCESSIBILITY_ENABLED)
    public boolean isAccessibilityEnabled() {
        return mAccessibilityEnabled;
    }

    @Provides
    @Named(Names.FORCE_ACCESSIBILITY_ENABLE)
    public boolean getForceAccessibilityEnable() {
        return mForceAccessibilityEnable;
    }

    @Provides
    @Named(Names.CONSUME_TOUCHES_TO_CLEAR_INPUT_FOCUS)
    public boolean getConsumeTouchesToClearInputFocus() {
        return mConsumeTouchesToClearInputFocus;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.BIND_ON_ATTACH_ENABLED)
    public boolean isBindOnAttachEnabled() {
        return mBindOnAttachEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.COMPLEX_REBIND_ENABLED)
    public boolean isComplexRebindEnabled() {
        return mComplexRebindEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.STRICT_ITEM_BUILDER_VIEW_REUSE_ENABLED)
    public boolean isStrictItemBuilderViewReuseEnabled() {
        return mStrictItemBuilderViewReuseEnabled;
    }

    @Provides
    @ExperimentFlag(experiment = Experiment.PERMANENT_DEBUG_PANEL_ENABLED)
    public boolean isPermanentDebugPanelEnabled() {
        return mPermanentDebugPanelEnabled;
    }

    @Provides
    public float getRecyclerScrollInterceptionAngle() {
        return mRecyclerScrollInterceptionAngle;
    }

    @Provides
    @NonNull
    public DivAnimationsEnabledProvider getAnimationsEnabledProvider() {
        return mAnimationsEnabledProvider;
    }

    @Provides
    @NonNull
    public DivCompatibilityFeatures getCompatibilityFeatures() {
        return mCompatibilityFeatures;
    }

    @NonNull
    public DivVariableController getDivVariableController() {
        return mDivVariableController;
    }

    @Deprecated
    @InternalApi
    public GlobalVariableController getGlobalVariableController() {
        return new GlobalVariableController(mDivVariableController);
    }

    public static class Builder {

        @NonNull
        private final DivImageLoader mImageLoader;
        @Nullable
        private DivActionHandler mActionHandler;
        @Nullable
        private Div2Logger mDiv2Logger;
        @Nullable
        private DivErrorsReporter mDivErrorsReporter;
        @Nullable
        private DivDataChangeListener mDivDataChangeListener;
        @Nullable
        private DivStateChangeListener mDivStateChangeListener;
        @Nullable
        private DivStateCache mDivStateCache;
        @Nullable
        private Div2ImageStubProvider mDiv2ImageStubProvider;
        @NonNull
        private final List<DivVisibilityChangeListener> mDivVisibilityChangeListeners = new ArrayList<>();
        @Nullable
        private DivPlayerFactory mDivPlayerFactory;
        @Nullable
        private DivPlayerPreloader mDivPlayerPreloader;
        @Nullable
        private DivCustomContainerViewAdapter mDivCustomContainerViewAdapter;
        @Nullable
        private DivTooltipRestrictor mTooltipRestrictor;
        @NonNull
        private final List<DivExtensionHandler> mExtensionHandlers = new ArrayList<>();
        @NonNull
        private final List<DivExtensionHandler> mWildcardExtensionHandlers = new ArrayList<>();
        @Nullable
        private DivDownloader mDivDownloader;
        @Nullable
        private DivTypefaceProvider mTypefaceProvider;
        @Nullable
        private Map<String, DivTypefaceProvider> mAdditionalTypefaceProviders;
        @Nullable
        private ViewPreCreationProfile mViewPreCreationProfile;
        @Nullable
        private ViewPoolProfiler.Reporter mViewPoolReporter;
        @Nullable
        private DivVariableController mDivVariableController;
        private boolean mTapBeaconsEnabled = Experiment.TAP_BEACONS_ENABLED.getDefaultValue();
        private boolean mVisibilityBeaconsEnabled = Experiment.VISIBILITY_BEACONS_ENABLED.getDefaultValue();
        private boolean mVisibilityTokenIndexEnabled = Experiment.VISIBILITY_TOKEN_INDEX_ENABLED.getDefaultValue();
        private boolean mSwipeOutBeaconsEnabled = Experiment.SWIPE_OUT_BEACONS_ENABLED.getDefaultValue();
        private boolean mLongtapActionsPassToChild = Experiment.LONGTAP_ACTIONS_PASS_TO_CHILD_ENABLED.getDefaultValue();
        private boolean mShouldIgnoreMenuItemsInActions = Experiment.IGNORE_ACTION_MENU_ITEMS_ENABLED.getDefaultValue();
        private boolean mSupportHyphenation = Experiment.HYPHENATION_SUPPORT_ENABLED.getDefaultValue();
        private boolean mVisualErrors = Experiment.VISUAL_ERRORS_ENABLED.getDefaultValue();
        private boolean mAccessibilityEnabled = Experiment.ACCESSIBILITY_ENABLED.getDefaultValue();
        private boolean mForceAccessibilityEnable;
        private boolean mConsumeTouchesToClearInputFocus = true;
        private boolean mViewPoolEnabled = Experiment.VIEW_POOL_ENABLED.getDefaultValue();
        private boolean mViewPoolProfilingEnabled = Experiment.VIEW_POOL_PROFILING_ENABLED.getDefaultValue();
        private boolean mViewPoolOptimizationDebug = Experiment.VIEW_POOL_OPTIMIZATION_DEBUG.getDefaultValue();
        private boolean mResourceCacheEnabled = Experiment.RESOURCE_CACHE_ENABLED.getDefaultValue();
        private boolean mMultipleStateChangeEnabled = Experiment.MULTIPLE_STATE_CHANGE_ENABLED.getDefaultValue();
        private boolean mBindOnAttachEnabled = false;
        private boolean mComplexRebindEnabled = Experiment.COMPLEX_REBIND_ENABLED.getDefaultValue();
        private boolean mStrictItemBuilderViewReuseEnabled =
                Experiment.STRICT_ITEM_BUILDER_VIEW_REUSE_ENABLED.getDefaultValue();
        private boolean mPagerPageClipEnabled = Experiment.PAGER_PAGE_CLIP_ENABLED.getDefaultValue();
        private boolean mPermanentDebugPanelEnabled = Experiment.PERMANENT_DEBUG_PANEL_ENABLED.getDefaultValue();
        private float mRecyclerScrollInterceptionAngle = DivRecyclerView.NOT_INTERCEPT;
        private boolean mRenderEffectEnabled = Experiment.RENDER_EFFECT_ENABLED.getDefaultValue();
        private boolean mDeferredVideoPlayerCreationEnabled =
                Experiment.DEFER_VIDEO_PLAYER_CREATION_ENABLED.getDefaultValue();
        private boolean mImageLayoutOptimizationEnabled =
                Experiment.IMAGE_LAYOUT_OPTIMIZATION_ENABLED.getDefaultValue();
        @NonNull
        private DivAnimationsEnabledProvider mAnimationsEnabledProvider = DivAnimationsEnabledProvider.DEFAULT;
        @NonNull
        private DivCompatibilityFeatures mCompatibilityFeatures = new DivCompatibilityFeatures();

        public Builder(@NonNull DivImageLoader imageLoader) {
            mImageLoader = imageLoader;
        }

        @NonNull
        public Builder actionHandler(@NonNull DivActionHandler actionHandler) {
            mActionHandler = actionHandler;
            return this;
        }

        @NonNull
        public Builder div2Logger(@NonNull Div2Logger logger) {
            mDiv2Logger = logger;
            return this;
        }

        @NonNull
        public Builder divErrorsReporter(@NonNull DivErrorsReporter reporter) {
            mDivErrorsReporter = reporter;
            return this;
        }

        @NonNull
        public Builder divDataChangeListener(@NonNull DivDataChangeListener listener) {
            mDivDataChangeListener = listener;
            return this;
        }

        @NonNull
        public Builder divStateChangeListener(@NonNull DivStateChangeListener divStateChangeListener) {
            mDivStateChangeListener = divStateChangeListener;
            return this;
        }

        @NonNull
        public Builder divStateCache(@NonNull DivStateCache divStateCache) {
            mDivStateCache = divStateCache;
            return this;
        }

        @NonNull
        public Builder div2ImageStubProvider(@NonNull Div2ImageStubProvider div2ImageStubProvider) {
            mDiv2ImageStubProvider = div2ImageStubProvider;
            return this;
        }

        @NonNull
        public Builder divVisibilityChangeListener(@NonNull DivVisibilityChangeListener listener) {
            mDivVisibilityChangeListeners.add(listener);
            return this;
        }

        @NonNull
        public Builder divCustomContainerViewAdapter(
                @NonNull DivCustomContainerViewAdapter divCustomContainerViewAdapter) {
            mDivCustomContainerViewAdapter = divCustomContainerViewAdapter;
            return this;
        }

        @NonNull
        public Builder divPlayerFactory(@NonNull DivPlayerFactory divPlayerFactory) {
            mDivPlayerFactory = divPlayerFactory;
            return this;
        }

        @NonNull
        @Deprecated // Use DivPlayerFactory to setup preloader
        public Builder divPlayerPreloader(@NonNull DivPlayerPreloader divPlayerPreloader) {
            mDivPlayerPreloader = divPlayerPreloader;
            return this;
        }

        @NonNull
        public Builder tooltipRestrictor(@NonNull DivTooltipRestrictor tooltipRestrictor) {
            mTooltipRestrictor = tooltipRestrictor;
            return this;
        }

        @NonNull
        public Builder enableTapBeacons() {
            mTapBeaconsEnabled = true;
            return this;
        }

        @NonNull
        public Builder enableVisibilityBeacons() {
            mVisibilityBeaconsEnabled = true;
            return this;
        }

        @NonNull
        public Builder swipeOutBeacons(Boolean enabled) {
            mSwipeOutBeaconsEnabled = enabled;
            return this;
        }

        /**
         * Used for enable longtap actions in container child.
         */
        @NonNull
        public Builder enableLongtapActionsPassingToChild() {
            mLongtapActionsPassToChild = true;
            return this;
        }

        @NonNull
        public Builder extension(@NonNull DivExtensionHandler extensionHandler) {
            mExtensionHandlers.add(extensionHandler);
            return this;
        }

        @NonNull
        public Builder wildcardExtension(@NonNull DivExtensionHandler extensionHandler) {
            mWildcardExtensionHandlers.add(extensionHandler);
            return this;
        }

        /**
         * A default implementation, [DefaultDivDownloader], is available.
         */
        @NonNull
        public Builder divDownloader(@NonNull DivDownloader divDownloader) {
            mDivDownloader = divDownloader;
            return this;
        }

        @NonNull
        public Builder additionalTypefaceProviders(
            @NonNull Map<String, DivTypefaceProvider> typefaceProviders
        ) {
            mAdditionalTypefaceProviders = typefaceProviders;
            return this;
        }

        @NonNull
        public Builder typefaceProvider(@NonNull DivTypefaceProvider typefaceProvider) {
            mTypefaceProvider = typefaceProvider;
            return this;
        }

        @NonNull
        public Builder viewPreCreationProfile(@NonNull ViewPreCreationProfile viewPreCreationProfile) {
            mViewPreCreationProfile = viewPreCreationProfile;
            return this;
        }

        @NonNull
        public Builder viewPoolReporter(@NonNull ViewPoolProfiler.Reporter viewPoolReporter) {
            mViewPoolReporter = viewPoolReporter;
            return this;
        }

        /**
         * Despite method's name, the flag just shutdown support for {@link com.yandex.div2.DivAction#menuItems}.
         */
        @NonNull
        public Builder overrideContextMenuHandler(boolean shouldIgnore) {
            mShouldIgnoreMenuItemsInActions = shouldIgnore;
            return this;
        }

        /**
         * Shows tiny error counter at each div. Click on counter open detailed error view.
         */
        @NonNull
        public Builder visualErrorsEnabled(boolean enabled) {
            mVisualErrors = enabled;
            return this;
        }

        @NonNull
        public Builder supportHyphenation(boolean supportHyphenation) {
            mSupportHyphenation = supportHyphenation;
            return this;
        }

        @NonNull
        public Builder enableAccessibility(boolean enable) {
            mAccessibilityEnabled = enable;
            return this;
        }

        /**
         * Forces accessibility metadata binding when touch exploration is disabled.
         * Intended for UI automation builds.
         */
        @NonNull
        public Builder forceAccessibilityEnable(boolean enable) {
            mForceAccessibilityEnable = enable;
            return this;
        }

        /**
         * Controls whether a focused input makes Div2View consume background touch gestures
         * to clear focus on a tap. Enabled by default.
         *
         * Disable to allow normal touch dispatch without consuming gestures solely to clear input focus,
         * for example when an input is hosted in a full-screen overlay above scrollable content.
         * Other touch handlers may still consume gestures. This disables background-tap focus clearing
         * by Div2View; action-driven focus handling is unchanged.
         */
        @NonNull
        public Builder consumeTouchesToClearInputFocus(boolean consume) {
            mConsumeTouchesToClearInputFocus = consume;
            return this;
        }

        @NonNull
        public Builder enableViewPool(boolean enable) {
            mViewPoolEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enableViewPoolProfiling(boolean enable) {
            mViewPoolProfilingEnabled = enable;
            return this;
        }

        @NonNull
        public Builder debugViewPoolOptimization(boolean enable) {
            mViewPoolOptimizationDebug = enable;
            return this;
        }

        @NonNull
        public Builder enableResourceCache(boolean enable) {
            mResourceCacheEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enableMultipleStateChange(boolean enable) {
            mMultipleStateChangeEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enableBindOnAttach(boolean enable) {
            mBindOnAttachEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enableComplexRebind(boolean enable) {
            mComplexRebindEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enableStrictItemBuilderViewReuse(boolean enable) {
            mStrictItemBuilderViewReuseEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enablePagerPageClipping(boolean enable) {
            mPagerPageClipEnabled = enable;
            return this;
        }

        @NonNull
        public Builder enablePermanentDebugPanel(boolean enable) {
            mPermanentDebugPanelEnabled = enable;
            return this;
        }

        @NonNull
        public Builder divVariableController(DivVariableController variableController) {
            mDivVariableController = variableController;
            return this;
        }

        @Deprecated
        @InternalApi
        @NonNull
        public Builder globalVariableController(GlobalVariableController variableController) {
            return this;
        }

        public Builder recyclerScrollInterceptionAngle(float angle) {
            mRecyclerScrollInterceptionAngle = angle;
            return this;
        }

        @NonNull
        public Builder setRenderEffectEnabled(boolean enable) {
            mRenderEffectEnabled = enable;
            return this;
        }

        /**
         * Configures whether video player creation waits for parent RecyclerView scrolling to become idle.
         */
        @NonNull
        public Builder enableDeferredVideoPlayerCreation(boolean enable) {
            mDeferredVideoPlayerCreationEnabled = enable;
            return this;
        }

        /**
         * Enables indexed lookup of tracked visibility actions. Disabled by default.
         * Applies to both appearance and disappearance actions.
         */
        @NonNull
        public Builder enableVisibilityTokenIndex(boolean enable) {
            mVisibilityTokenIndexEnabled = enable;
            return this;
        }

        /**
         * Skips drawable-induced layout requests for regular images with drawable-independent dimensions.
         * Disabled by default. Does not apply to GIFs.
         */
        @NonNull
        public Builder enableImageLayoutOptimization(boolean enable) {
            mImageLayoutOptimizationEnabled = enable;
            return this;
        }

        @NonNull
        public Builder animationsEnabledProvider(@NonNull DivAnimationsEnabledProvider provider) {
            mAnimationsEnabledProvider = provider;
            return this;
        }

        /**
         * Opt-in features for markup that relies on earlier DivKit versions, see {@link DivCompatibilityFeatures}.
         */
        @NonNull
        public Builder compatibilityFeatures(@NonNull DivCompatibilityFeatures features) {
            mCompatibilityFeatures = features;
            return this;
        }

        @NonNull
        public DivConfiguration build() {
            DivTypefaceProvider nonNullTypefaceProvider =
                    mTypefaceProvider == null ? DivTypefaceProvider.DEFAULT : mTypefaceProvider;
            DivPlayerFactory divPlayerFactory =
                    mDivPlayerFactory == null ? DivPlayerFactory.STUB : mDivPlayerFactory;
            DivPlayerPreloader divPlayerPreloader =
                    mDivPlayerPreloader == null ? divPlayerFactory.makePreloader() : mDivPlayerPreloader;
            return new DivConfiguration(
                    mImageLoader,
                    mActionHandler == null ? new DivActionHandler() : mActionHandler,
                    mDiv2Logger == null ? Div2Logger.STUB : mDiv2Logger,
                    mDivErrorsReporter == null ? DivErrorsReporter.STUB : mDivErrorsReporter,
                    mDivDataChangeListener == null ? DivDataChangeListener.STUB : mDivDataChangeListener,
                    mDivStateChangeListener == null ? DivStateChangeListener.STUB : mDivStateChangeListener,
                    mDivStateCache == null ? new InMemoryDivStateCache() : mDivStateCache,
                    mDiv2ImageStubProvider == null ? Div2ImageStubProvider.STUB : mDiv2ImageStubProvider,
                    mDivVisibilityChangeListeners,
                    mDivCustomContainerViewAdapter == null ? DivCustomContainerViewAdapter.STUB
                            : mDivCustomContainerViewAdapter,
                    divPlayerFactory,
                    divPlayerPreloader,
                    mTooltipRestrictor == null ? DivTooltipRestrictor.STUB : mTooltipRestrictor,
                    mExtensionHandlers,
                    mWildcardExtensionHandlers,
                    mDivDownloader,
                    nonNullTypefaceProvider,
                    mAdditionalTypefaceProviders == null ? new HashMap<>() : mAdditionalTypefaceProviders,
                    mViewPreCreationProfile == null ? new ViewPreCreationProfile() : mViewPreCreationProfile,
                    mViewPoolReporter == null ? ViewPoolProfiler.Reporter.NO_OP : mViewPoolReporter,
                    mDivVariableController == null ? new DivVariableController() : mDivVariableController,
                    mTapBeaconsEnabled,
                    mVisibilityBeaconsEnabled,
                    mVisibilityTokenIndexEnabled,
                    mSwipeOutBeaconsEnabled,
                    mLongtapActionsPassToChild,
                    mShouldIgnoreMenuItemsInActions,
                    mVisualErrors,
                    mSupportHyphenation,
                    mAccessibilityEnabled,
                    mForceAccessibilityEnable,
                    mConsumeTouchesToClearInputFocus,
                    mViewPoolEnabled,
                    mViewPoolProfilingEnabled,
                    mViewPoolOptimizationDebug,
                    mResourceCacheEnabled,
                    mMultipleStateChangeEnabled,
                    mBindOnAttachEnabled,
                    mComplexRebindEnabled,
                    mStrictItemBuilderViewReuseEnabled,
                    mPagerPageClipEnabled,
                    mPermanentDebugPanelEnabled,
                    mRecyclerScrollInterceptionAngle,
                    mRenderEffectEnabled,
                    mDeferredVideoPlayerCreationEnabled,
                    mImageLayoutOptimizationEnabled,
                    mAnimationsEnabledProvider,
                    mCompatibilityFeatures);
        }
    }
}
