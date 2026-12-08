package com.yandex.div.parser.json.context

import com.yandex.div.model.entity.EntityTemplate
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.template.TemplateProvider

internal class ParsingContextImpl(
    override val templates: TemplateProvider<EntityTemplate<*>>,
    override val logger: ParsingErrorLogger
) : ParsingContext
