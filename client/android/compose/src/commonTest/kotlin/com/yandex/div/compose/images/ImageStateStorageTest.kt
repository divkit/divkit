package com.yandex.div.compose.images

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import coil3.request.ImageRequest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ImageStateStorageTest : ComposeTestBase() {
    private val data = text(text = "Image").value
    private val other = text(text = "Other").value
    private val storage = ImageStateStorage()
    private lateinit var image: ImageState
    private lateinit var otherImage: ImageState

    @Test
    fun `reset by stale owner keeps latest loaded state`() {
        val staleOwner = imageRequest("stale")
        val currentOwner = imageRequest("current")
        val state = ImageState()
        state.markLoaded(staleOwner)
        state.markLoaded(currentOwner)

        state.reset(staleOwner)

        assertTrue(state.isLoaded)
        state.reset(currentOwner)
        assertFalse(state.isLoaded)
    }

    @Test
    fun `loaded state matches current owner`() {
        val staleOwner = imageRequest("stale")
        val currentOwner = imageRequest("current")
        val state = ImageState()

        state.markLoaded(staleOwner)
        assertTrue(state.isLoaded(staleOwner))
        assertFalse(state.isLoaded(currentOwner))

        state.markLoaded(currentOwner)
        assertFalse(state.isLoaded(staleOwner))
        assertTrue(state.isLoaded(currentOwner))
    }

    @Test
    fun `only the remaining copy owns the loaded state for equal requests`() {
        val first = imageRequest()
        val second = first.newBuilder().build()
        val third = first.newBuilder().build()
        val state = ImageState()
        state.markLoaded(first)
        state.markLoaded(second)
        state.markLoaded(third)

        state.reset(second)
        state.reset(third)

        assertTrue(state.isLoaded(first))
        assertFalse(state.isLoaded(second))
        assertFalse(state.isLoaded(third))
    }

    @Test
    fun `loaded state is reactive`() = runComposeUiTest {
        val owner = imageRequest()
        val observations = observeImage { it.isLoaded }

        applyChangesSeparately({ image.markLoaded(owner) }, { image.reset(owner) })

        assertEquals(listOf(false, true, false), observations)
    }

    @Test
    fun `loading another image does not recompose the observed image`() = runComposeUiTest {
        val owner = imageRequest()
        val observations = observeImage { it.isLoaded(owner) }

        applyChangesSeparately(
            { otherImage.markLoaded(owner) },
            { otherImage.reset(owner) },
            { image.markLoaded(owner) },
            { image.reset(owner) },
            { image.markLoaded(owner) },
        )

        assertEquals(listOf(false, true, false, true), observations)
    }

    @Test
    fun `content changes recompose only the image that gained content`() = runComposeUiTest {
        val observations = observeImage { it.hasContent }

        applyChangesSeparately(otherImage::addContent)
        assertEquals(listOf(false), observations)

        applyChangesSeparately(image::addContent)
        assertEquals(listOf(false, true), observations)
    }

    @Test
    fun `content stays visible until the last copy is removed`() = runComposeUiTest {
        val observations = observeImage { it.hasContent }

        applyChangesSeparately(
            image::addContent,
            image::addContent,
            image::removeContent,
        )
        assertEquals(listOf(false, true), observations)

        applyChangesSeparately(
            image::removeContent,
            image::addContent,
        )

        assertEquals(listOf(false, true, false, true), observations)
    }

    @Test
    fun `new reader sees loaded image while another reader remains`() = runComposeUiTest {
        val showCopy = mutableStateOf(true)
        var copyLoaded = false
        setContent {
            val original = storage.rememberState(data)
            SideEffect { image = original }
            if (showCopy.value) {
                val loaded = storage.rememberState(data).isLoaded
                SideEffect { copyLoaded = loaded }
            }
        }

        applyChangesSeparately(
            { showCopy.value = false },
            {
                image.markLoaded(imageRequest())
                showCopy.value = true
            },
        )

        assertTrue(copyLoaded)
    }

    @Test
    fun `image starts unloaded after the last reader leaves`() = runComposeUiTest {
        val visible = mutableStateOf(true)
        setContent {
            if (visible.value) {
                val state = storage.rememberState(data)
                SideEffect { image = state }
            }
        }

        image.markLoaded(imageRequest())
        applyChangesSeparately({ visible.value = false }, { visible.value = true })

        assertFalse(image.isLoaded)
    }

    private fun imageRequest(name: String = "image") = ImageRequest.Builder(imageRequestTestContext())
        .data("https://divkit.tech/$name.png")
        .build()

    private fun ComposeUiTest.observeImage(read: (ImageState) -> Boolean): List<Boolean> {
        val observations = mutableListOf<Boolean>()
        setContent {
            val state = storage.rememberState(data)
            val otherState = storage.rememberState(other)
            val value = read(state)
            SideEffect {
                image = state
                otherImage = otherState
                observations.add(value)
            }
        }
        return observations
    }

    private fun ComposeUiTest.applyChangesSeparately(vararg changes: () -> Unit) {
        for (change in changes) {
            change()
            waitForIdle()
        }
    }
}
