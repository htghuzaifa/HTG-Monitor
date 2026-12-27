namespace HardwareMonitor.PresentMon;

/// <summary>
/// Fixed-capacity ring buffer of frametime samples over a sliding time window.
/// Allocation-free on the per-frame hot path; window statistics are computed
/// only when read (the app polls a few times per second).
/// </summary>
public sealed class FrametimeWindow(Func<long>? clock = null)
{
    private const int Capacity = 2048;
    private const long WindowMs = 5000;

    private readonly float[] _values = new float[Capacity];
    private readonly long[] _timestamps = new long[Capacity];
    private readonly float[] _scratch = new float[Capacity];
    private readonly Func<long> _clock = clock ?? (static () => Environment.TickCount64);

    private int _head; // index of the oldest live entry
    private int _count;
    private double _sum;

    public int Count
    {
        get
        {
            Expire(_clock());
            return _count;
        }
    }

    /// <summary>Record one frametime sample in milliseconds.</summary>
    public void Add(float frametimeMs)
    {
        var now = _clock();
        Expire(now);

        if (_count == Capacity)
        {
            // more frames than capacity inside the window (extreme framerates):
            // drop the oldest sample so the window always holds the newest data
            _sum -= _values[_head];
            _head = (_head + 1) % Capacity;
            _count--;
        }

        var tail = (_head + _count) % Capacity;
        _values[tail] = frametimeMs;
        _timestamps[tail] = now;
        _sum += frametimeMs;
        _count++;
    }

    /// <summary>Mean frametime in milliseconds over the live window; 0 when empty.</summary>
    public double AverageMs()
    {
        Expire(_clock());
        return _count == 0 ? 0 : _sum / _count;
    }

    /// <summary>
    /// Mean of the worst (slowest) <paramref name="percentile"/> fraction of frames,
    /// in milliseconds. With percentile 0.01 this is the frametime whose inverse
    /// is the classic "1% low" FPS. Always considers at least one frame.
    /// </summary>
    public double WorstPercentileAverageMs(double percentile)
    {
        var n = Expire(_clock());
        if (n == 0) return 0;

        var worstCount = Math.Max(1, (int)Math.Ceiling(n * percentile));
        for (var i = 0; i < n; i++)
        {
            _scratch[i] = _values[(_head + i) % Capacity];
        }

        Array.Sort(_scratch, 0, n);

        double total = 0;
        for (var i = n - worstCount; i < n; i++)
        {
            total += _scratch[i];
        }
        return total / worstCount;
    }

    private int Expire(long now)
    {
        var cutoff = now - WindowMs;
        while (_count > 0 && _timestamps[_head] <= cutoff)
        {
            _sum -= _values[_head];
            _head = (_head + 1) % Capacity;
            _count--;
        }
        return _count;
    }
}
