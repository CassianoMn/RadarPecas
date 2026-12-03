using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Application.Services;

public class EstatisticaService : IEstatisticaService
{
    private readonly IApplicationDbContext _context;

    public EstatisticaService(IApplicationDbContext context)
    {
        _context = context;
    }

    public Task RegistrarVisualizacaoAsync(Guid estoqueId, CancellationToken cancellationToken = default) =>
        RegistrarInteracaoAsync(estoqueId, incrementoVisualizacoes: 1, incrementoCliques: 0, cancellationToken);

    public Task RegistrarCliqueAsync(Guid estoqueId, CancellationToken cancellationToken = default) =>
        RegistrarInteracaoAsync(estoqueId, incrementoVisualizacoes: 0, incrementoCliques: 1, cancellationToken);

    private async Task RegistrarInteracaoAsync(
        Guid estoqueId,
        int incrementoVisualizacoes,
        int incrementoCliques,
        CancellationToken cancellationToken)
    {
        if (_context.IsRelationalDatabase)
        {
            // Comando atômico único: verifica oferta ativa + upsert em UTC sem TOCTOU nem 2º roundtrip.
            var sql = incrementoCliques > 0
                ? """
                  INSERT INTO estatisticas_oferta (id, estoque_loja_id, visualizacoes, cliques, data_registro)
                  SELECT gen_random_uuid(), e.id, 1, 1, (CURRENT_TIMESTAMP AT TIME ZONE 'UTC')::date
                  FROM estoque_loja e
                  INNER JOIN lojas l ON l.id = e.loja_id
                  WHERE e.id = {0} AND l.ativa = TRUE
                  ON CONFLICT (estoque_loja_id, data_registro)
                  DO UPDATE SET cliques = estatisticas_oferta.cliques + 1;
                  """
                : """
                  INSERT INTO estatisticas_oferta (id, estoque_loja_id, visualizacoes, cliques, data_registro)
                  SELECT gen_random_uuid(), e.id, 1, 0, (CURRENT_TIMESTAMP AT TIME ZONE 'UTC')::date
                  FROM estoque_loja e
                  INNER JOIN lojas l ON l.id = e.loja_id
                  WHERE e.id = {0} AND l.ativa = TRUE
                  ON CONFLICT (estoque_loja_id, data_registro)
                  DO UPDATE SET visualizacoes = estatisticas_oferta.visualizacoes + 1;
                  """;

            await _context.ExecuteSqlRawAsync(sql, estoqueId);
            return;
        }

        if (!await _context.EstoqueLojas.AsNoTracking().AnyAsync(e => e.Id == estoqueId && e.Loja != null && e.Loja.Ativa, cancellationToken))
            return;

        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        var registro = await _context.EstatisticasOferta
            .FirstOrDefaultAsync(e => e.EstoqueLojaId == estoqueId && e.DataRegistro == hoje, cancellationToken);

        if (registro is null)
        {
            await _context.EstatisticasOferta.AddAsync(new Domain.Entities.EstatisticaOferta
            {
                EstoqueLojaId = estoqueId,
                DataRegistro = hoje,
                Visualizacoes = incrementoVisualizacoes > 0 ? incrementoVisualizacoes : 1,
                Cliques = incrementoCliques,
            }, cancellationToken);
        }
        else
        {
            registro.Visualizacoes += incrementoVisualizacoes;
            registro.Cliques += incrementoCliques;
        }

        await _context.SaveChangesAsync(cancellationToken);
    }
}
