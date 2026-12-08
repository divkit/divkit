package com.yandex.div.parser.json.context

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.DivTemplate
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.parseTemplate
import com.yandex.div.parser.json.template.CachingTemplateProvider
import com.yandex.div.parser.json.template.InMemoryTemplateProvider
import com.yandex.div.parser.json.template.TemplateProvider
import kotlin.jvm.JvmOverloads

@ExperimentalApi
public class DivParsingEnvironment @JvmOverloads constructor(
    logger: ParsingErrorLogger,
    templateProvider: CachingTemplateProvider<DivTemplate> = CachingTemplateProvider(
        InMemoryTemplateProvider(),
        TemplateProvider.empty(),
    )
) : TemplateParsingEnvironment<DivTemplate>(logger, templateProvider) {

    override val templates: CachingTemplateProvider<DivTemplate> = templateProvider

    override val templateFactory: TemplateFactory<DivTemplate> =
        TemplateFactory { env, _, json -> env.parseTemplate(json) }
}
