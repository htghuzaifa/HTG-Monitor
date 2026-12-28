package app.htgmonitor.target.desktop.ui.settings.tabs.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.common.hardwaremonitor.DetectedSensors
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.KeyboardShortcutInfoLabel
import app.htgmonitor.target.desktop.ui.settings.CheckboxSectionOption
import app.htgmonitor.target.desktop.ui.settings.SectionType
import app.htgmonitor.target.desktop.ui.settings.SensorType

internal fun List<CheckboxSectionOption>.filterOptions(vararg optionType: SensorType) =
    this.filter { source -> optionType.any { it == source.type } }

@Composable
fun StatsUi(
    overlaySettings: OverlaySettings,
    onOptionsToggle: (CheckboxSectionOption) -> Unit,
    onSectionSwitchToggle: (SectionType, Boolean) -> Unit,
    onGpuSourceSelect: (String) -> Unit,
    onFpsApplicationSelect: (String) -> Unit,
    onOnePercentLowToggle: (Boolean) -> Unit,
    getDetectedSensors: () -> DetectedSensors?,
    getPresentMonApps: () -> List<String>,
    onBoundaryChange: (SensorType, OverlaySettings.Sensor.GraphSensor.Boundaries) -> Unit,
    getSensor: (SensorType) -> OverlaySettings.Sensor,
) = Column(
    modifier = Modifier.padding(bottom = 8.dp, top = 20.dp).verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(16.dp)
) {
    val availableOptions = remember(overlaySettings) { checkboxSectionOptions(overlaySettings) }
    val detectedSensors = getDetectedSensors()

    KeyboardShortcutInfoLabel()

    FpsStats(
        availableOptions = availableOptions,
        onePercentLowEnabled = overlaySettings.sensors.framerate.onePercentLow,
        onOnePercentLowToggle = onOnePercentLowToggle,
        onSectionSwitchToggle = onSectionSwitchToggle,
        onOptionsToggle = onOptionsToggle,
        onFpsApplicationSelect = onFpsApplicationSelect,
        getPresentMonApps = getPresentMonApps,
    )

    GpuStats(
        availableOptions = availableOptions,
        overlaySettings = overlaySettings,
        detectedSensors = detectedSensors,
        onSectionSwitchToggle = onSectionSwitchToggle,
        onOptionsToggle = onOptionsToggle,
        onGpuSourceSelect = onGpuSourceSelect,
        onBoundaryChange = onBoundaryChange,
        getSensor = getSensor,
    )

    CpuStats(
        availableOptions = availableOptions,
        detectedSensors = detectedSensors,
        onSectionSwitchToggle = onSectionSwitchToggle,
        onOptionsToggle = onOptionsToggle,
        onBoundaryChange = onBoundaryChange,
        getSensor = getSensor,
    )

    RamStats(
        availableOptions = availableOptions,
        onSectionSwitchToggle = onSectionSwitchToggle,
        onOptionsToggle = onOptionsToggle,
    )

    NetworkStats(
        availableOptions = availableOptions,
        onSectionSwitchToggle = onSectionSwitchToggle,
        onOptionsToggle = onOptionsToggle,
    )

    Text(
        text = "May your frames be high, and temps be low.",
        color = LocalColorScheme.current.text.disabled,
        style = LocalTypography.current.labelSMedium,
        textAlign = TextAlign.Right,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun checkboxSectionOptions(overlaySettings: OverlaySettings) = listOf(
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.framerate.isEnabled,
        name = "Frame count",
        type = SensorType.Framerate,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.frametime.isEnabled,
        name = "Frame time graph",
        type = SensorType.Frametime,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.cpuTemp.isEnabled,
        name = "CPU temperature",
        type = SensorType.CpuTemp,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.cpuUsage.isEnabled,
        name = "CPU usage",
        type = SensorType.CpuUsage,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.cpuConsumption.isEnabled,
        name = "CPU consumption",
        type = SensorType.CpuConsumption,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.gpuTemp.isEnabled,
        name = "GPU temperature",
        type = SensorType.GpuTemp,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.gpuUsage.isEnabled,
        name = "GPU usage",
        type = SensorType.GpuUsage,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.vramUsage.isEnabled,
        name = "VRAM usage",
        type = SensorType.VramUsage,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.gpuConsumption.isEnabled,
        name = "GPU consumption",
        type = SensorType.GpuConsumption,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.ramUsage.isEnabled,
        name = "RAM usage",
        type = SensorType.RamUsage,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.downRate.isEnabled,
        name = "Receive speed",
        type = SensorType.DownRate,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.sensors.upRate.isEnabled,
        name = "Send speed",
        type = SensorType.UpRate,
    ),
    CheckboxSectionOption(
        isSelected = overlaySettings.netGraph,
        name = "Network graph",
        type = SensorType.NetGraph,
    ),
)
