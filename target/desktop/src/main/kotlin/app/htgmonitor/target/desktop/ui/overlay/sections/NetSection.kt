package app.htgmonitor.target.desktop.ui.overlay.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.htgmonitor.core.common.hardwaremonitor.DetectedSensors
import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.ColorTokens.Cyan
import app.htgmonitor.target.desktop.ui.ColorTokens.OffWhite
import app.htgmonitor.target.desktop.ui.ColorTokens.Purple
import app.htgmonitor.target.desktop.ui.components.Pill
import app.htgmonitor.target.desktop.ui.overlay.conditional

@Composable
internal fun NetSection(
    overlaySettings: OverlaySettings,
    data: HardwareMonitorData,
    detected: DetectedSensors,
) {
    val showDown = overlaySettings.sensors.downRate.isEnabled && detected.netDown != null
    val showUp = overlaySettings.sensors.upRate.isEnabled && detected.netUp != null

    if (showDown || showUp) {
        if (overlaySettings.isHorizontal) {
            Pill(
                title = "NET",
                isHorizontal = true,
            ) {
                if (showDown) {
                    val dlRate = detected.netDown!!.Value
                    Row(verticalAlignment = Alignment.Bottom) {
                        Icon(
                            painterResource("icons/arrow_down.svg"),
                            "",
                            tint = Cyan,
                            modifier = Modifier.padding(end = 4.dp, bottom = 3.dp).alpha(dlRate.coerceAtMost(1f))
                        )
                    }
                }

                if (showUp) {
                    val upRate = detected.netUp!!.Value
                    Row(verticalAlignment = Alignment.Bottom) {
                        Icon(
                            painterResource("icons/arrow_down.svg"),
                            "",
                            tint = Purple,
                            modifier = Modifier.padding(end = 4.dp, bottom = 3.dp).rotate(180f).alpha(upRate.coerceAtMost(1f))
                        )
                    }
                }

                if (overlaySettings.netGraph) {
                    NetGraph(data = data, isHorizontal = true, overlaySettings = overlaySettings, detected = detected)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .background(
                        Color.Black.copy(alpha = 0.3f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "NET",
                        fontSize = 10.sp,
                        color = OffWhite,
                        lineHeight = 0.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 1.sp
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showDown) {
                            val dlRate = detected.netDown!!.Value
                            Row(verticalAlignment = Alignment.Bottom) {
                                Icon(
                                    painterResource("icons/arrow_down.svg"),
                                    "",
                                    tint = Cyan,
                                    modifier = Modifier.padding(end = 4.dp, bottom = 3.dp).alpha(dlRate.coerceAtMost(1f))
                                )
                            }
                        }

                        if (showUp) {
                            val upRate = detected.netUp!!.Value
                            Row(verticalAlignment = Alignment.Bottom) {
                                Icon(
                                    painterResource("icons/arrow_down.svg"),
                                    "",
                                    tint = Purple,
                                    modifier = Modifier.padding(end = 4.dp, bottom = 3.dp).rotate(180f).alpha(upRate.coerceAtMost(1f))
                                )
                            }
                        }
                    }
                }

                if (overlaySettings.netGraph) {
                    NetGraph(data = data, isHorizontal = false, overlaySettings = overlaySettings, detected = detected)
                }
            }
        }
    }
}

@Composable
private fun NetGraph(
    data: HardwareMonitorData,
    isHorizontal: Boolean,
    overlaySettings: OverlaySettings,
    detected: DetectedSensors,
) {
    if (!overlaySettings.sensors.upRate.isEnabled && !overlaySettings.sensors.downRate.isEnabled) return

    val largestUp = remember { mutableFloatStateOf(0f) }
    val largestDown = remember { mutableFloatStateOf(0f) }
    val listSize = 30
    val upRatePoints = remember { mutableStateListOf<Float>() }
    val downRatePoints = remember { mutableStateListOf<Float>() }

    val upRatePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = Purple
            strokeWidth = 1f
            blendMode = BlendMode.DstAtop
        }
    }
    val downRatePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = Cyan
            strokeWidth = 1f
            blendMode = BlendMode.DstAtop
        }
    }

    LaunchedEffect(data) {
        val dlRate = detected.netDown?.Value ?: 0f
        val upRate = detected.netUp?.Value ?: 0f

        upRatePoints.add((upRate / largestUp.floatValue.coerceAtLeast(1f)).coerceIn(0f, 1f))
        downRatePoints.add((dlRate / largestDown.floatValue + .2f).coerceIn(0f, 1f))
        if (upRatePoints.size > listSize) upRatePoints.removeFirst()
        if (downRatePoints.size > listSize) downRatePoints.removeFirst()
        largestUp.floatValue = upRatePoints.max()
        largestDown.floatValue = downRatePoints.max() + .2f
    }

    Box(modifier = Modifier
        .conditional(
            predicate = isHorizontal,
            ifTrue = { width(100.dp) },
            ifFalse = { fillMaxWidth() },
        )
        .height(if (isHorizontal) 45.dp else 30.dp)
        .graphicsLayer { alpha = 0.99f }
        .drawWithContent {
            val colors = listOf(Color.Transparent, Color.Black, Color.Black, Color.Black, Color.Transparent)
            val upRateZip = upRatePoints.zipWithNext()
            val downRateZip = downRatePoints.zipWithNext()

            drawIntoCanvas { canvas ->
                if (overlaySettings.sensors.upRate.isEnabled && detected.netUp != null) {
                    drawLine(upRateZip, listSize, canvas, upRatePaint)
                }
                if (overlaySettings.sensors.downRate.isEnabled && detected.netDown != null) {
                    drawLine(downRateZip, listSize, canvas, downRatePaint)
                }
            }
            drawRect(brush = Brush.horizontalGradient(colors), blendMode = BlendMode.DstIn)
        })
}
