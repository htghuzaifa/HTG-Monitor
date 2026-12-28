import org.gradle.api.file.DuplicatesStrategy
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

val copyPresentMon = tasks.register<Copy>("copyPresentMon") {
    from("../../HardwareMonitor/HardwareMonitor/bin/Release/net8.0/win-x64/presentmon")
    into(layout.buildDirectory.dir("compose/binaries/main/app/htgmonitor/app/resources"))
}

val copyMonitorFiles = tasks.register<Copy>("copyMonitorFiles") {
//    finalizedBy(copyPresentMon)
    from("../../HardwareMonitor/HardwareMonitor/bin/Release/net8.0/win-x64/native")
    into(layout.buildDirectory.dir("compose/binaries/main/app/htgmonitor/app/resources"))
}

// The one-click updater. `dotnet publish` builds it together with the monitor;
// the build fails loudly if it is missing, so a package is never shipped without it.
val updaterDestination = layout.buildDirectory.dir("compose/binaries/main/app/htgmonitor/app/resources")
val copyUpdater = tasks.register<Copy>("copyUpdater") {
    // The native compiler writes the binary to both folders; the first one found is used.
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from("../../HardwareMonitor/Updater/bin/Release/net8.0/win-x64/publish") { include("Updater.exe") }
    from("../../HardwareMonitor/Updater/bin/Release/net8.0/win-x64/native") { include("Updater.exe") }
    into(updaterDestination)
    doLast {
        if (!updaterDestination.get().file("Updater.exe").asFile.isFile) {
            throw GradleException("Updater.exe was not produced by the dotnet publish step")
        }
    }
}

// License and attribution files travel with the app.
val copyLicenseFiles = tasks.register<Copy>("copyLicenseFiles") {
    from(rootProject.rootDir) { include("LICENSE", "NOTICE", "THIRD_PARTY_LICENSES/**") }
    into(layout.buildDirectory.dir("compose/binaries/main/app/htgmonitor"))
}

val compileMonitor = tasks.register<Exec>("compileMonitor") {
    finalizedBy(copyMonitorFiles, copyUpdater, copyLicenseFiles)
    workingDir("../../HardwareMonitor/")
    commandLine("dotnet", "publish", "-c", "Release", "-r", "win-x64", "-p:PublishAot=true")
}

plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
}

dependencies {
    implementation(libs.jnativehook)
    implementation(libs.kotlinx.serialization)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.material)
    implementation(libs.viewModel)

    implementation(projects.core.common)
    implementation(projects.core.native)
    implementation(projects.core.updater)
    implementation(projects.core.designSystem)
}

sourceSets {
    main {
        java {
            srcDir("src/main/kotlin")
        }
    }
}

tasks.test {
    useJUnitPlatform()
}

dependencies {
    testImplementation(kotlin("test"))
}

compose.desktop {
    application {

        afterEvaluate {
            tasks.named("createDistributable") {
                finalizedBy(compileMonitor)
            }
            tasks.named("runDistributable") {
                finalizedBy(compileMonitor)
            }
        }

        mainClass = "app.htgmonitor.target.desktop.DesktopMainKt"

        buildTypes.release.proguard {
            version.set("7.9.1")
        }

        nativeDistributions {
            val projectVersion: String by project

            targetFormats(TargetFormat.Exe, TargetFormat.Deb)

            packageName = "htgmonitor"
            packageVersion = projectVersion
            
            includeAllModules = true

            windows {
                iconFile.set(project.file("src/main/resources/imgs/favicon.ico"))
            }

            linux {
                iconFile.set(project.file("src/main/resources/imgs/logo.png"))
            }
        }
    }
}
