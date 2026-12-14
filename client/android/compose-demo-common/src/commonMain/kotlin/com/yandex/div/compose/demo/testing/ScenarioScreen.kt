package com.yandex.div.compose.demo.testing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.resources.Res
import com.yandex.div.compose.demo.resources.close
import com.yandex.div.compose.demo.resources.metadata
import com.yandex.div.compose.demo.ui.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun ScenarioScreen(scenario: TestingScenario, rtl: Boolean, onBack: () -> Unit) {
    var detailsShown by rememberSaveable { mutableStateOf(false) }
    Screen(scenario.title, MaterialTheme.typography.titleLarge, onBack) {
        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            Box(Modifier.fillMaxSize()) { CardPlaceholder(scenario) }
        }
        FloatingActionButton(
            onClick = { detailsShown = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            shape = CircleShape,
            contentColor = Color.White,
        ) {
            Icon(painterResource(Res.drawable.metadata), "Scenario")
        }
    }
    if (detailsShown) Details(scenario, onClose = { detailsShown = false })
}

// The card needs a renderer entry point in common code, which the `compose` module does not have yet.
@Composable
private fun BoxScope.CardPlaceholder(scenario: TestingScenario) {
    Column(Modifier.align(Alignment.TopStart).padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Text("The card is not rendered yet")
        Text(scenario.file, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Details(scenario: TestingScenario, onClose: () -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState, dragHandle = null) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() } },
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(painterResource(Res.drawable.close), "Close")
            }
            Text("Steps:")
            scenario.steps.forEach { Text("• $it") }
            Text("Expected result:", Modifier.padding(top = 8.dp))
            scenario.expectedResults.forEach { Text("• $it") }
        }
    }
}
