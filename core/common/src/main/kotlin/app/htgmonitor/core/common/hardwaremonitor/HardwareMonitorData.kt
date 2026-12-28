package app.htgmonitor.core.common.hardwaremonitor

import kotlinx.serialization.Serializable

@Serializable
data class HardwareMonitorData(
    val LastPollTime: Long,
    val Hardwares: List<Hardware>,
    val Sensors: List<Sensor>,
    val PresentMonApps: List<String>,
) {
    @Serializable
    data class Hardware(
        val Name: String,
        val Identifier: String,
        val HardwareType: HardwareType
    )

    @Serializable
    data class Sensor(
        val Name: String,
        val Identifier: String,
        val HardwareIdentifier: String,
        val SensorType: SensorType,
        val Value: Float
    )

    enum class HardwareType(val value: Int) {
        Motherboard(0),
        SuperIO(1),
        Cpu(2),
        Memory(3),
        GpuNvidia(4),
        GpuAmd(5),
        GpuIntel(6),
        Storage(7),
        Network(8),
        Cooler(9),
        EmbeddedController(10),
        Psu(11),
        Battery(12),
        PowerMonitor(13),
        /** Not a backend value; used for anything newer than this app knows. */
        Unknown(-1);

        companion object {
            fun fromValue(value: Int): HardwareType = entries.firstOrNull { it.value == value } ?: Unknown
        }
    }

    enum class SensorType(val value: Int) {
        Voltage(0),
        Current(1),
        Power(2),
        Clock(3),
        Temperature(4),
        Load(5),
        Frequency(6),
        Fan(7),
        Flow(8),
        Control(9),
        Level(10),
        Factor(11),
        Data(12),
        SmallData(13),
        Throughput(14),
        TimeSpan(15),
        Timing(16),
        Energy(17),
        Noise(18),
        Conductivity(19),
        Humidity(20),
        /** Not a backend value; used for anything newer than this app knows. */
        Unknown(-1)
        ;

        companion object {
            fun fromValue(value: Int): SensorType = entries.firstOrNull { it.value == value } ?: Unknown
        }
    }
}

fun HardwareMonitorData.getReading(identifier: String) = Sensors.firstOrNull { it.Identifier == identifier }

val HardwareMonitorData.FPS: Int
    get() = (1000f / (getReading("/presentmon/frametime")?.Value ?: 1f)).toInt()

val HardwareMonitorData.Frametime: Float
    get() = (getReading("/presentmon/frametime")?.Value ?: 0f).coerceAtLeast(0f)

val HardwareMonitorData.FPSAverage: Int
    get() = getReading("/presentmon/fps_avg")?.Value?.toInt() ?: FPS

val HardwareMonitorData.FPS1Low: Int
    get() = getReading("/presentmon/fps_1low")?.Value?.toInt() ?: 0

val HardwareMonitorData.FrametimeAverage: Float
    get() = getReading("/presentmon/frametime_avg")?.Value?.coerceAtLeast(0f) ?: Frametime

/**
 * Physical memory sensor by name. The backend also reports a "Memory Used"
 * sensor for virtual memory (page file included), which is listed first, so
 * the physical "Total Memory" hardware (/ram) is matched explicitly.
 */
fun HardwareMonitorData.ramSensor(name: String): HardwareMonitorData.Sensor? =
    Sensors.firstOrNull { it.HardwareIdentifier.equals("/ram", ignoreCase = true) && it.Name == name }
        ?: Sensors.firstOrNull { it.Name == name }

val HardwareMonitorData.RamUsage: Float
    get() = ramSensor("Memory Used")?.Value?.coerceAtLeast(1f) ?: 1f

val HardwareMonitorData.RamUsagePercent: Float
    get() = RamUsage / (RamUsage + (ramSensor("Memory Available")?.Value?.coerceAtLeast(1f) ?: 1f))