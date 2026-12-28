package app.htgmonitor.target.desktop.ui.settings.tabs.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.common.hardwaremonitor.DetectedSensors
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.CheckboxWithLabel
import app.htgmonitor.target.desktop.ui.components.SensorBoundaryInput
import app.htgmonitor.target.desktop.ui.components.section.CustomBodyCheckboxSection
import app.htgmonitor.target.desktop.ui.settings.CheckboxSectionOption
import app.htgmonitor.target.desktop.ui.settings.SectionType
import app.htgmonitor.target.desktop.ui.settings.SensorType

@Composable
internal fun CpuStats(
    availableOptions: List<CheckboxSectionOption>,
    detectedSensors: DetectedSensors?,
    onSectionSwitchToggle: (SectionType, Boolean) -> Unit,
    onOptionsToggle: (CheckboxSectionOption) -> Unit,
    onBoundaryChange: (SensorType, OverlaySettings.Sensor.GraphSensor.Boundaries) -> Unit,
    getSensor: (SensorType) -> OverlaySettings.Sensor,
) {
    CustomBodyCheckboxSection(
        title = "CPU",
        options = availableOptions.filterOptions(SensorType.CpuUsage, SensorType.CpuTemp, SensorType.CpuConsumption),
        onSwitchToggle = { onSectionSwitchToggle(SectionType.Cpu, it) },
        body = { options ->
            Column(modifier = Modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                options.forEach { option ->
                    val detected = when (option.type) {
                        SensorType.CpuTemp -> detectedSensors?.cpuTemp != null
                        SensorType.CpuUsage -> detectedSensors?.cpuUsage != null
                        SensorType.CpuConsumption -> detectedSensors?.cpuPower != null
                        else -> true
                    }

                    Column(horizontalAlignment = Alignment.Start) {
                        CheckboxWithLabel(
                            label = option.name,
                            onCheckedChange = { onOptionsToggle(option.copy(isSelected = !option.isSelected)) },
                            checked = option.isSelected,
                        )

                        if (option.isSelected) {
                            when {
                                // hardware data not flowing yet - stay quiet
                                detectedSensors == null -> Unit
                                detected -> SensorBoundaryInput(
                                    sensor = getSensor(option.type),
                                    sensorType = option.type,
                                    onBoundaryChange = onBoundaryChange,
                                )
                                else -> NotDetectedLabel()
                            }
                        }
                    }
                }
            }
        }
    )
}
