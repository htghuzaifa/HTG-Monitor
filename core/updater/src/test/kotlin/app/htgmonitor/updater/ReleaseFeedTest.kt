package app.htgmonitor.updater

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseFeedTest {

    private fun githubBody(
        tag: String = "1.5.0",
        prerelease: Boolean = false,
        draft: Boolean = false,
        assetName: String = Links.PACKAGE_ASSET,
        url: String = "https://github.com/htghuzaifa/HTG-Monitor/releases/download/1.5.0/htgmonitor.windows.zip",
        digest: String? = "sha256:" + "a1".repeat(32),
    ) = """
        {
          "url": "https://api.github.com/repos/htghuzaifa/HTG-Monitor/releases/123",
          "html_url": "https://github.com/htghuzaifa/HTG-Monitor/releases/tag/1.5.0",
          "tag_name": "$tag",
          "name": "HTG Monitor 1.5.0",
          "body": "release notes",
          "draft": $draft,
          "prerelease": $prerelease,
          "assets": [
            {
              "url": "https://api.github.com/repos/htghuzaifa/HTG-Monitor/releases/assets/1",
              "name": "htgmonitor.1.5.0.setup.exe",
              "size": 138000000,
              "browser_download_url": "https://github.com/htghuzaifa/HTG-Monitor/releases/download/1.5.0/htgmonitor.1.5.0.setup.exe"
            },
            {
              "url": "https://api.github.com/repos/htghuzaifa/HTG-Monitor/releases/assets/2",
              "name": "$assetName",
              "size": 145041980,
              "digest": ${digest?.let { "\"$it\"" } ?: "null"},
              "browser_download_url": "$url"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `reads the newest release from the github api`() {
        val release = ReleaseFeed.fromGitHubApi(githubBody())

        assertEquals("1.5.0", release?.version)
        assertTrue(release?.downloadUrl?.endsWith("/1.5.0/htgmonitor.windows.zip") == true)
        assertEquals("a1".repeat(32), release?.sha256)
    }

    @Test
    fun `accepts a v prefix on the tag`() {
        assertEquals("1.5.0", ReleaseFeed.fromGitHubApi(githubBody(tag = "v1.5.0"))?.version)
    }

    @Test
    fun `works without a checksum`() {
        val release = ReleaseFeed.fromGitHubApi(githubBody(digest = null))

        assertEquals("1.5.0", release?.version)
        assertNull(release?.sha256)
    }

    @Test
    fun `ignores prereleases drafts and releases without the package`() {
        assertNull(ReleaseFeed.fromGitHubApi(githubBody(prerelease = true)))
        assertNull(ReleaseFeed.fromGitHubApi(githubBody(draft = true)))
        assertNull(ReleaseFeed.fromGitHubApi(githubBody(assetName = "something-else.zip")))
    }

    @Test
    fun `refuses anything that is not an https github download`() {
        assertNull(ReleaseFeed.fromGitHubApi(githubBody(url = "http://evil.example/htgmonitor.windows.zip")))
        assertNull(ReleaseFeed.fromGitHubApi("<html>Not found</html>"))
        assertNull(ReleaseFeed.fromGitHubApi(""))
    }

    @Test
    fun `reads the version from the properties file`() {
        val release = ReleaseFeed.fromProperties("kotlin.code.style=official\r\nprojectVersion=1.5.0\r\n")

        assertEquals("1.5.0", release?.version)
        assertEquals("https://github.com/htghuzaifa/HTG-Monitor/releases/latest/download/htgmonitor.windows.zip", release?.downloadUrl)
        assertNull(ReleaseFeed.fromProperties("kotlin.code.style=official"))
    }

    @Test
    fun `any old version can see that a newer release exists`() {
        assertTrue(ReleaseFeed.isNewer("1.5.0", "1.4.1"))
        assertTrue(ReleaseFeed.isNewer("1.5.0", "1.0.0"))
        assertTrue(ReleaseFeed.isNewer("v1.5.0", "1.4.1"))
        assertTrue(ReleaseFeed.isNewer("1.10.0", "1.9.0"), "versions are compared as numbers, not text")
        assertTrue(ReleaseFeed.isNewer("2.0.0", "1.99.99"))
    }

    @Test
    fun `same older or unreadable versions are not updates`() {
        assertFalse(ReleaseFeed.isNewer("1.4.1", "1.4.1"))
        assertFalse(ReleaseFeed.isNewer("1.4.0", "1.4.1"))
        assertFalse(ReleaseFeed.isNewer("abc", "1.4.1"))
        assertFalse(ReleaseFeed.isNewer("1.5.0", "abc"))
        assertFalse(ReleaseFeed.isNewer("", "1.4.1"))
    }
}

class UpdatePackageTest {

    private val tempDirs = mutableListOf<File>()

    @AfterTest
    fun cleanUp() {
        tempDirs.forEach { it.deleteRecursively() }
    }

    private fun tempDir(): File = Files.createTempDirectory("htgmonitor-update-test").toFile().also { tempDirs += it }

    private fun writeZip(file: File, vararg entries: String) {
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            entries.forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                zip.write("x".toByteArray())
                zip.closeEntry()
            }
        }
    }

    @Test
    fun `a real package layout is accepted`() {
        val dir = tempDir()
        val zip = File(dir, "htgmonitor.windows.zip")
        writeZip(
            zip,
            "htgmonitor/",
            "htgmonitor/htgmonitor.exe",
            "htgmonitor/app/htgmonitor.cfg",
            "htgmonitor/app/resources/HardwareMonitor.exe",
            "htgmonitor/runtime/bin/server/jvm.dll",
        )

        assertTrue(UpdatePackage.isValid(zip))
    }

    @Test
    fun `a package whose top folder was renamed is accepted`() {
        val dir = tempDir()
        val zip = File(dir, "renamed.zip")
        writeZip(zip, "HTG Monitor/htgmonitor.exe", "HTG Monitor/app/HTGMonitor.cfg")

        assertTrue(UpdatePackage.isValid(zip), "the marker check ignores case")
    }

    @Test
    fun `an error page a truncated file or a different zip is rejected`() {
        val dir = tempDir()

        val html = File(dir, "htgmonitor.windows.zip").apply { writeText("<html>404 Not Found</html>") }
        assertFalse(UpdatePackage.isValid(html))

        val other = File(dir, "other.zip")
        writeZip(other, "readme.txt", "htgmonitor/htgmonitor.exe")
        assertFalse(UpdatePackage.isValid(other))

        val truncated = File(dir, "truncated.zip")
        writeZip(truncated, "htgmonitor/app/htgmonitor.cfg", "htgmonitor/htgmonitor.exe")
        val bytes = truncated.readBytes()
        truncated.writeBytes(bytes.copyOf(bytes.size / 2))
        assertFalse(UpdatePackage.isValid(truncated))

        val empty = File(dir, "empty.zip").apply { writeText("") }
        assertFalse(UpdatePackage.isValid(empty))
        assertFalse(UpdatePackage.isValid(File(dir, "missing.zip")))
    }

    @Test
    fun `checksum is sha256`() {
        val dir = tempDir()
        val file = File(dir, "a.txt").apply { writeText("abc") }

        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", UpdatePackage.sha256(file))

        val big = File(dir, "big.bin").apply { writeBytes(Random(1).nextBytes(3_000_000)) }
        val expected = java.security.MessageDigest.getInstance("SHA-256").digest(big.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals(expected, UpdatePackage.sha256(big), "files larger than one buffer are hashed completely")
    }

    @Test
    fun `updater command carries everything the helper needs`() {
        val root = tempDir()
        val installDir = File(root, "Program Files").resolve("HTG Monitor")
        val updater = UpdatePackage.updaterExecutable(installDir)
        val packageFile = File(root, "Some User").resolve("Temp").resolve("htgmonitor-update").resolve("htgmonitor.windows-1.5.0.zip")

        val command = UpdatePackage.updaterCommand(updater, packageFile, installDir, appPid = 4711, autostart = false, launcherName = "htgmonitor.exe")

        assertEquals(
            listOf(
                updater.absolutePath,
                "--package=${packageFile.absolutePath}",
                "--path=${installDir.absolutePath}",
                "--pid=4711",
                "--launch=htgmonitor.exe",
                "--autostart=false",
            ),
            command,
        )
        // paths with spaces stay single arguments, and the helper is launched with the install folder as its own path
        assertEquals(6, command.size)
        assertTrue(UpdatePackage.updaterCommand(updater, packageFile, installDir, 1, autostart = true, launcherName = "x.exe").last() == "--autostart=true")
    }

    @Test
    fun `updater executable lives next to the monitor`() {
        val installDir = File(tempDir(), "HTG")

        val updater = UpdatePackage.updaterExecutable(installDir)

        assertEquals(File(installDir, "app").resolve("resources").resolve("Updater.exe").path, updater.path)
        assertEquals(installDir, updater.parentFile.parentFile.parentFile)
    }
}
