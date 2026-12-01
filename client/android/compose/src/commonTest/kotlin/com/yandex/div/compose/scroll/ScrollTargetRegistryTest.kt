package com.yandex.div.compose.scroll

import kotlin.test.Test
import kotlin.test.assertEquals

class ScrollTargetRegistryTest {
    private val registry = ScrollTargetRegistry<String>()

    @Test
    fun `returns both targets registered for the same id`() {
        registry.register("gallery", "first")
        registry.register("gallery", "second")

        assertEquals(setOf("first", "second"), registry.get("gallery"))
    }

    @Test
    fun `unregistering one target keeps the other registered for the same id`() {
        registry.register("gallery", "first")
        registry.register("gallery", "second")

        registry.unregister("gallery", "first")

        assertEquals(setOf("second"), registry.get("gallery"))
    }

    @Test
    fun `returns an empty set after unregistering the last target`() {
        registry.register("gallery", "first")
        registry.register("gallery", "second")
        registry.unregister("gallery", "first")

        registry.unregister("gallery", "second")

        assertEquals(emptySet(), registry.get("gallery"))
    }
}
