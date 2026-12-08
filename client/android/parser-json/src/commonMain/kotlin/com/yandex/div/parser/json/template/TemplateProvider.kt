package com.yandex.div.parser.json.template

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.entity.EntityTemplate

@ExperimentalApi
public fun interface TemplateProvider<out T : EntityTemplate<*>> {
    public operator fun get(templateId: String): T?

    public companion object {
        public fun <T : EntityTemplate<*>> empty(): TemplateProvider<T> = TemplateProvider { null }

        public fun <T : EntityTemplate<*>> wrap(map: Map<String, T>): TemplateProvider<T> =
            TemplateProvider { map[it] }
    }
}
