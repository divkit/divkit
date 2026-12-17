package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil3.request.ImageRequest
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.model.DivBase
import dev.zacsweers.metro.Inject

/**
 * Shares state between the copies of an image and their extensions in one `DivView`.
 * Only the state of the observed image participates in snapshot reads.
 */
@DivViewScope
@Inject
internal class ImageStateStorage {
    private val states = mutableMapOf<DivBase, Entry>()

    fun acquire(data: DivBase): ImageState {
        val entry = states.getOrPut(data) { Entry() }
        entry.references++
        return entry.state
    }

    fun release(data: DivBase) {
        val entry = states.getValue(data)
        entry.references--
        if (entry.references == 0) {
            states.remove(data)
        }
    }

    private class Entry {
        val state = ImageState()
        var references = 0
    }
}

@Composable
internal fun ImageStateStorage.rememberState(data: DivBase): ImageState {
    return remember(data) { StateReference(this, data) }.state
}

private class StateReference(
    private val storage: ImageStateStorage,
    private val data: DivBase,
) : RememberObserver {
    // Reserve the entry before Compose forgets any previous copy in the same update.
    val state = storage.acquire(data)

    override fun onRemembered() = Unit

    override fun onForgotten() = storage.release(data)

    override fun onAbandoned() = storage.release(data)
}

internal class ImageState {
    private var loadedBy by mutableStateOf<ImageRequest?>(null, referentialEqualityPolicy())
    private var otherLoadedCopies: MutableList<ImageRequest>? = null
    private var contentCount = 0

    val appearanceAnimation by lazy(LazyThreadSafetyMode.NONE) { ImageAppearanceAnimation() }

    val isLoaded: Boolean get() = loadedBy != null

    var hasContent by mutableStateOf(false)
        private set

    fun isLoaded(owner: ImageRequest): Boolean {
        return loadedBy === owner
    }

    fun markLoaded(owner: ImageRequest) {
        val previous = loadedBy
        if (previous === owner) return
        if (previous != null) {
            // Copies can have equal Coil requests but leave composition independently.
            // If the last copy to load leaves first, reset() restores the previous request
            // so the remaining copy stays marked as loaded.
            val copies = otherLoadedCopies ?: mutableListOf<ImageRequest>().also {
                otherLoadedCopies = it
            }
            copies.removeAll { it === owner }
            copies.add(previous)
        }
        loadedBy = owner
    }

    fun reset(owner: ImageRequest) {
        if (loadedBy === owner) {
            loadedBy = otherLoadedCopies?.removeLastOrNull()
        } else {
            otherLoadedCopies?.removeAll { it === owner }
        }
    }

    // Multiple copies can be composed at once. Only the first and last affect visibility.
    fun addContent() {
        contentCount++
        if (contentCount == 1) {
            hasContent = true
        }
    }

    fun removeContent() {
        if (contentCount == 0) {
            return
        }
        contentCount--
        if (contentCount == 0) {
            hasContent = false
        }
    }
}
