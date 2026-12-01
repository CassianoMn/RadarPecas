using Microsoft.EntityFrameworkCore;
using RadarPecas.Infrastructure.Data;

namespace RadarPecas.Tests;

internal static class BancoEmMemoria
{
    public static RadarPecasDbContext Criar()
    {
        var options = new DbContextOptionsBuilder<RadarPecasDbContext>()
            .UseInMemoryDatabase(Guid.NewGuid().ToString())
            .Options;
        return new RadarPecasDbContext(options);
    }
}
