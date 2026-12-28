package app.htgmonitor.core.common.hardwaremonitor

/**
 * Automatic hardware detection.
 *
 * The monitor backend reports one flat list of hardware entries and sensors.
 * Users should never have to pick their "CPU Package temperature" from a
 * dropdown - this file figures out the best sensor for every stat the
 * overlay can show.
 *
 * Sensor names are sanitized on the backend (non alphanumeric characters are
 * replaced with underscores), so all matching happens on a normalized form:
 * lowercase with everything that is not a letter or digit removed.
 * "Core (Tctl/Tdie)" and "core_tctl_tdie" therefore both normalize to
 * "coretctldie".
 */

data class DetectedGpu(
    val hardware: HardwareMonitorData.Hardware,
    val temp: HardwareMonitorData.Sensor?,
    val usage: HardwareMonitorData.Sensor?,
    /** VRAM utilization in percent as a Load sensor ("GPU Memory" on NVIDIA). */
    val vramUsage: HardwareMonitorData.Sensor?,
    /** Used VRAM in MB as a SmallData sensor ("GPU Memory Used"). */
    val vramUsed: HardwareMonitorData.Sensor?,
    /** Total VRAM in MB as a SmallData sensor ("GPU Memory Total"). */
    val vramTotal: HardwareMonitorData.Sensor?,
    val power: HardwareMonitorData.Sensor?,
) {
    /** VRAM usage in percent, derived from used/total when no Load sensor exists. */
    fun vramPercent(): Float? {
        vramUsage?.let { return it.Value }
        val used = vramUsed?.Value ?: return null
        val total = vramTotal?.Value ?: return null
        if (total <= 0f) return null
        return (used / total) * 100f
    }
}

data class DetectedSensors(
    val cpuTemp: HardwareMonitorData.Sensor?,
    val cpuUsage: HardwareMonitorData.Sensor?,
    val cpuPower: HardwareMonitorData.Sensor?,
    /** All detected GPUs, ranked: the primary (main/dedicated) GPU first. */
    val gpus: List<DetectedGpu>,
    val netDown: HardwareMonitorData.Sensor?,
    val netUp: HardwareMonitorData.Sensor?,
) {
    val primaryGpu: DetectedGpu? get() = gpus.firstOrNull()
}

/** Marker value for [OverlaySettings.selectedGpuIdentifier] meaning "show every GPU". */
const val ALL_GPUS = "*"

private fun String.normalized(): String = lowercase().filter { it.isLetterOrDigit() }

private fun List<HardwareMonitorData.Sensor>.byName(
    type: HardwareMonitorData.SensorType,
    vararg priorities: String,
    exclude: List<String> = emptyList(),
    /** When false, return null instead of the first sensor of the type. */
    fallback: Boolean = true,
): HardwareMonitorData.Sensor? {
    val candidates = filter { sensor ->
        sensor.SensorType == type && exclude.none { sensor.Name.normalized().contains(it) }
    }

    // Exact name matches win over substring matches, so "Power" is preferred
    // over "Board Power" when both exist.
    for (priority in priorities) {
        candidates.firstOrNull { it.Name.normalized() == priority }?.let { return it }
    }
    for (priority in priorities) {
        candidates.firstOrNull { it.Name.normalized().contains(priority) }?.let { return it }
    }
    return if (fallback) candidates.firstOrNull() else null
}

fun HardwareMonitorData.detectSensors(): DetectedSensors {
    val cpu = Hardwares.firstOrNull { it.HardwareType == HardwareMonitorData.HardwareType.Cpu }
    val cpuSensors = sensorsOf(cpu?.Identifier)
    val network = detectNetwork()

    return DetectedSensors(
        cpuTemp = cpuSensors.byName(
            HardwareMonitorData.SensorType.Temperature,
            "cpupackage", "package", "tctldie", "tctl", "tmax",
            exclude = listOf("distance"),
        ),
        cpuUsage = cpuSensors.byName(
            HardwareMonitorData.SensorType.Load,
            "cputotal", "total",
        ),
        cpuPower = cpuSensors.byName(
            HardwareMonitorData.SensorType.Power,
            "cpupackage", "packagepower", "package", "socpower", "coresvi2tfn",
        ),
        gpus = detectGpus().let { all ->
            if (all.size > 1) all.sortedByRanking() else all
        },
        netDown = network?.down,
        netUp = network?.up,
    )
}

/** The GPUs the overlay should render for the user's selection. */
fun DetectedSensors.selectedGpus(selectedGpuIdentifier: String): List<DetectedGpu> {
    if (gpus.isEmpty()) return emptyList()
    return when {
        selectedGpuIdentifier == ALL_GPUS -> gpus
        selectedGpuIdentifier.isNotBlank() ->
            gpus.filter { it.hardware.Identifier == selectedGpuIdentifier }.ifEmpty { gpus.take(1) }
        else -> gpus.take(1)
    }
}

private fun HardwareMonitorData.sensorsOf(hardwareIdentifier: String?): List<HardwareMonitorData.Sensor> {
    if (hardwareIdentifier == null) return emptyList()
    return Sensors.filter { it.HardwareIdentifier == hardwareIdentifier }
}

private fun HardwareMonitorData.detectGpus(): List<DetectedGpu> {
    val gpuTypes = listOf(
        HardwareMonitorData.HardwareType.GpuNvidia,
        HardwareMonitorData.HardwareType.GpuAmd,
        HardwareMonitorData.HardwareType.GpuIntel,
    )

    return Hardwares.filter { it.HardwareType in gpuTypes }.map { hardware ->
        val sensors = sensorsOf(hardware.Identifier)
        DetectedGpu(
            hardware = hardware,
            temp = sensors.byName(
                HardwareMonitorData.SensorType.Temperature,
                "gpucore", "gpu",
            ),
            usage = sensors.byName(
                HardwareMonitorData.SensorType.Load,
                "gpucore", "d3d3d", "gpu3d", "gpu",
                exclude = listOf("memory", "video", "compute", "bus", "copy"),
            ),
            vramUsage = sensors.byName(
                HardwareMonitorData.SensorType.Load,
                "gpumemory", "memory",
                exclude = listOf("controller", "bandwidth"),
                fallback = false,
            ),
            vramUsed = sensors.byName(
                HardwareMonitorData.SensorType.SmallData,
                "memoryused", "memory",
                exclude = listOf("free", "total"),
            ),
            vramTotal = sensors.byName(
                HardwareMonitorData.SensorType.SmallData,
                "memorytotal", "memory",
                exclude = listOf("free", "used"),
            ),
            power = sensors.byName(
                HardwareMonitorData.SensorType.Power,
                "power", "boardpower", "totalpower",
            ),
        )
    }
}

/**
 * Rank GPUs so that the main (dedicated) one comes first: a discrete card
 * beats an integrated GPU, and bigger VRAM breaks ties between equals.
 */
private fun List<DetectedGpu>.sortedByRanking(): List<DetectedGpu> = sortedWith(
    compareByDescending<DetectedGpu> { it.isDedicated }
        .thenByDescending { it.vramTotal?.Value ?: 0f }
)

private val DetectedGpu.isDedicated: Boolean
    get() = hardware.HardwareType != HardwareMonitorData.HardwareType.GpuIntel ||
        hardware.Name.normalized().contains("arc")

private data class NicCandidate(
    val index: Int,
    val down: HardwareMonitorData.Sensor,
    val up: HardwareMonitorData.Sensor,
    val bytesDownloaded: Float,
    val nameRank: Int,
)

private val virtualNicKeywords = listOf(
    "virtual", "loopback", "wanminiport", "tunnel", "hyperv", "vmware",
    "virtualbox", "bluetooth", "wifidirect", "npcap", "racend", "teredo",
    "isatap", "6to4", "debug",
)

private fun HardwareMonitorData.detectNetwork(): NicCandidate? {
    val candidates = buildList {
        Hardwares.forEachIndexed { index, hardware ->
            if (hardware.HardwareType != HardwareMonitorData.HardwareType.Network) return@forEachIndexed
            val name = hardware.Name.normalized()
            if (virtualNicKeywords.any { name.contains(it) }) return@forEachIndexed

            val sensors = sensorsOf(hardware.Identifier)
            val down = sensors.byName(HardwareMonitorData.SensorType.Throughput, "download", fallback = false)
                ?: return@forEachIndexed
            val up = sensors.byName(HardwareMonitorData.SensorType.Throughput, "upload", fallback = false)
                ?: return@forEachIndexed
            val downloaded = sensors.byName(HardwareMonitorData.SensorType.Data, "datadownloaded")?.Value ?: 0f

            val nameRank = when {
                name.contains("ethernet") || name.contains("gbe") -> 0
                name.contains("wifi") || name.contains("wireless") || name.contains("wlan") -> 1
                else -> 2
            }

            add(NicCandidate(index, down, up, downloaded, nameRank))
        }
    }

    // The adapter that actually moved the most data wins; ties prefer wired
    // over wireless, then the order the backend reported them in.
    return candidates.sortedWith(
        compareByDescending<NicCandidate> { it.bytesDownloaded }
            .thenBy { it.nameRank }
            .thenBy { it.index }
    ).firstOrNull()
}
