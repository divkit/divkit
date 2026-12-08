package com.yandex.div.parser.json.context

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.entity.EntityTemplate
import com.yandex.div.parser.json.JsonTopologicalSorting
import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.logger.TemplateParsingErrorLogger
import com.yandex.div.parser.json.template.CachingTemplateProvider
import com.yandex.div.parser.json.template.InMemoryTemplateProvider
import com.yandex.div.parser.json.template.TemplateProvider
import kotlin.jvm.JvmOverloads

@ExperimentalApi
public abstract class TemplateParsingEnvironment<T: EntityTemplate<*>> @JvmOverloads constructor(
    override val logger: ParsingErrorLogger,
    private val mainTemplateProvider: CachingTemplateProvider<T> = CachingTemplateProvider(
        InMemoryTemplateProvider(),
        TemplateProvider.empty(),
    ),
) : ParsingContext {

    public abstract val templateFactory: TemplateFactory<T>

    override val templates: TemplateProvider<T> = mainTemplateProvider

    public fun parseTemplates(json: JsonObject) {
        val result = parseTemplatesWithResult(json)
        mainTemplateProvider.putAll(result.parsedTemplates)
    }

    /**
     * Parses json with templates memoizing dependencies between them along the way.
     * @return object consisting of two maps with parsed templates and their dependencies.
     */
    public fun parseTemplatesWithResult(json: JsonObject): TemplateParsingResult<T> {
        val parsedTemplates = linkedMapOf<String, T>()
        val templateDependencies = linkedMapOf<String, Set<String>>()
        try {
            val orderedNamesWithDependencies = JsonTopologicalSorting.sort(this, json)
            mainTemplateProvider.takeSnapshot(parsedTemplates)
            val tmpProvider = TemplateProvider.wrap(parsedTemplates)

            orderedNamesWithDependencies.forEach { (name, dependencies) ->
                try {
                    val context = ParsingContextImpl(tmpProvider, TemplateParsingErrorLogger(logger, name))
                    val template = templateFactory.create(context, topLevel = true, json.getObject(name))
                    parsedTemplates[name] = template
                    if (dependencies.isNotEmpty()) {
                        templateDependencies[name] = dependencies
                    }
                } catch (e: ParsingException) {
                    logger.logTemplateError(e, name)
                }
            }
        } catch (e: Exception) {
            logger.logError(e)
        }

        return TemplateParsingResult(parsedTemplates, templateDependencies)
    }

    public fun interface TemplateFactory<T> {
        public fun create(env: ParsingContext, topLevel: Boolean, json: JsonObject): T
    }

    public class TemplateParsingResult<T>(
        public val parsedTemplates: Map<String, T>,
        public val templateDependencies: Map<String, Set<String>>
    )
}
