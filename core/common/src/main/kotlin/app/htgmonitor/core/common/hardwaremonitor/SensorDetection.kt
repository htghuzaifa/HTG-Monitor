package app.htgmonitor.core.common.hardwaremonitor

/**
 * Automatic hardware detection.
 *
 * The monitor backend reports one flat list of hardware entries and sensors
 * (LibreHardwareMonitor). Users should never have to pick their "CPU Package
 * temperature" from a dropdown - this file figures out the best sensor for
 * every stat the overlay can show.
 *
 * Two properties of the backend shape this code:
 *
 *  - Sensor and hardware names are sanitized before they are sent (every
 *    character that is not a letter, digit, space, dot or underscore becomes
 *    an underscore), so "Core (Tdie)" arrives as "Core _Tdie_". All matching
 *    therefore happens on a normalized form: lowercase, letters and digits
 *    only.
 *
 *  - The backend does not guarantee any sensor order (it keeps them in a
 *    hash set). Ties are broken by the sensor's own index, which the driver
 *    assigns in a meaningful order (index 0 is the primary sensor), so the
 *    result is the same on every run.
 */

data class DetectedGpu(
    val hardware: HardwareMonitorData.Hardware,
    val temp: HardwareMonitorData.Sensor?,
    val usage: HardwareMonitorData.Sensor?,
    /** VRAM utilization in percent as a Load sensor ("GPU Memory"), when the driver reports one. */
    val vramUsage: HardwareMonitorData.Sensor?,
    /** Used VRAM in MB. */
    val vramUsed: HardwareMonitorData.Sensor?,
    /** Total VRAM in MB (the shared memory limit for integrated GPUs). */
    val vramTotal: HardwareMonitorData.Sensor?,
    val power: HardwareMonitorData.Sensor?,
    /** True for graphics built into the CPU. */
    val isIntegrated: Boolean,
) {
    /**
     * VRAM usage in percent. Used over total is exact and works the same on
     * every vendor, so it is preferred; the driver's Load sensor is only the
     * fallback when a GPU reports one without memory sizes.
     */
    fun vramPercent(): Float? {
        val used = vramUsed?.Value
        val total = vramTotal?.Value
        if (used != null && total != null && total > 0f) return (used / total) * 100f
        return vramUsage?.Value
    }
}

data class DetectedSensors(
    val cpuTemp: HardwareMonitorData.Sensor?,
    val cpuUsage: HardwareMonitorData.Sensor?,
    val cpuPower: HardwareMonitorData.Sensor?,
    /** Every detected GPU, ranked: the main (dedicated) one first. */
    val gpus: List<DetectedGpu>,
    val netDown: HardwareMonitorData.Sensor?,
    val netUp: HardwareMonitorData.Sensor?,
) {
    val primaryGpu: DetectedGpu? get() = gpus.firstOrNull()
}

/** Marker value for the GPU selection meaning "show every GPU". */
const val ALL_GPUS = "*"

private fun String.normalized(): String = lowercase().filter { it.isLetterOrDigit() }

/** The index the driver gave a sensor, e.g. 3 for "/gpu-nvidia/0/power/3". */
private val HardwareMonitorData.Sensor.driverIndex: Int
    get() = Identifier.substringAfterLast('/').toIntOrNull() ?: Int.MAX_VALUE

/**
 * Picks the best sensor of [type]: the first whose normalized name equals a
 * priority, then the first that contains one, then (unless [fallback] is
 * false) the sensor with the lowest driver index.
 */
private fun List<HardwareMonitorData.Sensor>.pick(
    type: HardwareMonitorData.SensorType,
    vararg priorities: String,
    exclude: List<String> = emptyList(),
    fallback: Boolean = true,
): HardwareMonitorData.Sensor? {
    val candidates = filter { sensor ->
        sensor.SensorType == type && exclude.none { sensor.Name.normalized().contains(it) }
    }.sortedBy { it.driverIndex }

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
        // Intel reports "CPU Package". Zen 2/3/4/5 report a single "Core (Tctl/Tdie)";
        // first generation chips with a temperature offset report "Core (Tctl)" and
        // the real temperature "Core (Tdie)" separately, so Tdie is preferred.
        cpuTemp = cpuSensors.pick(
            HardwareMonitorData.SensorType.Temperature,
            "cpupackage", "coretdie", "tctldie", "tctl", "tdie", "tmax",
            exclude = listOf("distance"),
        ),
        cpuUsage = cpuSensors.pick(
            HardwareMonitorData.SensorType.Load,
            "cputotal", "total",
        ),
        // Intel: "CPU Package". AMD Zen: "Package".
        cpuPower = cpuSensors.pick(
            HardwareMonitorData.SensorType.Power,
            "cpupackage", "package", "packagepower",
        ),
        gpus = detectGpus().ranked(),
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

// Load sensors that are not the GPU's 3D workload: memory controller, video
// engines, PCIe bus, and NVIDIA's "GPU Power" load sensors.
private val gpuLoadNoise = listOf(
    "memory", "video", "bus", "copy", "power", "overlay", "crypto", "scene",
    "jpeg", "optical", "unknown", "encode", "decode", "processing",
)

private fun HardwareMonitorData.detectGpus(): List<DetectedGpu> {
    val gpuTypes = listOf(
        HardwareMonitorData.HardwareType.GpuNvidia,
        HardwareMonitorData.HardwareType.GpuAmd,
        HardwareMonitorData.HardwareType.GpuIntel,
    )

    return Hardwares.filter { it.HardwareType in gpuTypes }.map { hardware ->
        val sensors = sensorsOf(hardware.Identifier)

        // Dedicated memory is what a card has; integrated GPUs only report
        // their shared (system RAM) usage.
        val dedicatedUsed = sensors.pick(
            HardwareMonitorData.SensorType.SmallData,
            "gpumemoryused", "d3ddedicatedmemoryused",
            fallback = false,
        )
        val dedicatedTotal = sensors.pick(
            HardwareMonitorData.SensorType.SmallData,
            "gpumemorytotal", "d3ddedicatedmemorytotal",
            fallback = false,
        )
        val sharedUsed = sensors.pick(
            HardwareMonitorData.SensorType.SmallData,
            "d3dsharedmemoryused",
            fallback = false,
        )
        val sharedTotal = sensors.pick(
            HardwareMonitorData.SensorType.SmallData,
            "d3dsharedmemorytotal",
            fallback = false,
        )
        val (vramUsed, vramTotal) = when {
            dedicatedUsed != null && dedicatedTotal != null -> dedicatedUsed to dedicatedTotal
            sharedUsed != null && sharedTotal != null -> sharedUsed to sharedTotal
            else -> (dedicatedUsed ?: sharedUsed) to (dedicatedTotal ?: sharedTotal)
        }

        DetectedGpu(
            hardware = hardware,
            // NVIDIA/AMD/Intel Arc: "GPU Core". Intel integrated: "D3D 3D".
            temp = sensors.pick(
                HardwareMonitorData.SensorType.Temperature,
                "gpucore", "gpu", "gpuhotspot",
            ),
            usage = sensors.pick(
                HardwareMonitorData.SensorType.Load,
                "gpucore", "d3d3d",
                exclude = gpuLoadNoise,
            ),
            vramUsage = sensors.pick(
                HardwareMonitorData.SensorType.Load,
                "gpumemory", "memory",
                exclude = listOf("controller", "read", "write", "bandwidth"),
                fallback = false,
            ),
            vramUsed = vramUsed,
            vramTotal = vramTotal,
            // NVIDIA, AMD and Intel Arc: "GPU Package". Intel integrated: "GPU Power".
            power = sensors.pick(
                HardwareMonitorData.SensorType.Power,
                "gpupackage", "gpupower", "boardpower", "ppt", "totalpower", "power",
                exclude = listOf("pin", "connector"),
            ),
            isIntegrated = hardware.looksIntegrated(),
        )
    }
}

/**
 * Rank GPUs so the main one comes first. A card that reports nothing (driver
 * problem) loses to one that works; otherwise dedicated beats integrated,
 * then more memory. The identifier is the final tie-break so the result
 * never depends on the order the backend listed the hardware in.
 */
private fun List<DetectedGpu>.ranked(): List<DetectedGpu> = sortedWith(
    compareByDescending<DetectedGpu> { it.temp != null || it.usage != null }
        .thenByDescending { !it.isIntegrated }
        .thenByDescending { it.vramTotal?.Value ?: 0f }
        .thenBy { it.hardware.Identifier }
)

private fun HardwareMonitorData.Hardware.looksIntegrated(): Boolean {
    if ("integrated" in Identifier.lowercase()) return true // LibreHardwareMonitor: /gpu-intel-integrated/...

    val name = Name.normalized()
    // Every Intel GPU that is not an Arc is built into the CPU.
    if (HardwareType == HardwareMonitorData.HardwareType.GpuIntel) return "arc" !in name

    return isAmdIntegrated(name)
}

/**
 * AMD names its integrated graphics after the APU ("Radeon Graphics",
 * "Radeon 780M", "Radeon RX Vega 8 Graphics") while every modern card is an
 * "RX" model ("Radeon RX 7900 XTX").
 */
private fun isAmdIntegrated(name: String): Boolean {
    if ("radeon" !in name) return false

    Regex("vega(\\d+)").find(name)?.groupValues?.get(1)?.toIntOrNull()?.let { model ->
        return model in 1..20 // Vega 8/10/11 are APUs, Vega 56/64 are cards
    }
    if ("rx" in name) return false

    return "graphics" in name || Regex("\\d{3,4}m").containsMatchIn(name)
}

private data class NicCandidate(
    val index: Int,
    val down: HardwareMonitorData.Sensor,
    val up: HardwareMonitorData.Sensor,
    val bytesDownloaded: Float,
    val nameRank: Int,
)

/** Adapters that are software constructs rather than a physical port. */
private val virtualNicKeywords = listOf(
    "virtual", "loopback", "miniport", "tunnel", "hyperv", "vmware", "virtualbox",
    "bluetooth", "wifidirect", "npcap", "racend", "debug", "teredo", "isatap", "6to4",
    "tapwindows", "wintun", "openvpn", "vpn", "rasasync", "multiplexor", "kmtest", "packetscheduler",
)

private fun HardwareMonitorData.detectNetwork(): NicCandidate? {
    val candidates = buildList {
        Hardwares.forEachIndexed { index, hardware ->
            if (hardware.HardwareType != HardwareMonitorData.HardwareType.Network) return@forEachIndexed
            val name = hardware.Name.normalized()
            if (virtualNicKeywords.any { name.contains(it) }) return@forEachIndexed

            val sensors = sensorsOf(hardware.Identifier)
            val down = sensors.pick(HardwareMonitorData.SensorType.Throughput, "download", fallback = false)
                ?: return@forEachIndexed
            val up = sensors.pick(HardwareMonitorData.SensorType.Throughput, "upload", fallback = false)
                ?: return@forEachIndexed
            val downloaded = sensors.pick(HardwareMonitorData.SensorType.Data, "datadownloaded", fallback = false)?.Value ?: 0f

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
