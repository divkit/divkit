package com.yandex.div.compose.demo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The place of a DivKit card on a screen. The renderer and everything it needs are to be set up here:
 * the `compose` module has no renderer entry point in common code yet, so [description] of the card
 * is shown instead of the card.
 */
@Composable
internal fun DivKitView(description: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Text("The card is not rendered yet")
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
