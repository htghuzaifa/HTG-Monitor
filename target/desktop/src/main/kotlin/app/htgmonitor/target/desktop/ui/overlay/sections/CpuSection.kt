package app.htgmonitor.target.desktop.ui.overlay.sections

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.common.hardwaremonitor.DetectedSensors
import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.CustomReadingProgress
import app.htgmonitor.target.desktop.ui.components.Pill
import app.htgmonitor.target.desktop.ui.components.ProgressLabel
import app.htgmonitor.target.desktop.ui.components.ProgressUnit
import java.util.*

@Composable
internal fun CpuSection(
    overlaySettings: OverlaySettings,
    data: HardwareMonitorData,
    detected: DetectedSensors,
) {
    val sensors = overlaySettings.sensors

    val showTemp = sensors.cpuTemp.isEnabled && detected.cpuTemp != null
    val showUsage = sensors.cpuUsage.isEnabled && detected.cpuUsage != null
    val showPower = sensors.cpuConsumption.isEnabled && detected.cpuPower != null

    if (showTemp || showUsage || showPower) {
        Pill(
            title = "CPU",
            isHorizontal = overlaySettings.isHorizontal,
        ) {
            if (showTemp) {
                CustomReadingProgress(
                    data = data,
                    readingId = detected.cpuTemp!!.Identifier,
                    progressType = overlaySettings.progressType,
                    progressUnit = "°C",
                    label = { "${it.toInt()}" },
                    boundaries = sensors.cpuTemp.boundaries,
                )
            }

            if (showUsage) {
                CustomReadingProgress(
                    data = data,
                    readingId = detected.cpuUsage!!.Identifier,
                    progressType = overlaySettings.progressType,
                    progressUnit = "%",
                    label = { String.format("%02d", it.toInt(), Locale.US) },
                    boundaries = sensors.cpuUsage.boundaries,
                )
            }

            if (showPower) {
                val value = detected.cpuPower!!.Value.coerceAtLeast(1f).toInt()
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.widthIn(min = 35.dp).padding(bottom = 2.dp)) {
                    ProgressLabel("$value")
                    ProgressUnit("W")
                }
            }
        }
    }
}
