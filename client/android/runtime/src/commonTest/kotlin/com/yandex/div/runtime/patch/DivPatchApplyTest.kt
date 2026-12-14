package com.yandex.div.runtime.patch

import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.model.DivState
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.ScopeTestVariables
import com.yandex.div.test.model.container
import com.yandex.div.test.model.separator
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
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
            "target" to listOf(
                separator(id = "new1"),
                separator(id = "new2")
            ),
        )

        val items = assertNotNull((patched.single().div as Div.Container).value.items)
        assertEquals(listOf("new1", "new2", "untouched"), items.map { it.value().id })
        assertSame(untouched, items[2])
    }

    @Test
    fun `patch with empty items removes div`() {
        val root = container("root", separator(id = "target"), separator(id = "kept"))

        val patched = applyPatch(root, "target" to emptyList())

        assertEquals(
            listOf("kept"),
            assertNotNull((patched.single().div as Div.Container).value.items).map { it.value().id }
        )
    }

    @Test
    fun `only changed branch is copied`() {
        val unchangedBranch = container("unchanged", separator(id = "a"))
        val changedBranch = container("changed", separator(id = "target"))
        val root = container("root", unchangedBranch, changedBranch)
        val patchApply =
            DivPatchApply(patchMap("target" to listOf(separator(id = "new"))), errorLogger = logger)

        val patched = assertNotNull(patchApply.applyPatch(states(root), resolver))

        val items = assertNotNull((patched.single().div as Div.Container).value.items)
        assertSame(unchangedBranch, items[0])
        assertEquals(setOf(root.value, changedBranch.value), patchApply.copiedDivs.keys)
    }

    @Test
    fun `container without items stays without items`() {
        val root = container(id = "root", items = null)

        val patched = applyPatch(root, "absent" to emptyList())

        assertSame(root, patched.single().div)
        assertNull((patched.single().div as Div.Container).value.items)
    }

    @Test
    fun `transactional patch fails when some change is not applied`() {
        val root = container("root", separator(id = "target"))
        val patchApply = DivPatchApply(
            patchMap(
                "target" to emptyList(),
                "absent" to emptyList(),
                mode = DivPatch.Mode.TRANSACTIONAL
            ),
            errorLogger = logger,
        )

        assertNull(patchApply.applyPatch(states(root), resolver))
    }

    @Test
    fun `partial patch applies available changes`() {
        val root = container("root", separator(id = "target"))

        val patched = applyPatch(root, "target" to emptyList(), "absent" to emptyList())

        assertTrue(assertNotNull((patched.single().div as Div.Container).value.items).isEmpty())
    }

    @Test
    fun `patch replaces and removes state divs`() {
        val root = Div.State(
            DivState(
                id = "root",
                states = listOf(
                    DivState.State(div = separator(id = "replaced"), stateId = "first"),
                    DivState.State(div = separator(id = "removed"), stateId = "second"),
                    DivState.State(div = separator(id = "kept"), stateId = "third"),
                ),
            )
        )

        val patched =
            applyPatch(root, "replaced" to listOf(separator(id = "new")), "removed" to emptyList())

        val states = assertIs<Div.State>(patched.single().div).value.states
        assertEquals(listOf("first", "third"), states.map { it.stateId })
        assertEquals(listOf("new", "kept"), states.map { it.div?.value()?.id })
    }

    @Test
    fun `transformItem is applied to patch items`() {
        val root = container("root", separator(id = "target"))
        val patchApply = DivPatchApply(
            patchMap("target" to listOf(separator(id = "new"))),
            transformItem = { container("wrapper", it) },
            errorLogger = logger,
        )

        val patched = assertNotNull(patchApply.applyPatch(states(root), resolver))

        assertEquals(
            listOf("wrapper"),
            assertNotNull((patched.single().div as Div.Container).value.items).map { it.value().id }
        )
    }

    @Test
    fun `removing root div fails`() {
        val patchApply = DivPatchApply(patchMap("root" to emptyList()), errorLogger = logger)

        assertNull(patchApply.applyPatch(states(separator(id = "root")), resolver))
        assertEquals(
            listOf("Patch contains empty or invalid div for state '0'!"),
            errors.map { it.message }
        )
    }

    private fun applyPatch(
        root: Div,
        vararg changes: Pair<String, List<Div>>
    ): List<DivData.State> {
        val failFastLogger = EvaluationErrorLogger { fail(it.message) }
        val result = DivPatchApply(patchMap(*changes), errorLogger = failFastLogger)
            .applyPatch(states(root), resolver)
        return assertNotNull(result)
    }
}

private fun patchMap(
    vararg changes: Pair<String, List<Div>>,
    mode: DivPatch.Mode = DivPatch.Mode.PARTIAL,
) = DivPatchMap(
    DivPatch(
        changes = changes.map { (id, items) -> DivPatch.Change(id = id, items = items) },
        mode = Expression.constant(mode),
    )
)

private fun states(div: Div) = listOf(DivData.State(div = div, stateId = 0))
