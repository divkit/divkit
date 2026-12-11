package com.yandex.div.compose.demo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.regression.RegressionSection
import com.yandex.div.compose.demo.ui.DemoTheme
import com.yandex.div.compose.demo.ui.ListItem
import com.yandex.div.compose.demo.ui.Screen
import com.yandex.div.compose.demo.ui.ScreenTransition

@Composable
fun MainView(modifier: Modifier = Modifier) {
    var opened by rememberSaveable { mutableStateOf<Section?>(null) }
    val close = { opened = null }

    DemoTheme {
        // Outside the transition: a section that is being closed must not take the next back action.
        if (opened != null) BackHandler(close)
        ScreenTransition(opened, modifier.fillMaxSize()) { section ->
            when (section) {
                null -> MenuScreen(onOpen = { opened = it })
                Section.Regression -> RegressionSection(onClose = close)
            }
        }
    }
}

@Composable
private fun MenuScreen(onOpen: (Section) -> Unit) {
    Screen("DivKit") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
            Section.entries.forEach { section -> ListItem(section.title) { onOpen(section) } }
        }
    }
}
