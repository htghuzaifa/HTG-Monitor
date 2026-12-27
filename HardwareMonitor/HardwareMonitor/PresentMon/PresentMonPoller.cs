using System.Diagnostics;
using System.Globalization;
using LibreHardwareMonitor.Hardware;
using Microsoft.Extensions.Logging;

// ReSharper disable FieldCanBeMadeReadOnly.Local
#pragma warning disable CS8618 // Non-nullable field must contain a non-null value when exiting constructor. Consider adding the 'required' modifier or declaring as nullable.

namespace HardwareMonitor.PresentMon;

public class PresentMonPoller(ILogger logger)
{
    private const string NO_SELECTED_APP = "NONE";

    private bool _headerParsed;
    private int _appIndex;
    private int _frametimeIndex = 9;
    private int _gpuTimeIndex = 13;
    private int _displayedIndex = 17;

    private IHardware _hardware = new PresentMonHardware();
    public PresentMonSensor Displayed { get; private set; }
    public PresentMonSensor Presented { get; private set; }
    public PresentMonSensor Frametime { get; private set; }
    public PresentMonSensor AvgFps { get; private set; }
    public PresentMonSensor Fps1Low { get; private set; }
    public PresentMonSensor AvgFrametime { get; private set; }
    public HashSet<string> CurrentApps { get; private set; }

    public Action OnUpdateApps;

    private readonly FrametimeWindow _frametimeWindow = new();
    private long _lastStatsMs;

    private Process _process;
    private CultureInfo _cultureInfo = (CultureInfo)CultureInfo.CurrentCulture.Clone();

    private string _currentSelectedApp = NO_SELECTED_APP;

    public async void Start(CancellationToken stoppingToken)
    {
        _cultureInfo.NumberFormat.NumberDecimalSeparator = ".";

        Displayed = new PresentMonSensor(_hardware, "displayed", 0, "Displayed Frames");
        Presented = new PresentMonSensor(_hardware, "presented", 1, "Presented Frames");
        Frametime = new PresentMonSensor(_hardware, "frametime", 2, "Frametime");
        AvgFps = new PresentMonSensor(_hardware, "fps_avg", 3, "Average FPS");
        Fps1Low = new PresentMonSensor(_hardware, "fps_1low", 4, "1% Low FPS");
        AvgFrametime = new PresentMonSensor(_hardware, "frametime_avg", 5, "Average Frametime");
        CurrentApps = [];

        using var reader = new StreamReader(Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "ignored-processes.txt"));
        var text = (await reader.ReadToEndAsync())
            .Split("\n", StringSplitOptions.RemoveEmptyEntries)
            .Select(x => $"--exclude {x.Trim()}");
        var filteredApps = string.Join(" ", text);

        await TerminateCurrentPresentMon();
        var processStartInfo = new ProcessStartInfo
        {
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            UseShellExecute = false,
            FileName = "presentmon.exe",
            Arguments =
                $"--stop_existing_session --no_console_stats --output_stdout --v2_metrics --session_name HardwareMonitor {filteredApps}",
        };
        logger.LogInformation("Starting PresentMon process with {Arguments}", processStartInfo.Arguments);

        _process = new Process();
        _process.StartInfo = processStartInfo;
        _process.OutputDataReceived += (sender, args) => ParseData(args.Data);
        _process.ErrorDataReceived += (sender, args) => logger.LogError(args.Data);

        _process.Start();
        _process.BeginOutputReadLine();
        _process.BeginErrorReadLine();

        _ = ClearCurrentAppsAsync(stoppingToken);
        await _process.WaitForExitAsync(stoppingToken);
    }

    public void Stop()
    {
        _process.Kill(true);
    }

    private void ParseData(string? argsData)
    {
        if (argsData == null) return;

        var parts = argsData.Split(',');
        if (parts.Length < 2) return;

        if (IsHeader(parts))
        {
            ParseHeader(parts);
            return;
        }

        if (!_headerParsed)
        {
            _appIndex = 0;
            _headerParsed = true;
        }

        if (parts.Length <= Math.Max(_frametimeIndex, Math.Max(_gpuTimeIndex, _displayedIndex))) return;

        CurrentApps.Add(parts[_appIndex]);

        if (_currentSelectedApp != NO_SELECTED_APP && _currentSelectedApp != parts[_appIndex])
        {
            return;
        }

        if (float.TryParse(parts[_frametimeIndex], NumberStyles.Any, _cultureInfo, out var frametime))
        {
            Frametime.Value = frametime;
            _frametimeWindow.Add(frametime);

            // window statistics change slowly: recompute at most ~5x per second,
            // never per frame, so the percentile sort costs nothing at high fps
            var now = Environment.TickCount64;
            if (now - _lastStatsMs >= 200)
            {
                _lastStatsMs = now;
                UpdateWindowSensors();
            }
        }

        if (float.TryParse(parts[_gpuTimeIndex], NumberStyles.Any, _cultureInfo, out var gpuTime))
        {
            Presented.Value = gpuTime;
        }

        if (float.TryParse(parts[_displayedIndex], NumberStyles.Any, _cultureInfo, out var displayed))
        {
            Displayed.Value = displayed;
        }
    }

    private void UpdateWindowSensors()
    {
        var averageMs = _frametimeWindow.AverageMs();
        AvgFrametime.Value = (float)averageMs;
        AvgFps.Value = averageMs > 0 ? (float)(1000.0 / averageMs) : 0;

        var worstMs = _frametimeWindow.WorstPercentileAverageMs(0.01);
        Fps1Low.Value = worstMs > 0 ? (float)(1000.0 / worstMs) : 0;
    }

    private static bool IsHeader(string[] parts)
    {
        return parts[0].Trim().Equals("Application", StringComparison.OrdinalIgnoreCase)
               && !long.TryParse(parts[1].Trim(), out _);
    }

    private void ParseHeader(string[] parts)
    {
        var columns = new Dictionary<string, int>(StringComparer.OrdinalIgnoreCase);
        for (var i = 0; i < parts.Length; i++)
        {
            columns[parts[i].Trim()] = i;
        }

        if (!columns.TryGetValue("Application", out _appIndex)) return;

        if (columns.TryGetValue("FrameTime", out var frametime))
        {
            _frametimeIndex = frametime;
        }
        else if (columns.TryGetValue("MsBetweenPresents", out frametime))
        {
            _frametimeIndex = frametime;
        }

        if (columns.TryGetValue("GPUTime", out var gpuTime))
        {
            _gpuTimeIndex = gpuTime;
        }
        else if (columns.TryGetValue("MsGPUTime", out gpuTime))
        {
            _gpuTimeIndex = gpuTime;
        }

        if (columns.TryGetValue("DisplayedTime", out var displayed))
        {
            _displayedIndex = displayed;
        }
        else if (columns.TryGetValue("MsBetweenDisplayChange", out displayed))
        {
            _displayedIndex = displayed;
        }

        _headerParsed = true;
    }

    public void SetSelectedApp(string appName)
    {
        if (appName == "Auto")
        {
            _currentSelectedApp = NO_SELECTED_APP;
            return;
        }

        _currentSelectedApp = appName;
    }

    private async Task TerminateCurrentPresentMon()
    {
        var processStartInfo = new ProcessStartInfo
        {
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            UseShellExecute = false,
            FileName = "presentmon.exe",
            Arguments =
                $"--terminate_existing_session --no_console_stats --output_stdout --session_name HardwareMonitor",
        };
        logger.LogInformation("Starting PresentMon process with {Arguments}", processStartInfo.Arguments);

        var process = new Process();
        process.StartInfo = processStartInfo;
        process.Start();
        await process.WaitForExitAsync();
    }

    private async Task ClearCurrentAppsAsync(CancellationToken cancellationToken)
    {
        if (cancellationToken.IsCancellationRequested) return;
        await Task.Delay(10_000, cancellationToken);
        OnUpdateApps?.Invoke();
        CurrentApps.Clear();
        _ = ClearCurrentAppsAsync(cancellationToken);
    }
}