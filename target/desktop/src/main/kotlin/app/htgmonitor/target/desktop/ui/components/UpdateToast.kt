package app.htgmonitor.target.desktop.ui.components

import ClearButton
import FilledButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography
import app.htgmonitor.updater.AutoUpdater
import app.htgmonitor.updater.UpdateState

/**
 * Bottom-of-window notice for updates. Shows an available update, the
 * download, a ready-to-install package, or a failure the user acted on.
 * A check that quietly fails in the background never pops up.
 */
@Composable
internal fun BoxScope.UpdateToast() {
    val state by AutoUpdater.state.collectAsState()
    val density = LocalDensity.current

    // "Later" hides the current notice; the next change of state shows it again.
    var dismissedKey by remember { mutableStateOf<String?>(null) }
    val key = state.noticeKey()
    val visible = key != null && key != dismissedKey

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically {
            with(density) { 40.dp.roundToPx() }
        },
        exit = slideOutVertically {
            with(density) { 40.dp.roundToPx() }
        },
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Row(
            modifier = Modifier
                .padding(bottom = 16.dp)
                .fillMaxWidth(0.8f)
                .background(LocalColorScheme.current.background.brand, RoundedCornerShape(100))
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.BottomCenter)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconProgress(state = state)
            BodyText(state = state)
            CallToAction(
                state = state,
                onDismiss = { dismissedKey = key },
                onUpdateClick = { AutoUpdater.downloadUpdate() },
                onInstallClick = { AutoUpdater.installUpdate() },
                onCancelDownloadClick = {
                    // cancelling lands back on "available", which should stay hidden
                    dismissedKey = UpdateState.Available(AutoUpdater.latestVersion.orEmpty()).noticeKey()
                    AutoUpdater.cancelDownload()
                },
            )
        }
    }
}

/** Identifies which notices are "the same" so a dismissed one stays hidden. Null when there is nothing to show. */
internal fun UpdateState.noticeKey(): String? = when (this) {
    is UpdateState.Available -> "available:$version"
    is UpdateState.Downloaded -> "downloaded:$version"
    is UpdateState.Downloading -> "downloading"
    is UpdateState.Failed -> if (userInitiated) "failed" else null
    UpdateState.Checking, UpdateState.UpToDate -> null
}

@Composable
private fun RowScope.BodyText(state: UpdateState) {
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = when (state) {
                is UpdateState.Available -> "New update available"
                is UpdateState.Downloaded -> "Update ready to install"
                is UpdateState.Downloading -> "Downloading update..."
                is UpdateState.Failed -> "Update failed"
                UpdateState.Checking, UpdateState.UpToDate -> ""
            },
            color = LocalColorScheme.current.text.inverse,
            style = LocalTypography.current.labelLMedium,
            modifier = Modifier.wrapContentHeight(),
        )
        Text(
            text = when (state) {
                is UpdateState.Available -> "v${state.version}"
                is UpdateState.Downloaded -> "v${state.version} - HTG Monitor restarts to install it"
                is UpdateState.Downloading -> if (state.progress > 0f) "v${state.version} - ${(state.progress * 100).toInt()}%" else "v${state.version}"
                is UpdateState.Failed -> state.message
                UpdateState.Checking, UpdateState.UpToDate -> ""
            },
            color = LocalColorScheme.current.text.disabled,
            style = LocalTypography.current.labelLMedium,
            modifier = Modifier.wrapContentHeight(),
        )
    }
}

@Composable
private fun CallToAction(
    state: UpdateState,
    onDismiss: () -> Unit,
    onUpdateClick: () -> Unit,
    onInstallClick: () -> Unit,
    onCancelDownloadClick: () -> Unit,
) {
    when (state) {
        is UpdateState.Available -> {
            ClearButton(label = "Later", onClick = onDismiss)
            FilledButton(label = "Download", onClick = onUpdateClick)
        }

        is UpdateState.Downloaded -> {
            ClearButton(label = "Later", onClick = onDismiss)
            FilledButton(label = "Restart and install", onClick = onInstallClick)
        }

        is UpdateState.Downloading -> {
            ClearButton(label = "Cancel", onClick = onCancelDownloadClick)
        }

        is UpdateState.Failed -> {
            ClearButton(label = "Close", onClick = onDismiss)
        }

        UpdateState.Checking, UpdateState.UpToDate -> Unit
    }
}

@Composable
private fun IconProgress(state: UpdateState) {
    Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        when (state) {
            is UpdateState.Available -> Icon(
                painter = painterResource("icons/cloud_download.svg"),
                contentDescription = null,
                tint = LocalColorScheme.current.icon.inverse,
                modifier = Modifier.fillMaxSize().background(LocalColorScheme.current.background.brandSubtle, RoundedCornerShape(100)).padding(10.dp),
            )

            is UpdateState.Downloaded -> Icon(
                painter = painterResource("icons/download_done.svg"),
                contentDescription = null,
                tint = LocalColorScheme.current.icon.inverse,
                modifier = Modifier.fillMaxSize().background(LocalColorScheme.current.background.brandSubtle, RoundedCornerShape(100)).padding(10.dp),
            )

            is UpdateState.Downloading -> CircularProgressIndicator(
                progress = state.progress,
                modifier = Modifier.fillMaxSize().align(Alignment.Center),
                color = LocalColorScheme.current.background.successHover,
                backgroundColor = LocalColorScheme.current.background.surfaceRaised.copy(alpha = 0.3f),
                strokeCap = StrokeCap.Round,
                strokeWidth = 3.dp
            )

            is UpdateState.Failed -> Icon(
                painter = painterResource("icons/info.svg"),
                contentDescription = null,
                tint = LocalColorScheme.current.icon.inverse,
                modifier = Modifier.fillMaxSize().background(LocalColorScheme.current.background.brandSubtle, RoundedCornerShape(100)).padding(10.dp),
            )

            UpdateState.Checking, UpdateState.UpToDate -> Unit
        }
    }
}
