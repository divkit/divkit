package com.yandex.div.parser.json.serialization

import com.yandex.div.model.entity.EntityTemplate
import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.context.ParsingContext

internal interface TemplateResolver<D, T : EntityTemplate<V>, V> {
    @Throws(ParsingException::class)
    fun resolve(context: ParsingContext, template: T, data: D): V
}
