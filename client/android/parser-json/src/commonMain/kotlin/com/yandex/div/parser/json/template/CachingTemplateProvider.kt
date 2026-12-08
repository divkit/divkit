package com.yandex.div.parser.json.template

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.entity.EntityTemplate

/**
 * Caches templates obtained from a fallback provider in memory.
 */
@ExperimentalApi
public open class CachingTemplateProvider<T : EntityTemplate<*>>(
    private val cacheProvider: InMemoryTemplateProvider<T>,
    private val fallbackProvider: TemplateProvider<T>,
) : TemplateProvider<T> {

    override fun get(templateId: String): T? {
        cacheProvider[templateId]?.let {
            return it
        }

        fallbackProvider[templateId]?.let {
            cacheProvider.put(templateId, it)
            return it
        }

        return null
    }

    public fun takeSnapshot(target: MutableMap<String, T>) {
        cacheProvider.takeSnapshot(target)
    }

    public fun putAll(parsed: Map<String, T>) {
        parsed.forEach { cacheProvider.put(it.key, it.value) }
    }
}
