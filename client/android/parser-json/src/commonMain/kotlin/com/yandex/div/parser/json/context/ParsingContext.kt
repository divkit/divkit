package com.yandex.div.parser.json.context

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.entity.EntityTemplate
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.div.parser.json.template.TemplateProvider

/**
 * Context used by DivKit JSON parsers when reading cards and templates.
 */
@ExperimentalApi
public interface ParsingContext {
    /**
     * Looks up parsed templates by ID for inheritance and instantiation.
     */
    public val templates: TemplateProvider<EntityTemplate<*>>

    /**
     * Receives parsing errors and errors reported by parsed expressions.
     */
    public val logger: ParsingErrorLogger

    /**
     * Whether template fields can be overridden by their own JSON keys during resolution.
     *
     * Defaults to `true`. The parser disables these overrides for objects nested in template fields.
     * Explicit references such as `"$text": "title_text"` are resolved in either case.
     */
    public val allowPropertyOverride: Boolean
        get() = true
}
