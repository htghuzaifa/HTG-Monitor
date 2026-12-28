package app.htgmonitor.target.desktop.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.htgmonitor.core.common.hardwaremonitor.DetectedSensors
import app.htgmonitor.core.common.hardwaremonitor.FPS1Low
import app.htgmonitor.core.common.hardwaremonitor.FPSAverage
import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.core.common.hardwaremonitor.selectedGpus
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.target.desktop.model.OverlaySettings

/**
 * Minimal one-line layout: average FPS, optional 1% low and the GPU/CPU
 * temperatures. Intended for corner placement with a tiny screen footprint.
 */
@Composable
internal fun CompactOverlay(
    data: HardwareMonitorData,
    overlaySettings: OverlaySettings,
    detected: DetectedSensors,
) {
    val gpus = detected.selectedGpus(overlaySettings.selectedGpuIdentifier)

    Row(
        modifier = Modifier
            .padding(16.dp)
            .background(Color.Black.copy(alpha = 0.36f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (overlaySettings.sensors.framerate.isEnabled) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${data.FPSAverage}",
                    color = Color.White,
                    fontSize = 14.sp,
                    lineHeight = 0.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (overlaySettings.sensors.framerate.onePercentLow && data.FPS1Low > 0) {
                    Text(
                        text = " 1% ${data.FPS1Low}",
                        color = LocalColorScheme.current.text.inverseSubtler,
                        fontSize = 9.sp,
                        lineHeight = 0.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 1.dp),
                    )
                }
            }
        }

        gpus.forEachIndexed { index, gpu ->
            val temp = gpu.temp
            if (overlaySettings.sensors.gpuTemp.isEnabled && temp != null) {
                CompactReading(
                    label = if (index == 0) "GPU" else "GPU${index + 1}",
                    temperature = temp.Value,
                )
            }
        }

        val cpuTemp = detected.cpuTemp
        if (overlaySettings.sensors.cpuTemp.isEnabled && cpuTemp != null) {
            CompactReading(
                label = "CPU",
                temperature = cpuTemp.Value,
            )
        }
    }
}

@Composable
private fun CompactReading(label: String, temperature: Float) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = label,
            color = LocalColorScheme.current.text.inverseSubtler,
            fontSize = 9.sp,
            lineHeight = 0.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(end = 3.dp, bottom = 1.dp),
        )
        Text(
            text = "${temperature.toInt()}",
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 0.sp,
            fontWeight = FontWeight.Normal,
        )
    }
}
