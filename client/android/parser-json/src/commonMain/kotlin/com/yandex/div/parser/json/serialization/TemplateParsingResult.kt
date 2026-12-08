package com.yandex.div.parser.json.serialization

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.entity.EntityTemplate

@ExperimentalApi
public data class TemplateParsingResult<T : EntityTemplate<*>>(
    public val templates: Map<String, T>,
    public val templateDependencies: Map<String, Set<String>>
)
