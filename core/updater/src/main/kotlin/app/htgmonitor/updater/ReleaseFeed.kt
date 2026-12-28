package app.htgmonitor.updater

import io.github.z4kn4fein.semver.toVersion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The one place the app's public links live. */
object Links {
    const val REPO = "htghuzaifa/HTG-Monitor"
    const val GITHUB = "https://github.com/$REPO"
    const val RELEASES = "https://github.com/$REPO/releases"
    const val ISSUES = "https://github.com/$REPO/issues"
    const val WEBSITE = GITHUB // the project website will replace this later

    const val PACKAGE_ASSET = "htgmonitor.windows.zip"
    const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val PROPERTIES = "https://raw.githubusercontent.com/$REPO/refs/heads/main/gradle.properties"
    const val LATEST_DOWNLOAD = "https://github.com/$REPO/releases/latest/download/$PACKAGE_ASSET"

    /** Published properties file; every version since 1.1 reads it, so it stays as the no-quota fallback. */
    const val PROPERTIES_URL = PROPERTIES
}

/** Where to get the newest release from, and what it is. */
data class LatestRelease(
    val version: String,
    val downloadUrl: String,
    /** Hex digest when GitHub publishes a "sha256:..." digest for the asset. */
    val sha256: String? = null,
)

object ReleaseFeed {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** The fallback that needs no API quota: the version from the properties file plus GitHub's "latest" redirect. */
    fun fromProperties(text: String): LatestRelease? {
        val version = versionFromProperties(text) ?: return null
        return LatestRelease(version = version, downloadUrl = Links.LATEST_DOWNLOAD)
    }

    fun versionFromProperties(text: String): String? = text.lineSequence()
        .map { it.trim() }
        .firstOrNull { it.startsWith("projectVersion=") }
        ?.substringAfter('=')?.trim()?.takeIf { it.isNotEmpty() }

    /** Parses the body of GET /repos/{owner}/{repo}/releases/latest. */
    fun fromGitHubApi(body: String): LatestRelease? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["draft"]?.jsonPrimitive?.content == "true") return null
        if (root["prerelease"]?.jsonPrimitive?.content == "true") return null

        val version = root["tag_name"]?.jsonPrimitive?.content?.let(::normalizeVersion) ?: return null
        val assets = (root["assets"] as? JsonArray)?.toList().orEmpty()
        val asset = assets.filterIsInstance<JsonObject>().firstOrNull {
            it["name"]?.jsonPrimitive?.content == Links.PACKAGE_ASSET
        } ?: return null
        val url = asset["browser_download_url"]?.jsonPrimitive?.content?.takeIf { it.startsWith("https://") } ?: return null
        val digest = asset["digest"]?.jsonPrimitive?.content?.removePrefix("sha256:")?.takeIf { it.length == 64 }
        return LatestRelease(version = version, downloadUrl = url, sha256 = digest?.lowercase())
    }

    /** "v1.5.0" and "1.5.0" both mean 1.5.0. */
    fun normalizeVersion(tag: String): String? = tag.trim().removePrefix("v").takeIf { it.isNotEmpty() }

    /** True when [live] is strictly newer than [current]; anything unparsable counts as "not newer". */
    fun isNewer(live: String, current: String): Boolean {
        val liveVersion = runCatching { normalizeVersion(live)?.toVersion(strict = false) }.getOrNull() ?: return false
        val currentVersion = runCatching { normalizeVersion(current)?.toVersion(strict = false) }.getOrNull() ?: return false
        return liveVersion > currentVersion
    }
}

/** The installed version, or null when the app is not running from a package (development). */
fun installedVersion(): String? = System.getProperty("jpackage.app-version")?.takeIf { it.isNotBlank() }
