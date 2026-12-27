package app.htgmonitor.target.desktop.ui.settings.tabs.style

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Slider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.section.CollapsibleSection
import kotlin.math.roundToInt

@Composable
internal fun FontScale(
    overlaySettings: OverlaySettings,
    onFontScaleChange: (Float) -> Unit,
) {
    CollapsibleSection(title = "TEXT SIZE") {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Overlay text",
                    color = LocalColorScheme.current.text.inverseSubtler,
                    style = LocalTypography.current.labelSMedium,
                )
                Text(
                    text = "${(overlaySettings.fontScale * 100).roundToInt()}%",
                    color = LocalColorScheme.current.text.inverseSubtler,
                    style = LocalTypography.current.labelSMedium,
                )
            }

            Slider(
                value = overlaySettings.fontScale,
                onValueChange = onFontScaleChange,
                valueRange = 0.8f..1.4f,
                steps = 11,
            )
        }
    }
}
