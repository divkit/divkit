package com.yandex.div.parser.json.template

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.entity.EntityTemplate

@ExperimentalApi
public class InMemoryTemplateProvider<T : EntityTemplate<*>> : TemplateProvider<T> {

    private val templatesMap = mutableMapOf<String, T>()

    override fun get(templateId: String): T? = templatesMap[templateId]

    internal fun put(templateId: String, jsonTemplate: T) {
        templatesMap[templateId] = jsonTemplate
    }

    internal fun takeSnapshot(target: MutableMap<String, T>) {
        target.putAll(templatesMap)
    }
}
