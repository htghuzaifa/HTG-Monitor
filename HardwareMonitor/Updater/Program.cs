using System.Diagnostics;
using System.IO.Compression;

// Replaces an HTG Monitor installation with a downloaded package, then starts
// the app again. Built without a console window so nothing flashes on screen
// during the update. Started by the app itself right before it exits:
//   Updater.exe --package=<zip> --path=<install folder> --pid=<app process>
//                --launch=<launcher exe> --autostart=<true|false>
var arguments = Environment.GetCommandLineArgs();
new Updater().Run(arguments);

class Updater
{
    private const string ServiceName = "svhtgmonitor";
    private static readonly string[] MonitorProcessNames = ["HardwareMonitor", "presentmon"];

    private readonly string _logPath = Path.Combine(Path.GetTempPath(), "htgmonitor-updater.log");

    public void Run(string[] args)
    {
        var options = ParseArguments(args);
        if (!options.TryGetValue("--package", out var package) || !options.TryGetValue("--path", out var installDir))
        {
            Log("no package or path given");
            return;
        }

        var autostart = options.TryGetValue("--autostart", out var autostartValue) &&
                        string.Equals(autostartValue, "true", StringComparison.OrdinalIgnoreCase);
        int.TryParse(options.GetValueOrDefault("--pid"), out var appPid);
        var launcher = options.GetValueOrDefault("--launch", "htgmonitor.exe");
        Log($"updating {installDir} with {package} (pid {appPid}, autostart {autostart})");

        try
        {
            WaitForAppToExit(appPid);
            StopMonitor(installDir, autostart);
            Apply(package, installDir);
            Log("update applied");
        }
        catch (Exception ex)
        {
            Log("update failed: " + ex.Message);
        }
        finally
        {
            StartApp(installDir, launcher, autostart);
        }

        Environment.Exit(0);
    }

    private static Dictionary<string, string> ParseArguments(string[] args)
    {
        var options = new Dictionary<string, string>();
        foreach (var argument in args)
        {
            var separator = argument.IndexOf('=');
            if (separator > 0)
            {
                options[argument[..separator]] = argument[(separator + 1)..];
            }
        }

        return options;
    }

    private static void WaitForAppToExit(int pid)
    {
        if (pid <= 0) return;
        try
        {
            using var process = Process.GetProcessById(pid);
            if (!process.WaitForExit(30000)) throw new TimeoutException("The app did not close in time.");
        }
        catch (ArgumentException)
        {
            // already gone
        }
        catch (Exception)
        {
            // cannot inspect it; give it a moment and let the file retries handle the rest
            Thread.Sleep(2000);
        }
    }

    private void StopMonitor(string installDir, bool autostart)
    {
        if (autostart) Run("sc.exe", $"stop {ServiceName}");

        // The monitor and the frame counter keep their files locked; give them a
        // moment to shut down on their own, then end the ones that are still running.
        for (var attempt = 0; attempt < 15 && StopMonitorProcesses(installDir, kill: false); attempt++)
        {
            Thread.Sleep(1000);
        }

        StopMonitorProcesses(installDir, kill: true);
    }

    private static bool StopMonitorProcesses(string installDir, bool kill)
    {
        var running = false;
        foreach (var name in MonitorProcessNames)
        {
            foreach (var process in Process.GetProcessesByName(name))
            {
                using (process)
                {
                    try
                    {
                        var path = process.MainModule?.FileName;
                        if (path == null || !IsInside(installDir, path)) continue;
                        if (kill) process.Kill(entireProcessTree: true);
                        running = true;
                    }
                    catch (Exception)
                    {
                        // a process that cannot be inspected is not ours to touch
                    }
                }
            }
        }

        return running;
    }

    private static bool IsInside(string folder, string path)
    {
        var root = Path.GetFullPath(folder).TrimEnd(Path.DirectorySeparatorChar) + Path.DirectorySeparatorChar;
        return Path.GetFullPath(path).StartsWith(root, StringComparison.OrdinalIgnoreCase);
    }

    private void Apply(string package, string installDir)
    {
        if (!File.Exists(package)) throw new FileNotFoundException("The update package is missing.", package);

        // A backup left by the previous update is no longer running and can go.
        foreach (var backup in Directory.GetFiles(installDir, "*.bak", SearchOption.AllDirectories))
        {
            try { File.Delete(backup); } catch { }
        }

        var staging = Path.Combine(Path.GetTempPath(), "htgmonitor-update-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(staging);
        try
        {
            ZipFile.ExtractToDirectory(package, staging, overwriteFiles: true);
            var source = FindAppRoot(staging) ?? throw new InvalidDataException("The package does not contain HTG Monitor.");

            // This program is inside the folder being replaced, so it steps aside first.
            var self = Environment.ProcessPath;
            if (self != null && IsInside(installDir, self)) File.Move(self, self + ".bak", overwrite: true);

            CopyDirectory(source, installDir);
        }
        finally
        {
            try { Directory.Delete(staging, recursive: true); } catch { }
        }
    }

    private static string? FindAppRoot(string extracted)
    {
        if (IsAppRoot(extracted)) return extracted;
        return Directory.GetDirectories(extracted).FirstOrDefault(IsAppRoot);
    }

    private static bool IsAppRoot(string folder) => File.Exists(Path.Combine(folder, "app", "htgmonitor.cfg"));

    private static void CopyDirectory(string source, string target)
    {
        Directory.CreateDirectory(target);
        foreach (var file in Directory.GetFiles(source))
        {
            CopyFileWithRetry(file, Path.Combine(target, Path.GetFileName(file)));
        }

        foreach (var directory in GetDirectoriesSafe(source))
        {
            CopyDirectory(directory, Path.Combine(target, Path.GetFileName(directory)));
        }
    }

    private static IEnumerable<string> GetDirectoriesSafe(string folder)
    {
        try { return Directory.GetDirectories(folder); } catch { return []; }
    }

    private static void CopyFileWithRetry(string source, string target)
    {
        // Antivirus scanners and the just-stopped monitor can hold a file briefly.
        for (var attempt = 1; ; attempt++)
        {
            try
            {
                File.Copy(source, target, overwrite: true);
                return;
            }
            catch (IOException) when (attempt < 20)
            {
                Thread.Sleep(500);
            }
            catch (UnauthorizedAccessException) when (attempt < 20)
            {
                Thread.Sleep(500);
            }
        }
    }

    private void StartApp(string installDir, string launcher, bool autostart)
    {
        if (autostart) Run("sc.exe", $"start {ServiceName}");

        var executable = Path.Combine(installDir, launcher);
        try
        {
            Process.Start(new ProcessStartInfo
            {
                FileName = executable,
                WorkingDirectory = installDir,
                Arguments = autostart ? "--autostart" : string.Empty,
                UseShellExecute = true,
            });
            Log("app started");
        }
        catch (Exception ex)
        {
            Log("could not start the app, open " + executable + " by hand: " + ex.Message);
        }
    }

    private static void Run(string fileName, string arguments)
    {
        try
        {
            using var process = Process.Start(new ProcessStartInfo
            {
                FileName = fileName,
                Arguments = arguments,
                CreateNoWindow = true,
                UseShellExecute = false,
            });
            process?.WaitForExit(10000);
        }
        catch (Exception)
        {
            // the service may not exist; the process check below still applies
        }
    }

    private void Log(string message)
    {
        try
        {
            File.AppendAllText(_logPath, $"{DateTime.Now:yyyy-MM-dd HH:mm:ss} {message}{Environment.NewLine}");
        }
        catch
        {
            // logging must never stop the update
        }
    }
}
