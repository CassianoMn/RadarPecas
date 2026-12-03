using System.Text;
using Xunit.Sdk;

namespace RadarPecas.Tests.PropertyTesting;

/// <summary>
/// Motor determinístico e enxuto de Property-Based Testing com shrinking básico.
/// Permite reproduzir qualquer falha a partir da seed e do contraexemplo mínimo.
/// </summary>
public static class PropCheck
{
    public const ulong DefaultSeed = 0x2026_1203_CAFE_BABEUL;

    public sealed class Gen
    {
        private ulong _state;

        public Gen(ulong seed) => _state = seed == 0 ? 0x9E3779B97F4A7C15UL : seed;

        public ulong NextU64()
        {
            var z = (_state += 0x9E3779B97F4A7C15UL);
            z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9UL;
            z = (z ^ (z >> 27)) * 0x94D049BB133111EBUL;
            return z ^ (z >> 31);
        }

        public bool Bool() => (NextU64() & 1UL) == 1UL;

        public int Int(int minInclusive, int maxInclusive)
        {
            if (minInclusive >= maxInclusive) return minInclusive;
            var range = (ulong)((long)maxInclusive - minInclusive) + 1UL;
            return (int)(minInclusive + (long)(NextU64() % range));
        }

        public double Double(double min, double max)
        {
            var unit = (NextU64() >> 11) * (1.0 / (1UL << 53));
            return min + (max - min) * unit;
        }

        public decimal Decimal(decimal min, decimal max, int scale = 2)
        {
            var unit = (decimal)((NextU64() >> 11) * (1.0 / (1UL << 53)));
            return Math.Round(min + (max - min) * unit, scale);
        }

        public T Pick<T>(ReadOnlySpan<T> items) => items[Int(0, items.Length - 1)];

        public string StringFrom(string alphabet, int minLen, int maxLen)
        {
            var len = Int(minLen, maxLen);
            var sb = new StringBuilder(len);
            for (var i = 0; i < len; i++)
                sb.Append(alphabet[Int(0, alphabet.Length - 1)]);
            return sb.ToString();
        }

        public string ArbitraryText(int maxLen = 48)
        {
            const string alphabet = "abcXYZ0123456789 áéíóúãõçÁÉÍÓÚ-_,.:;/'\"\\{}[]()<>!@#$%^&*+=?\n\t";
            return StringFrom(alphabet, 0, maxLen);
        }

        public DateOnly Date(int minYear = 2020, int maxYear = 2032)
        {
            var year = Int(minYear, maxYear);
            var month = Int(1, 12);
            var day = Int(1, DateTime.DaysInMonth(year, month));
            return new DateOnly(year, month, day);
        }

        public string ValidCnpj(bool formatted)
        {
            Span<int> d = stackalloc int[14];
            do
            {
                for (var i = 0; i < 12; i++) d[i] = Int(0, 9);
            } while (d[..12].IndexOfAnyExcept(d[0]) < 0);

            int[] m1 = [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
            int[] m2 = [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];

            var sum1 = 0;
            for (var i = 0; i < 12; i++) sum1 += d[i] * m1[i];
            var r1 = sum1 % 11;
            d[12] = r1 < 2 ? 0 : 11 - r1;

            var sum2 = 0;
            for (var i = 0; i < 13; i++) sum2 += d[i] * m2[i];
            var r2 = sum2 % 11;
            d[13] = r2 < 2 ? 0 : 11 - r2;

            var raw = string.Create(14, d.ToArray(), (span, arr) =>
            {
                for (var i = 0; i < 14; i++) span[i] = (char)('0' + arr[i]);
            });
            return formatted
                ? $"{raw[..2]}.{raw[2..5]}.{raw[5..8]}/{raw[8..12]}-{raw[12..14]}"
                : raw;
        }
    }

    public static void ForAll<T>(
        string propertyName,
        Func<Gen, T> generator,
        Action<T> assertion,
        int iterations = 250,
        IEnumerable<T>? edgeCases = null,
        Func<T, IEnumerable<T>>? shrink = null,
        ulong seed = DefaultSeed)
    {
        var idx = 0;
        if (edgeCases is not null)
        {
            foreach (var edge in edgeCases)
            {
                Verify(propertyName, edge, assertion, shrink, seed, $"edge#{idx++}");
            }
        }

        var gen = new Gen(seed);
        for (var i = 0; i < iterations; i++)
        {
            var sample = generator(gen);
            Verify(propertyName, sample, assertion, shrink, seed, $"iter#{i}");
        }
    }

    public static async Task ForAllAsync<T>(
        string propertyName,
        Func<Gen, T> generator,
        Func<T, Task> assertion,
        int iterations = 40,
        IEnumerable<T>? edgeCases = null,
        ulong seed = DefaultSeed)
    {
        var idx = 0;
        if (edgeCases is not null)
        {
            foreach (var edge in edgeCases)
            {
                try { await assertion(edge); }
                catch (Exception ex)
                {
                    throw new XunitException(
                        $"Propriedade '{propertyName}' violada em edge#{idx} (seed=0x{seed:X}). Contraexemplo: {edge}\nErro: {ex.Message}",
                        ex);
                }
                idx++;
            }
        }

        var gen = new Gen(seed);
        for (var i = 0; i < iterations; i++)
        {
            var sample = generator(gen);
            try { await assertion(sample); }
            catch (Exception ex)
            {
                throw new XunitException(
                    $"Propriedade '{propertyName}' violada em iter#{i} (seed=0x{seed:X}). Contraexemplo: {sample}\nErro: {ex.Message}",
                    ex);
            }
        }
    }

    private static void Verify<T>(
        string propertyName,
        T sample,
        Action<T> assertion,
        Func<T, IEnumerable<T>>? shrink,
        ulong seed,
        string tag)
    {
        try
        {
            assertion(sample);
        }
        catch (Exception originalEx)
        {
            var minimal = sample;
            var minimalEx = originalEx;
            if (shrink is not null)
            {
                var improved = true;
                var steps = 0;
                while (improved && steps < 32)
                {
                    improved = false;
                    steps++;
                    foreach (var candidate in shrink(minimal))
                    {
                        try
                        {
                            assertion(candidate);
                        }
                        catch (Exception candidateEx)
                        {
                            minimal = candidate;
                            minimalEx = candidateEx;
                            improved = true;
                            break;
                        }
                    }
                }
            }

            throw new XunitException(
                $"Propriedade '{propertyName}' violada em {tag} (seed=0x{seed:X}). Contraexemplo mínimo: {minimal}\nErro: {minimalEx.Message}",
                minimalEx);
        }
    }
}
