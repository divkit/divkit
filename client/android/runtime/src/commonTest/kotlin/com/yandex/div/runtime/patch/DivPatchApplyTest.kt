package com.yandex.div.runtime.patch

import com.yandex.div.model.Div
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.ScopeTestVariables
import com.yandex.div.test.model.action
import com.yandex.div.test.model.change
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.data
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.grid
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.separator
import com.yandex.div.test.model.state
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.fail

class DivPatchApplyTest {

    private val resolver = ScopeTestVariables().resolver()
    private val errors = mutableListOf<Exception>()
    private val logger = EvaluationErrorLogger { errors += it }

    @AfterTest
    fun closeResolver() {
        resolver.close()
    }

    @Test
    fun `patch replaces div with several items`() {
        val untouched = separator(id = "untouched")
        val root = container("root", separator(id = "target"), untouched)

        val patched = applyPatch(
            root,
            change("target", listOf(separator(id = "new1"), separator(id = "new2"))),
        )

        val items = assertNotNull(assertIs<Div.Container>(patched).value.items)
        assertEquals(listOf("new1", "new2", "untouched"), items.map { it.value().id })
        assertSame(untouched, items[2])
    }

    @Test
    fun `patch with empty items removes div`() {
        val root = container("root", separator(id = "target"), separator(id = "kept"))

        val patched = applyPatch(root, change("target", emptyList()))

        assertEquals(
            listOf("kept"),
            assertNotNull(assertIs<Div.Container>(patched).value.items).map { it.value().id }
        )
    }

    @Test
    fun `only changed branch is copied`() {
        val unchangedBranch = container("unchanged", separator(id = "a"))
        val changedBranch = container("changed", separator(id = "target"))
        val root = container("root", unchangedBranch, changedBranch)
        val patchApply = DivPatchApply(
            patchMap(change("target", listOf(separator(id = "new")))),
            errorLogger = logger,
        )

        val patched = assertNotNull(patchApply.applyPatch(data(root).states, resolver))

        val items = assertNotNull((patched.single().div as Div.Container).value.items)
        assertSame(unchangedBranch, items[0])
        assertEquals(setOf(root.value, changedBranch.value), patchApply.copiedDivs.keys)
    }

    @Test
    fun `patch preserves absent items in unchanged containers`() {
        for (root in itemContainers(items = null)) {
            val patched = applyPatch(root, change("absent"))

            assertSame(root, patched, root::class.simpleName)
            assertNull(patched.items(), root::class.simpleName)
        }
    }

    @Test
    fun `transactional patch preserves item order across multiple changes`() {
        val kept = separator(id = "kept")
        val items = listOf(
            kept,
            separator(id = "expand"),
            separator(id = "remove"),
            separator(id = "replace"),
        )
        val first = separator(id = "first")
        val second = separator(id = "second")
        val last = separator(id = "last")

        for (root in itemContainers(items)) {
            val patched = applyPatch(
                root,
                change("replace", listOf(last)),
                change("remove"),
                change("expand", listOf(first, second)),
                mode = DivPatch.Mode.TRANSACTIONAL,
            )

            assertEquals(root::class, patched::class)
            assertEquals(listOf(kept, first, second, last), patched.items(), root::class.simpleName)
        }
    }

    @Test
    fun `transactional patch fails when some change is not applied`() {
        val target = separator(id = "target")
        val roots = itemContainers(listOf(target)) + listOf(
            state(states = listOf(state(target, stateId = "first"))),
            tabs(items = listOf(tabItem(target, title = "First"))),
        )
        val patch = patchMap(
            change("target", listOf(separator(id = "new"))),
            change("absent", emptyList()),
            mode = DivPatch.Mode.TRANSACTIONAL,
        )

        for (root in roots) {
            val patchApply = DivPatchApply(patch, errorLogger = logger)
            assertNull(patchApply.applyPatch(data(root).states, resolver), root::class.simpleName)
        }
    }

    @Test
    fun `one change replaces every occurrence of the same id in sibling branches`() {
        val root = container(
            "root",
            gallery(items = listOf(separator(id = "target"))),
            pager(items = listOf(separator(id = "target"))),
        )
        val replacement = separator(id = "new")

        val patched = applyPatch(
            root,
            change("target", listOf(replacement)),
            mode = DivPatch.Mode.TRANSACTIONAL,
        )

        val branches = assertNotNull(assertIs<Div.Container>(patched).value.items)
        assertEquals(listOf(replacement), assertIs<Div.Gallery>(branches[0]).value.items)
        assertEquals(listOf(replacement), assertIs<Div.Pager>(branches[1]).value.items)
    }

    @Test
    fun `partial patch applies available changes`() {
        for (root in itemContainers(listOf(separator(id = "target")))) {
            val patched = applyPatch(root, change("target"), change("absent"))

            assertEquals(emptyList(), patched.items(), root::class.simpleName)
        }
    }

    @Test
    fun `patch replaces and removes state divs`() {
        val root = state(
            states = listOf(
                state(separator(id = "replaced"), stateId = "first"),
                state(separator(id = "removed"), stateId = "second"),
                state(separator(id = "kept"), stateId = "third"),
            ),
        )

        val patched = applyPatch(
            root,
            change("replaced", listOf(separator(id = "new"))),
            change("removed", emptyList()),
            mode = DivPatch.Mode.TRANSACTIONAL,
        )

        val states = assertIs<Div.State>(patched).value.states
        assertEquals(listOf("first", "third"), states.map { it.stateId })
        assertEquals(listOf("new", "kept"), states.map { it.div?.value()?.id })
    }

    @Test
    fun `partial patch updates nested state content and skips multiple replacements`() {
        val kept = separator(id = "kept")
        val root = state(
            states = listOf(
                state(container("nested", separator(id = "target")), stateId = "first"),
                state(kept, stateId = "second"),
            ),
        )
        val replacement = separator(id = "new")

        val patched = applyPatch(
            root,
            change("target", listOf(replacement)),
            change("kept", listOf(separator(), separator())),
        )

        val states = assertIs<Div.State>(patched).value.states
        assertEquals(listOf(replacement), assertIs<Div.Container>(states[0].div).value.items)
        assertSame(kept, states[1].div)
    }

    @Test
    fun `transactional patch replaces tab content and preserves its title and action`() {
        val click = action(id = "click")
        val tab = tabItem(separator(id = "target"), title = "Title", titleClickAction = click)
        val root = tabs(items = listOf(tab))
        val replacement = separator(id = "new")

        val patched = applyPatch(
            root,
            change("target", listOf(replacement)),
            mode = DivPatch.Mode.TRANSACTIONAL,
        )

        val item = assertIs<Div.Tabs>(patched).value.items.single()
        assertSame(replacement, item.div)
        assertEquals("Title", item.title.rawValue)
        assertSame(click, item.titleClickAction)
    }

    @Test
    fun `partial patch reports invalid tab replacements and applies valid ones`() {
        val first = tabItem(separator(id = "remove"), title = "First")
        val second = tabItem(separator(id = "expand"), title = "Second")
        val third = tabItem(separator(id = "replace"), title = "Third")
        val root = tabs(items = listOf(first, second, third))
        val replacement = separator(id = "new")

        val patched = applyPatch(
            root,
            change("remove", emptyList()),
            change("expand", listOf(separator(), separator())),
            change("replace", listOf(replacement)),
            errorLogger = logger,
        )

        val items = assertIs<Div.Tabs>(patched).value.items
        assertEquals(listOf(first.div, second.div, replacement), items.map { it.div })
        assertEquals(
            listOf(
                "Cannot patch tab content 'remove'. Expected exactly one replacement div, got 0.",
                "Cannot patch tab content 'expand'. Expected exactly one replacement div, got 2.",
            ),
            errors.map { it.message },
        )
    }

    @Test
    fun `transformItem is applied to patch items`() {
        val root = container("root", separator(id = "target"))
        val patchApply = DivPatchApply(
            patchMap(change("target", listOf(separator(id = "new")))),
            transformItem = { container("wrapper", it) },
            errorLogger = logger,
        )

        val patched = assertNotNull(patchApply.applyPatch(data(root).states, resolver))

        assertEquals(
            listOf("wrapper"),
            assertNotNull((patched.single().div as Div.Container).value.items).map { it.value().id }
        )
    }

    @Test
    fun `removing root div fails`() {
        val patchApply = DivPatchApply(patchMap(change("root", emptyList())), errorLogger = logger)

        assertNull(patchApply.applyPatch(data(separator(id = "root")).states, resolver))
        assertEquals(
            listOf("Patch contains empty or invalid div for state '0'!"),
            errors.map { it.message }
        )
    }

    private fun applyPatch(
        root: Div,
        vararg changes: DivPatch.Change,
        mode: DivPatch.Mode = DivPatch.Mode.PARTIAL,
        errorLogger: EvaluationErrorLogger = EvaluationErrorLogger { fail(it.message) },
    ): Div {
        val result = DivPatchApply(patchMap(*changes, mode = mode), errorLogger = errorLogger)
            .applyPatch(data(root).states, resolver)
        return assertNotNull(result).single().div
    }
}

private fun patchMap(
    vararg changes: DivPatch.Change,
    mode: DivPatch.Mode = DivPatch.Mode.PARTIAL,
) = DivPatchMap(DivPatch(changes = changes.toList(), mode = constant(mode)))

private fun itemContainers(items: List<Div>?): List<Div> = listOf(
    container(items = items),
    grid(columnCount = constant(2L), items = items),
    gallery(items = items),
    pager(items = items),
    custom(type = "custom", items = items),
)

private fun Div.items(): List<Div>? = when (this) {
    is Div.Container -> value.items
    is Div.Grid -> value.items
    is Div.Gallery -> value.items
    is Div.Pager -> value.items
    is Div.Custom -> value.items
    else -> fail("Unexpected container: ${this::class.simpleName}")
}
