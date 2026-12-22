package com.yandex.divkit.demo.div

import android.app.Activity
import android.net.Uri
import android.view.ContextThemeWrapper
import androidx.lifecycle.LifecycleOwner
import com.yandex.div.backdrop.BackdropEffectExtensionHandler
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivActionHandler
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.DivKit
import com.yandex.div.core.DivViewFacade
import com.yandex.div.core.experiments.Experiment
import com.yandex.div.core.expression.evaluation.DictEvaluator
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.view2.Div2View
import com.yandex.div.font.YandexSansDisplayDivTypefaceProvider
import com.yandex.div.font.YandexSansDivTypefaceProvider
import com.yandex.div.gesture.DivGestureExtensionHandler
import com.yandex.div.gesture.ParsingErrorLoggerFactory
import com.yandex.div.internal.KLog
import com.yandex.div.internal.viewpool.ViewPoolProfiler
import com.yandex.div.internal.viewpool.ViewPreCreationProfile
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.json.expressions.Expression.Companion.constant
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.markdown.DivMarkdownExtensionHandler
import com.yandex.div.rive.withRivePropsParser
import com.yandex.div.serialization.DivKitJsonParser
import com.yandex.div.shimmer.DivShimmerExtensionHandler
import com.yandex.div.shine.DivShineExtensionHandler
import com.yandex.div.shine.DivShineLogger
import com.yandex.div.sizeprovider.DivSizeProviderExtensionHandler
import com.yandex.div.video.m3.ExoDivPlayerFactory
import com.yandex.div2.ColorValue
import com.yandex.div2.DivAction
import com.yandex.div2.DivActionSetVariable
import com.yandex.div2.DivActionTyped
import com.yandex.div2.DivData
import com.yandex.div2.DivPatch
import com.yandex.div2.DivTypedValue
import com.yandex.divkit.demo.Container
import com.yandex.divkit.demo.R
import com.yandex.divkit.demo.font.RobotoFlexTypefaceProvider
import com.yandex.divkit.demo.font.YandexSansCondensedTypefaceProvider
import com.yandex.divkit.demo.utils.DemoUriHandler
import com.yandex.divkit.demo.utils.MetricaUtils
import com.yandex.divkit.demo.utils.lifecycleOwner
import com.yandex.divkit.demo.utils.showToast
import com.yandex.divkit.regression.ScenarioLogDelegate
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.core.MarkwonTheme

fun divConfiguration(
    activity: Activity,
    logDelegate: ScenarioLogDelegate = ScenarioLogDelegate.Stub,
    isRiveEnabled: Boolean = true,
): DivConfiguration.Builder {
    val reporter = MetricaUtils.getReporter(activity)
    val flagPreferenceProvider = Container.flagPreferenceProvider
    return DivConfiguration.Builder(Container.imageLoader)
        .actionHandler(DemoDivActionHandler(Container.uriHandler))
        .divCustomContainerViewAdapter(
            DemoDivCustomViewAdapter(activity, isRiveEnabled)
        )
        .div2Logger(DemoDiv2Logger(logDelegate))
        .enableVisibilityBeacons()
        .enableAccessibility(true)
        .enableLongtapActionsPassingToChild()
        .enableViewPool(
            flagPreferenceProvider.getExperimentFlag(Experiment.VIEW_POOL_ENABLED)
        )
        .viewPreCreationProfile(ViewPreCreationProfile())
        .enableViewPoolProfiling(
            flagPreferenceProvider.getExperimentFlag(Experiment.VIEW_POOL_PROFILING_ENABLED)
        )
        .enableMultipleStateChange(
            flagPreferenceProvider.getExperimentFlag(Experiment.MULTIPLE_STATE_CHANGE_ENABLED)
        )
        .enableComplexRebind(
            flagPreferenceProvider.getExperimentFlag(Experiment.COMPLEX_REBIND_ENABLED)
        )
        .enablePermanentDebugPanel(
            flagPreferenceProvider.getExperimentFlag(Experiment.PERMANENT_DEBUG_PANEL_ENABLED)
        )
        .setRenderEffectEnabled(
            flagPreferenceProvider.getExperimentFlag(Experiment.RENDER_EFFECT_ENABLED)
        )
        .tooltipRestrictor { _, _, _, _ -> true }
        .divDownloader(Container.downloader)
        .typefaceProvider(YandexSansDivTypefaceProvider(activity))
        .additionalTypefaceProviders(
            mapOf(
                "display" to YandexSansDisplayDivTypefaceProvider(activity),
                "condensed" to YandexSansCondensedTypefaceProvider(activity),
                "roboto_flex" to RobotoFlexTypefaceProvider(activity),
            )
        )
        .viewPoolReporter(object : ViewPoolProfiler.Reporter {
            override fun reportEvent(message: String, result: Map<String, Any>) {
                reporter.reportEvent(message, result)
            }
        })
        .supportHyphenation(true)
        .visualErrorsEnabled(true)
        .animationsEnabledProvider(Container.animationsEnabledProvider)
        .extension(DivSizeProviderExtensionHandler())
        .extension(createDivSwipeGestureExtensionHandler())
        .extension(createMarkdownExtension(activity))
        .extension(DivShimmerExtensionHandler())
        .extension(createDivShineExtensionHandler())
        .extension(BackdropEffectExtensionHandler())
        .divPlayerFactory(ExoDivPlayerFactory(activity))
}

fun createDivSwipeGestureExtensionHandler(): DivGestureExtensionHandler {
    return DivGestureExtensionHandler(
        parsingErrorLoggerFactory = object : ParsingErrorLoggerFactory {
            override fun create(key: String) = ParsingErrorLogger.ASSERT
        }
    )
}

fun createDivShineExtensionHandler(): DivShineExtensionHandler {
    return DivShineExtensionHandler(
        logger = object : DivShineLogger {
            override fun logError(e: Exception) = ParsingErrorLogger.ASSERT.logError(e)
        }
    )
}

fun divContext(
    activity: Activity,
    forceDisableLogs: Boolean = false,
    isRiveEnabled: Boolean = true,
    configBuilder: DivConfiguration.Builder.() -> DivConfiguration.Builder = { this },
): Div2Context {
    if (forceDisableLogs) DivKit.enableLogging(false)

    val configuration = divConfiguration(activity, isRiveEnabled = isRiveEnabled)
        .configBuilder()
        .build()

    return divContext(activity, configuration, activity.lifecycleOwner)
}

fun divContext(
    baseContext: ContextThemeWrapper,
    configuration: DivConfiguration,
    lifecycleOwner: LifecycleOwner?
): Div2Context {
    return Div2Context(baseContext, configuration, themeId = R.style.Div_Theme_Demo, lifecycleOwner)
}

open class DemoDivActionHandler(private val uriHandler: DemoUriHandler) : DivActionHandler() {
    override fun handleActionUrl(uri: Uri?, view: DivViewFacade): Boolean {
        if (super.handleActionUrl(uri, view)) {
            return true
        }

        KLog.d(TAG) { "layoutId=${view.divTag.id}" }
        return if (uri == null) {
            false
        } else {
            uriHandler.handle(uri)
        }
    }

    override fun handleAction(action: DivAction, view: DivViewFacade, resolver: ExpressionResolver): Boolean {
        return super.handleAction(action, view, resolver) || action.url != null &&
            handleActionUrl(action.url?.evaluate(resolver), view)
    }

    override fun handleCustomTypedAction(
        action: DivActionTyped,
        scopeId: String?,
        view: DivViewFacade,
        actionUid: String?,
        reason: String?,
        evaluatedPayload: DictEvaluator?
    ) {
        val divView = view as? Div2View ?: return
        val payload: Map<String, Any?> = evaluatedPayload?.get()
            ?.getOrNull()
            ?: return

        val type = payload["type"] ?: return
        when (type) {
            "change_color" -> {
                val newColor = payload["color"] as String
                divView.handleAction(
                    DivAction(
                        typed = DivActionTyped.SetVariable(
                            DivActionSetVariable(
                                value = DivTypedValue.Color(
                                    ColorValue(constant(Color.parse(newColor).toArgb()))
                                ),
                                variableName = constant("color"))
                        ),
                        scopeId = scopeId?.let { constant(it) },
                        logId = constant("color change"),
                    )

                )
            }
            else -> view.view.context.showToast("No one can handle custom action with type '$type'")
        }
    }

    private companion object {
        private const val TAG = "DemoDivActionHandler"
    }
}

fun JsonObject.parseToDiv2(
    errorLogger: ParsingErrorLogger? = null,
    componentName: String? = null,
): DivData {
    return if (isDiv2Data()) {
        asDiv2DataWithTemplates(errorLogger, componentName)
    } else {
        createParser(errorLogger).createDivDataWithHistograms(this, componentName)
    }
}

fun JsonObject.parseToDiv2List(
    errorLogger: ParsingErrorLogger? = null,
    componentName: String? = null,
): List<DivData> {
    val cards = optArray("cards") ?: return listOf(parseToDiv2(errorLogger, componentName))
    val parser = createParser(errorLogger, optObject("templates"), componentName)
    return List(cards.size) { parser.createDivDataWithHistograms(cards.getObject(it), componentName) }
}

fun JsonObject.isDiv2Data() = optObject("card") != null

fun JsonObject.asDiv2DataWithTemplates(
    errorLogger: ParsingErrorLogger? = null,
    componentName: String? = null,
): DivData {
    val card = getObject("card")
    val parser = createParser(errorLogger, optObject("templates"), componentName)
    return parser.createDivDataWithHistograms(card, componentName)
}

fun JsonObject.asDivPatchWithTemplates(errorLogger: ParsingErrorLogger? = null): DivPatch {
    val patch = getObject("patch")
    val parser = createParser(errorLogger, optObject("templates"))
    return parser.deserializePatch(patch.asOrgJsonObject())
}

private val baseParser by lazy {
    DivKitJsonParser.Builder().withRivePropsParser().build()
}

internal fun parseDivData(templates: JsonObject?, card: JsonObject): DivData {
    val parser = baseParser.newBuilder().logger(ParsingErrorLogger.ASSERT).build()
    templates?.let { parser.retainTemplates(it.asOrgJsonObject()) }
    return parser.deserializeData(card.asOrgJsonObject())
}

private fun createParser(
    errorLogger: ParsingErrorLogger?,
    templates: JsonObject? = null,
    componentName: String? = null,
): DivKitJsonParser = baseParser.newBuilder()
    .logger(errorLogger ?: ParsingErrorLogger.LOG)
    .build()
    .apply {
        templates?.let { parseTemplatesWithHistograms(it, componentName) }
    }

private fun createMarkdownExtension(context: Activity): DivMarkdownExtensionHandler {
    val plugin = object : AbstractMarkwonPlugin() {
        override fun configureTheme(builder: MarkwonTheme.Builder) {
            builder.linkColor(Color.parse("#0000EE").toArgb())
            super.configureTheme(builder)
        }
    }
    return DivMarkdownExtensionHandler(context, listOf(plugin))
}

private fun DivKitJsonParser.createDivDataWithHistograms(data: JsonObject, componentName: String?): DivData {
    val card = data.asOrgJsonObject()
    return Container.parsingHistogramReporter.measureDataParsing(card, componentName) {
        deserializeData(card)
    }
}

private fun DivKitJsonParser.parseTemplatesWithHistograms(templates: JsonObject, componentName: String?) {
    val json = templates.asOrgJsonObject()
    Container.parsingHistogramReporter.measureTemplatesParsing(json, componentName) {
        retainTemplates(json)
    }
}
