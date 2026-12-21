package com.yandex.div.parser.json.entity

import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.EntityTemplate
import com.yandex.div.parser.json.context.TemplateParsingEnvironment
import com.yandex.div.parser.json.loadTestDataFile
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.serialization.Deserializer
import kotlin.test.assertEquals

internal class EntityParsingEnvironment(
    logger: ParsingErrorLogger,
) : TemplateParsingEnvironment<EntityTemplate>(logger) {
    val parsers = JsonParserComponent()

    override val templateFactory = TemplateFactory { context, _, json ->
        parsers.entityJsonTemplateParser.value.deserialize(context, json)
    }
}

internal fun <T> Lazy<Deserializer<JsonObject, T>>.parse(
    json: String,
    expectedErrors: Int = 0,
): T = withParsingErrors(expectedErrors) {
    value.deserialize(it, JsonObject(json))
}

internal class EntityTemplateTestCase<T>(
    private val directory: String,
    private val parser: JsonParserComponent.() -> Deserializer<JsonObject, T>,
) {
    fun parse(filename: String, expectedErrors: Int = 0): T {
        val path = "template_test_data/$directory/$filename"
        val fixture = JsonObject(loadTestDataFile(path))
        return withParsingErrors(expectedErrors) { environment ->
            fixture.optObject("templates")?.let(environment::parseTemplates)
            environment.parsers.parser().deserialize(environment, fixture.getObject("entity"))
        }
    }
}

internal fun entityTemplates(directory: String) =
    EntityTemplateTestCase(directory) { entityJsonEntityParser.value }

private inline fun <T> withParsingErrors(
    expectedErrors: Int,
    parse: (EntityParsingEnvironment) -> T,
): T {
    val errors = mutableListOf<Exception>()
    val logger = ParsingErrorLogger { errors.add(it) }
    val result = parse(EntityParsingEnvironment(logger))
    assertEquals(expectedErrors, errors.size, errors.toString())
    return result
}
