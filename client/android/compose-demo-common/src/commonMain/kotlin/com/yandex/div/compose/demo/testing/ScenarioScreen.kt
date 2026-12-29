package com.yandex.div.compose.demo.testing

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.demo.card.CardState
import com.yandex.div.compose.demo.resources.Res
import com.yandex.div.compose.demo.resources.close
import com.yandex.div.compose.demo.resources.metadata
import com.yandex.div.compose.demo.ui.DivKitView
import com.yandex.div.compose.demo.ui.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun ScenarioScreen(
    scenario: TestingScenario,
    rtl: Boolean,
    divContext: DivContext,
    loadCard: suspend (TestingScenario) -> CardState,
    onBack: () -> Unit,
) {
    var detailsShown by rememberSaveable { mutableStateOf(false) }
    val card by produceState<CardState>(CardState.Loading, scenario) { value = loadCard(scenario) }
    Screen(scenario.title, MaterialTheme.typography.titleLarge, onBack) {
        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            DivKitView(divContext, card, Modifier.fillMaxSize())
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
