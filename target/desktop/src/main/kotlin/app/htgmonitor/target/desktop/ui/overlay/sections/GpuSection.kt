package app.htgmonitor.target.desktop.ui.overlay.sections

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.common.hardwaremonitor.DetectedGpu
import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.CustomReadingProgress
import app.htgmonitor.target.desktop.ui.components.Pill
import app.htgmonitor.target.desktop.ui.components.Progress
import app.htgmonitor.target.desktop.ui.components.ProgressLabel
import app.htgmonitor.target.desktop.ui.components.ProgressUnit
import java.util.*

@Composable
internal fun GpuSection(
    overlaySettings: OverlaySettings,
    data: HardwareMonitorData,
    gpu: DetectedGpu,
    title: String = "GPU",
) {
    val sensors = overlaySettings.sensors

    val showTemp = sensors.gpuTemp.isEnabled && gpu.temp != null
    val showUsage = sensors.gpuUsage.isEnabled && gpu.usage != null
    val vramPercent = gpu.vramPercent()
    val showVram = sensors.vramUsage.isEnabled && gpu.vramUsed != null && vramPercent != null
    val showPower = sensors.gpuConsumption.isEnabled && gpu.power != null

    if (showTemp || showUsage || showVram || showPower) {
        Pill(
            title = title,
            isHorizontal = overlaySettings.isHorizontal,
        ) {
            if (showTemp) {
                CustomReadingProgress(
                    data = data,
                    readingId = gpu.temp!!.Identifier,
                    progressType = overlaySettings.progressType,
                    progressUnit = "°C",
                    label = { "${it.toInt()}" },
                    boundaries = sensors.gpuTemp.boundaries,
                )
            }

            if (showUsage) {
                CustomReadingProgress(
                    data = data,
                    readingId = gpu.usage!!.Identifier,
                    progressType = overlaySettings.progressType,
                    progressUnit = "%",
                    label = { String.format("%02d", it.toInt(), Locale.US) },
                    boundaries = sensors.gpuUsage.boundaries,
                )
            }

            if (showVram) {
                val usedMb = gpu.vramUsed!!.Value.coerceAtLeast(0f)

                Progress(
                    value = (vramPercent ?: 0f) / 100f,
                    label = String.format("%02.1f", usedMb / 1000, Locale.US),
                    unit = "GB",
                    progressType = overlaySettings.progressType,
                    boundaries = sensors.vramUsage.boundaries,
                )
            }

            if (showPower) {
                val value = gpu.power!!.Value.coerceAtLeast(1f).toInt()
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.widthIn(min = 35.dp).padding(bottom = 2.dp)) {
                    ProgressLabel("$value")
                    ProgressUnit("W")
                }
            }
        }
    }
}
