@file:JvmName("BuiltInParser")

package com.yandex.div.parser.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.model.DivTemplate
import com.yandex.div.model.DivVariable
import com.yandex.div.parser.json.context.ParsingContext
import kotlin.jvm.JvmName

@ExperimentalApi
@Throws(ParsingException::class)
public fun DivData.Companion.fromJson(env: ParsingContext, json: JsonObject): DivData {
    return builtInParserComponent.divDataJsonEntityParser
        .value
        .deserialize(context = env, data = json)
}

@ExperimentalApi
@Throws(ParsingException::class)
public fun DivPatch.Companion.fromJson(env: ParsingContext, json: JsonObject): DivPatch {
    return builtInParserComponent.divPatchJsonEntityParser
        .value
        .deserialize(context = env, data = json)
}

@ExperimentalApi
@Throws(ParsingException::class)
public fun DivAction.Companion.fromJson(env: ParsingContext, json: JsonObject): DivAction {
    return builtInParserComponent.divActionJsonEntityParser
        .value
        .deserialize(context = env, data = json)
}

@ExperimentalApi
@Throws(ParsingException::class)
public fun ParsingContext.parseVariable(json: JsonObject): DivVariable {
    return builtInParserComponent.divVariableJsonEntityParser
        .value
        .deserialize(context = this, data = json)
}

@ExperimentalApi
@Throws(ParsingException::class)
public fun ParsingContext.parseTemplate(json: JsonObject): DivTemplate {
    return builtInParserComponent.divJsonTemplateParser
        .value
        .deserialize(context = this, data = json)
}

internal val builtInParserComponent = JsonParserComponent()
