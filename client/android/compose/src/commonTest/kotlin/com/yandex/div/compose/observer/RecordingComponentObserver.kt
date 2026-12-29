package com.yandex.div.compose.observer

import com.yandex.div.compose.observer.events.DivGalleryScrollEvent
import com.yandex.div.compose.observer.events.DivPagerPageChangedEvent
import com.yandex.div.compose.observer.events.DivTabChangedEvent
import com.yandex.div.compose.observer.events.DivTabTitlesScrolledEvent

internal class RecordingComponentObserver : DivComponentObserver {
    sealed interface Event

    data class SignificantScroll(val event: DivGalleryScrollEvent) : Event
    data class ScrollCompleted(val event: DivGalleryScrollEvent) : Event
    data class PageChanged(val event: DivPagerPageChangedEvent) : Event
    data class TabChanged(val event: DivTabChangedEvent) : Event
    data class TitlesScrolled(val event: DivTabTitlesScrolledEvent) : Event

    private val _events = mutableListOf<Event>()
    val events: List<Event> = _events

    val completedScrolls: List<DivGalleryScrollEvent>
        get() = events.filterIsInstance<ScrollCompleted>().map { it.event }

    override fun onGallerySignificantScroll(event: DivGalleryScrollEvent) {
        _events.add(SignificantScroll(event))
    }

    override fun onGalleryScrollCompleted(event: DivGalleryScrollEvent) {
        _events.add(ScrollCompleted(event))
    }

    override fun onPagerPageChanged(event: DivPagerPageChangedEvent) {
        _events.add(PageChanged(event))
    }

    override fun onTabChanged(event: DivTabChangedEvent) {
        _events.add(TabChanged(event))
    }

    override fun onTabTitlesScrolled(event: DivTabTitlesScrolledEvent) {
        _events.add(TitlesScrolled(event))
    }

    fun reset() {
        _events.clear()
    }
}
