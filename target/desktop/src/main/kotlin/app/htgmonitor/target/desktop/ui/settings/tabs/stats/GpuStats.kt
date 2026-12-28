package app.htgmonitor.target.desktop.ui.settings.tabs.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.common.hardwaremonitor.ALL_GPUS
import app.htgmonitor.core.common.hardwaremonitor.DetectedSensors
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.CheckboxWithLabel
import app.htgmonitor.target.desktop.ui.components.SensorBoundaryInput
import app.htgmonitor.target.desktop.ui.components.dropdown.DropdownMenu
import app.htgmonitor.target.desktop.ui.components.section.CustomBodyCheckboxSection
import app.htgmonitor.target.desktop.ui.settings.CheckboxSectionOption
import app.htgmonitor.target.desktop.ui.settings.SectionType
import app.htgmonitor.target.desktop.ui.settings.SensorType

@Composable
internal fun GpuStats(
    availableOptions: List<CheckboxSectionOption>,
    overlaySettings: OverlaySettings,
    detectedSensors: DetectedSensors?,
    onSectionSwitchToggle: (SectionType, Boolean) -> Unit,
    onOptionsToggle: (CheckboxSectionOption) -> Unit,
    onGpuSourceSelect: (String) -> Unit,
    onBoundaryChange: (SensorType, OverlaySettings.Sensor.GraphSensor.Boundaries) -> Unit,
    getSensor: (SensorType) -> OverlaySettings.Sensor,
) {
    CustomBodyCheckboxSection(
        title = "GPU",
        options = availableOptions.filterOptions(
            SensorType.GpuUsage,
            SensorType.GpuTemp,
            SensorType.VramUsage,
            SensorType.GpuConsumption,
        ),
        onSwitchToggle = { onSectionSwitchToggle(SectionType.Gpu, it) },
        body = { options ->
            Column(modifier = Modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val gpus = detectedSensors?.gpus.orEmpty()

                // The only hardware choice users get: which GPU to show when
                // the machine has more than one (e.g. integrated + dedicated).
                if (gpus.size > 1) {
                    val gpuOptions = buildList {
                        add("Auto (recommended)")
                        gpus.forEach { add(it.hardware.Name) }
                        add("Show both")
                    }

                    val selectedIndex = when (overlaySettings.selectedGpuIdentifier) {
                        ALL_GPUS -> gpuOptions.lastIndex
                        "" -> 0
                        else -> {
                            val index = 1 + gpus.indexOfFirst { it.hardware.Identifier == overlaySettings.selectedGpuIdentifier }
                            if (index > 0) index else 0
                        }
                    }

                    DropdownMenu(
                        label = "GPU source:",
                        disclaimer = "Auto picks your main graphics card.",
                        options = gpuOptions,
                        selectedIndex = selectedIndex,
                        onValueChanged = { index ->
                            onGpuSourceSelect(
                                when (index) {
                                    0 -> ""
                                    gpuOptions.lastIndex -> ALL_GPUS
                                    else -> gpus[index - 1].hardware.Identifier
                                }
                            )
                        },
                    )
                }

                options.forEach { option ->
                    val gpu = detectedSensors?.primaryGpu
                    val detected = when (option.type) {
                        SensorType.GpuTemp -> gpu?.temp != null
                        SensorType.GpuUsage -> gpu?.usage != null
                        SensorType.VramUsage -> gpu?.vramUsed != null || gpu?.vramUsage != null
                        SensorType.GpuConsumption -> gpu?.power != null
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

@Composable
internal fun NotDetectedLabel() {
    Text(
        text = "Not detected on this PC",
        style = LocalTypography.current.labelSMedium,
        color = LocalColorScheme.current.text.disabled,
        modifier = Modifier.padding(start = 32.dp)
    )
}
