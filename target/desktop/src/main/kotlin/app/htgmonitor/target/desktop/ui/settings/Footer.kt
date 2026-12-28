package app.htgmonitor.target.desktop.ui.settings

import ClearButton
import FilledButton
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography
import app.htgmonitor.updater.AutoUpdater
import app.htgmonitor.updater.Links
import app.htgmonitor.updater.UpdateState
import app.htgmonitor.updater.installedVersion

/** Links and the update control at the bottom of the Settings tab. */
@Composable
fun FooterUi(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkCard(label = "GitHub repository", icon = "icons/github.png", modifier = Modifier.weight(1f)) {
                uriHandler.openUri(Links.GITHUB)
            }
            LinkCard(label = "Releases", modifier = Modifier.weight(1f)) {
                uriHandler.openUri(Links.RELEASES)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkCard(label = "Website", modifier = Modifier.weight(1f)) {
                uriHandler.openUri(Links.WEBSITE)
            }
            UpdateCard(modifier = Modifier.weight(1f))
        }

        Text(
            text = "Based on CleanMeter by Danilo Lemes · Version ${installedVersion() ?: "dev"}",
            style = LocalTypography.current.labelS.copy(color = LocalColorScheme.current.text.disabled),
        )
    }
}

@Composable
private fun LinkCard(label: String, modifier: Modifier = Modifier, icon: String? = null, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(Color.Transparent, RoundedCornerShape(12.dp))
            .border(1.dp, LocalColorScheme.current.border.bold, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon?.let { Image(painterResource(it), "", modifier = Modifier.size(32.dp)) }
            Text(
                text = label,
                color = LocalColorScheme.current.text.heading,
                style = LocalTypography.current.labelLMedium,
            )
        }
        Image(Icons.Rounded.ChevronRight, "")
    }
}

/** Shows the update state and offers the next step: check, download, or install and restart. */
@Composable
private fun UpdateCard(modifier: Modifier = Modifier) {
    val state by AutoUpdater.state.collectAsState()
    val current = state
    val installed = installedVersion()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Transparent, RoundedCornerShape(12.dp))
            .border(1.dp, LocalColorScheme.current.border.bold, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = when (current) {
                UpdateState.Checking -> "Checking for updates..."
                is UpdateState.Available -> "Version ${current.version} is available"
                is UpdateState.Downloading -> "Downloading version ${current.version}"
                is UpdateState.Downloaded -> "Version ${current.version} is ready to install"
                is UpdateState.Failed -> "Couldn't update"
                UpdateState.UpToDate -> "You are up to date"
            },
            color = LocalColorScheme.current.text.heading,
            style = LocalTypography.current.labelLMedium,
        )
        Text(
            text = when (current) {
                UpdateState.Checking -> "Looking for the newest release on GitHub"
                is UpdateState.Available -> "Version $installed is installed"
                is UpdateState.Downloading -> if (current.progress > 0f) "${(current.progress * 100).toInt()}% downloaded" else "Connecting..."
                is UpdateState.Downloaded -> "HTG Monitor restarts to install it"
                is UpdateState.Failed -> current.message
                UpdateState.UpToDate -> "Version $installed"
            },
            color = LocalColorScheme.current.text.disabled,
            style = LocalTypography.current.labelS,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (current) {
                UpdateState.Checking -> Unit
                UpdateState.UpToDate, is UpdateState.Failed -> FilledButton(label = "Check for updates") {
                    AutoUpdater.checkForUpdates(userInitiated = true)
                }

                is UpdateState.Available -> FilledButton(label = "Download update") { AutoUpdater.downloadUpdate() }
                is UpdateState.Downloading -> ClearButton(label = "Cancel") { AutoUpdater.cancelDownload() }
                is UpdateState.Downloaded -> FilledButton(label = "Restart and install") { AutoUpdater.installUpdate() }
            }
        }
    }
}
