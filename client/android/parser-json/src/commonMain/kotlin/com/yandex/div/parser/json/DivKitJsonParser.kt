package com.yandex.div.parser.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.model.DivTemplate
import com.yandex.div.parser.json.context.ParsingContext
import com.yandex.div.parser.json.context.ParsingContextImpl
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.logger.TemplateParsingErrorLogger
import com.yandex.div.parser.json.serialization.TemplateParsingResult
import com.yandex.div.parser.json.template.CachingTemplateProvider
import com.yandex.div.parser.json.template.InMemoryTemplateProvider
import com.yandex.div.parser.json.template.TemplateProvider

@ExperimentalApi
public class DivKitJsonParser private constructor(
    private val parserComponent: JsonParserComponent,
    private val context: CachingParsingContextImpl
) {

    @Throws(ParsingException::class)
    public fun deserializeData(data: JsonObject): DivData {
        return parserComponent.divDataJsonEntityParser.value.deserialize(context, data)
    }

    @Throws(ParsingException::class)
    public fun serializeData(value: DivData): JsonObject {
        return parserComponent.divDataJsonEntityParser.value.serialize(context, value)
    }

    @Throws(ParsingException::class)
    public fun deserializePatch(data: JsonObject): DivPatch {
        return parserComponent.divPatchJsonEntityParser.value.deserialize(context, data)
    }

    @Throws(ParsingException::class)
    public fun serializePatch(value: DivPatch): JsonObject {
        return parserComponent.divPatchJsonEntityParser.value.serialize(context, value)
    }

    @Throws(ParsingException::class)
    public fun deserializeAction(data: JsonObject): DivAction {
        return parserComponent.divActionJsonEntityParser.value.deserialize(context, data)
    }

    public fun parseTemplates(data: JsonObject): TemplateParsingResult<DivTemplate> {
        val templates = linkedMapOf<String, DivTemplate>()
        val templateDependencies = linkedMapOf<String, Set<String>>()
        try {
            val orderedNamesWithDependencies = JsonTopologicalSorting.sort(context, data)
            context.templates.takeSnapshot(templates)
            val templateProvider = TemplateProvider.wrap(templates)

            orderedNamesWithDependencies.forEach { (name, dependencies) ->
                val templateContext = ParsingContextImpl(
                    templates = templateProvider,
                    logger = TemplateParsingErrorLogger(context.logger, name)
                )
                try {
                    val template = parserComponent.divJsonTemplateParser.value
                        .deserialize(templateContext, data.getObject(name))
                    templates[name] = template
                    if (dependencies.isNotEmpty()) {
                        templateDependencies[name] = dependencies
                    }
                } catch (e: ParsingException) {
                    context.logger.logTemplateError(e, name)
                }
            }
        } catch (e: Exception) {
            context.logger.logError(e)
        }

        return TemplateParsingResult(templates, templateDependencies)
    }

    public fun retainTemplates(data: JsonObject): TemplateParsingResult<DivTemplate> {
        val result = parseTemplates(data)
        context.templates.putAll(result.templates)
        return result
    }

    public class Builder {

        private var logger: ParsingErrorLogger = ParsingErrorLogger.LOG

        public fun logger(logger: ParsingErrorLogger): Builder {
            this.logger = logger
            return this
        }

        public fun build(): DivKitJsonParser {
            return DivKitJsonParser(
                parserComponent = JsonParserComponent(),
                context = CachingParsingContextImpl(
                    templates = CachingTemplateProvider(
                        InMemoryTemplateProvider(),
                        TemplateProvider.empty()
                    ),
                    logger = logger
                )
            )
        }
    }

    private class CachingParsingContextImpl(
        override val templates: CachingTemplateProvider<DivTemplate>,
        override val logger: ParsingErrorLogger
    ) : ParsingContext
}
