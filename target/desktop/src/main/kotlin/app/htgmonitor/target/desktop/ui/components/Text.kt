package app.htgmonitor.target.desktop.ui.components

import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography

@Composable
internal fun SectionTitle(title: String) {
    Text(
        text = title,
        style = LocalTypography.current.labelMSemiBold.copy(
            letterSpacing = 1.sp,
        ),
        color = LocalColorScheme.current.text.paragraph1,
    )
}