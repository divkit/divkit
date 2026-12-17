package com.yandex.div.compose.views.tabs

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import coil3.compose.rememberAsyncImagePainter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.compose.images.rememberImageRequest
import com.yandex.div.compose.utils.observeInsets
import com.yandex.div.compose.utils.observedValue
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.model.DivTabs

@Composable
internal fun TabTitleItem(
    modifier: Modifier = Modifier,
    index: Int,
    item: DivTabs.Item,
    isSelected: Boolean,
    appearance: TabTitleAppearance,
    onClick: () -> Unit,
) {
    val (style, titleDelimiter, itemSpacing) = appearance
    val titleClickAction = item.titleClickAction
    val localComponent = LocalComponent.current
    val onTitleClick: () -> Unit = {
        if (isSelected && titleClickAction != null) {
            localComponent.handleActions(listOf(titleClickAction), DivActionSource.TAP)
        }
        onClick()
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index > 0 && titleDelimiter != null) {
            TabTitleDelimiter(titleDelimiter)
        }
        Box(
            modifier = Modifier
                .clickable(interactionSource = null, indication = null, onClick = onTitleClick)
                .padding(style.paddings.observeInsets()),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(text = item.title.observedValue(), style = style.observeTextStyle(isSelected))
        }
    }
}

@Composable
private fun TabTitleDelimiter(delimiter: DivTabs.TabTitleDelimiter) {
    val component = LocalComponent.current
    val painter = rememberAsyncImagePainter(
        model = rememberImageRequest(
            ImageRequestParams(data = delimiter.imageUrl.observedValue().toAndroidUri())
        ),
        imageLoader = component.imageLoader,
        onState = component.debugConfiguration.imagePainterStateListener
    )
    Image(
        modifier = Modifier.size(
            width = delimiter.width.observedValue(),
            height = delimiter.height.observedValue()
        ),
        painter = painter,
        contentDescription = null,
    )
}
