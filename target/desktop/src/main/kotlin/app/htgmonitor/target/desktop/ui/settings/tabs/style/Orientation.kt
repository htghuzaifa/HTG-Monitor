package app.htgmonitor.target.desktop.ui.settings.tabs.style

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.StyleCard
import app.htgmonitor.target.desktop.ui.components.section.CollapsibleSection

@Composable
internal fun Orientation(
    overlaySettings: OverlaySettings,
    onLayoutChange: (Boolean) -> Unit,
    onCompactChange: (Boolean) -> Unit,
) {
    CollapsibleSection(title = "ORIENTATION") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StyleCard(
                label = "Horizontal",
                isSelected = overlaySettings.isHorizontal && !overlaySettings.isCompact,
                modifier = Modifier.weight(1f).height(210.dp),
                onClick = { onLayoutChange(true) },
                content = {
                    Image(
                        painter = painterResource("icons/horizontal.png"),
                        contentDescription = "Horizontal image",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            )

            StyleCard(
                label = "Vertical",
                isSelected = !overlaySettings.isHorizontal && !overlaySettings.isCompact,
                modifier = Modifier.weight(1f).height(210.dp),
                onClick = { onLayoutChange(false) },
                content = {
                    Image(
                        painter = painterResource("icons/vertical.png"),
                        contentDescription = "Vertical image",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            )

            StyleCard(
                label = "Compact",
                isSelected = overlaySettings.isCompact,
                modifier = Modifier.weight(1f).height(210.dp),
                onClick = { onCompactChange(true) },
                content = {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 96.dp, height = 26.dp)
                                .background(
                                    LocalColorScheme.current.text.inverseSubtler.copy(alpha = 0.35f),
                                    RoundedCornerShape(8.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 18.dp, height = 8.dp)
                                        .background(
                                            LocalColorScheme.current.text.inverseSubtler,
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 14.dp, height = 8.dp)
                                        .background(
                                            LocalColorScheme.current.text.inverseSubtler.copy(alpha = 0.6f),
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 14.dp, height = 8.dp)
                                        .background(
                                            LocalColorScheme.current.text.inverseSubtler.copy(alpha = 0.6f),
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(width = 66.dp, height = 12.dp)
                                .background(
                                    LocalColorScheme.current.text.inverseSubtler.copy(alpha = 0.2f),
                                    RoundedCornerShape(4.dp)
                                )
                        )
                    }
                }
            )
        }
    }
}
