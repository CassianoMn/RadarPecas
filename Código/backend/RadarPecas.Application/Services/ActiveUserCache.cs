using System.Collections.Concurrent;

namespace RadarPecas.Application.Services;

/// <summary>
/// Cache leve em memória para validar rapidamente usuários ativos no JWT sem consultar o banco em toda requisição.
/// Invalidado imediatamente na exclusão de conta.
/// </summary>
public sealed class ActiveUserCache
{
    private const int MaxEntries = 4096;
    private static readonly TimeSpan Ttl = TimeSpan.FromMinutes(2);
    private readonly ConcurrentDictionary<Guid, long> _validUntilTicks = new();

    public bool IsKnownActive(Guid userId) =>
        _validUntilTicks.TryGetValue(userId, out var expiresTicks) && expiresTicks > DateTime.UtcNow.Ticks;

    public void MarkActive(Guid userId)
    {
        if (_validUntilTicks.Count >= MaxEntries)
            _validUntilTicks.Clear();

        _validUntilTicks[userId] = DateTime.UtcNow.Add(Ttl).Ticks;
    }

    public void Invalidate(Guid userId) => _validUntilTicks.TryRemove(userId, out _);
}
