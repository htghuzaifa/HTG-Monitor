package app.htgmonitor.target.desktop.ui.settings.tabs.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.htgmonitor.target.desktop.ui.components.CheckboxWithLabel
import app.htgmonitor.target.desktop.ui.components.section.CustomBodyCheckboxSection
import app.htgmonitor.target.desktop.ui.settings.CheckboxSectionOption
import app.htgmonitor.target.desktop.ui.settings.SectionType
import app.htgmonitor.target.desktop.ui.settings.SensorType

@Composable
internal fun NetworkStats(
    availableOptions: List<CheckboxSectionOption>,
    onSectionSwitchToggle: (SectionType, Boolean) -> Unit,
    onOptionsToggle: (CheckboxSectionOption) -> Unit,
) {
    CustomBodyCheckboxSection(
        title = "NETWORK",
        options = availableOptions.filterOptions(
            SensorType.DownRate,
            SensorType.UpRate,
            SensorType.NetGraph,
        ),
        onSwitchToggle = { onSectionSwitchToggle(SectionType.Network, it) },
        body = { options ->
            Column(modifier = Modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                options.forEach { option ->
                    CheckboxWithLabel(
                        label = option.name,
                        onCheckedChange = { onOptionsToggle(option.copy(isSelected = !option.isSelected)) },
                        checked = option.isSelected,
                    )
                }
            }
        }
    )
}
