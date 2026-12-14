package com.yandex.div.compose.demo.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.Section
import com.yandex.div.compose.demo.ui.Screen

@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val settings = viewModel.settings
    Screen(Section.Settings.title, onBack = onBack) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Text("Theme", style = MaterialTheme.typography.titleLarge)
            ThemeItem(settings.theme, viewModel::setTheme)
            Text("Layout", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            ToggleItem("Right-to-left card", settings.rtl, viewModel::setRtl)
        }
    }
}

@Composable
private fun ThemeItem(selected: Theme, onSelect: (Theme) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Theme.entries.forEachIndexed { index, theme ->
            SegmentedButton(
                selected = theme == selected,
                onClick = { onSelect(theme) },
                shape = SegmentedButtonDefaults.itemShape(index, Theme.entries.size),
            ) {
                Text(theme.title)
            }
        }
    }
}

@Composable
private fun ToggleItem(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        // The switch shows the change, so the row is not highlighted.
        Modifier.fillMaxWidth().toggleable(
            value = checked,
            interactionSource = null,
            indication = null,
            role = Role.Switch,
            onValueChange = onChange,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}
