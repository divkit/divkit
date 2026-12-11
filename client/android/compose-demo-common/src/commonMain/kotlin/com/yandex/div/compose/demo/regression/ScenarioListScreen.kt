package com.yandex.div.compose.demo.regression

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.Section
import com.yandex.div.compose.demo.ui.ListItem
import com.yandex.div.compose.demo.ui.Screen

@Composable
internal fun ScenarioListScreen(
    scenarios: List<RegressionScenario>,
    query: String,
    onQueryChange: (String) -> Unit,
    listState: LazyListState,
    onOpen: (RegressionScenario) -> Unit,
    onBack: () -> Unit,
) {
    val shown = remember(scenarios, query) {
        scenarios.filter { it.title.contains(query.trim(), ignoreCase = true) }
    }
    Screen(Section.Regression.title, onBack = onBack) {
        Column {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 15.dp, end = 20.dp),
                placeholder = { Text("Scenario name..") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
            )
            LazyColumn(Modifier.fillMaxSize(), listState) {
                items(shown) { scenario -> ListItem(scenario.title) { onOpen(scenario) } }
            }
        }
    }
}
