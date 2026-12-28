package app.htgmonitor.target.desktop.data

import app.htgmonitor.core.os.OVERLAY_SETTINGS_PREFERENCE_KEY
import app.htgmonitor.core.os.PreferencesRepository
import app.htgmonitor.target.desktop.model.OverlaySettings
import kotlinx.serialization.json.Json

/** Tolerant decoder: settings saved by older versions contain extra keys. */
val overlaySettingsJson = Json {
    ignoreUnknownKeys = true
}

fun PreferencesRepository.loadOverlaySettings(): OverlaySettings {
    val json = getPreferenceString(OVERLAY_SETTINGS_PREFERENCE_KEY)
    return try {
        json?.let { overlaySettingsJson.decodeFromString<OverlaySettings>(it) } ?: OverlaySettings()
    } catch (e: Exception) {
        OverlaySettings()
    }
}
