package com.yandex.div.compose.utils

import com.yandex.div.model.Div

/** Stable across patches, including empty containers and elements using an item builder. */
internal val Div.canHaveChildren: Boolean
    get() = when (this) {
        is Div.Container, is Div.Custom, is Div.Gallery, is Div.Grid,
        is Div.Pager, is Div.State, is Div.Tabs -> true
        is Div.GifImage, is Div.Image, is Div.Indicator, is Div.Input,
        is Div.Select, is Div.Separator, is Div.Slider, is Div.Switch,
        is Div.Text, is Div.Video -> false
    }

internal fun Div.children(): List<Div> = when (this) {
    is Div.Container -> value.items.orEmpty()
    is Div.Custom -> value.items.orEmpty()
    is Div.Gallery -> value.items.orEmpty()
    is Div.Grid -> value.items.orEmpty()
    is Div.Pager -> value.items.orEmpty()
    is Div.State -> value.states.mapNotNull { it.div }
    is Div.Tabs -> value.items.map { it.div }
    is Div.GifImage, is Div.Image, is Div.Indicator, is Div.Input,
    is Div.Select, is Div.Separator, is Div.Slider, is Div.Switch,
    is Div.Text, is Div.Video -> emptyList()
}

/** Whether the children of this element are built by its `item_builder` instead of being its `items`. */
internal fun Div.hasItemBuilder(): Boolean = when (this) {
    is Div.Container -> value.itemBuilder != null
    is Div.Gallery -> value.itemBuilder != null
    is Div.Pager -> value.itemBuilder != null
    is Div.Custom, is Div.GifImage, is Div.Grid, is Div.Image, is Div.Indicator,
    is Div.Input, is Div.Select, is Div.Separator, is Div.Slider, is Div.State,
    is Div.Switch, is Div.Tabs, is Div.Text, is Div.Video -> false
}

/** Whether this element or one of its descendants has [id]; the items of an `item_builder` are not in the tree. */
internal fun Div.hasElement(id: String): Boolean = value().id == id || children().any { it.hasElement(id) }
