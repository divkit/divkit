package com.yandex.div.compose.demo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.resources.Res
import com.yandex.div.compose.demo.resources.back
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun Screen(
    title: String,
    titleStyle: TextStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
        Column {
            Row(
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(HeaderSides)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onBack, Modifier.padding(start = 8.dp)) {
                        Icon(painterResource(Res.drawable.back), "Back")
                    }
                }
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 20.dp),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                    style = titleStyle,
                )
                actions()
            }
            Surface(Modifier.fillMaxSize(), shape = SheetShape) {
                Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(SheetSides)), content = content)
            }
        }
    }
}

private val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
private val HeaderSides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
private val SheetSides = WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
