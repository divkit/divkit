package com.yandex.div.parser.json.serialization

import com.yandex.div.model.entity.EntityTemplate

internal interface TemplateParser<D, T : EntityTemplate<*>> : Serializer<D, T>, TemplateDeserializer<D, T>
