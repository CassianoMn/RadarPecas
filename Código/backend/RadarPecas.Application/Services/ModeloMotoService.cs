using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class ModeloMotoService : IModeloMotoService
{
    private readonly IApplicationDbContext _context;

    public ModeloMotoService(IApplicationDbContext context)
    {
        _context = context;
    }

    public async Task<ApiResponse<List<ModeloMotoResponse>>> ListarModelosAsync(string? marca = null, string? busca = null, CancellationToken cancellationToken = default)
    {
        var query = _context.ModelosMoto.AsNoTracking().AsQueryable();

        if (!string.IsNullOrWhiteSpace(marca))
        {
            query = query.Where(m => m.Marca.ToLower() == marca.Trim().ToLower());
        }

        if (!string.IsNullOrWhiteSpace(busca))
        {
            query = _context.FiltrarPorTexto(
                query,
                busca,
                m => m.Modelo,
                m => m.Marca);
        }

        var modelos = await query
            .OrderBy(m => m.Marca)
            .ThenBy(m => m.Modelo)
            .Select(m => new ModeloMotoResponse
            {
                Id = m.Id,
                Marca = m.Marca,
                Modelo = m.Modelo,
                AnoInicio = m.AnoInicio,
                AnoFim = m.AnoFim
            })
            .ToListAsync(cancellationToken);

        return ApiResponse<List<ModeloMotoResponse>>.Ok(modelos);
    }

    public async Task<ApiResponse<ModeloMotoResponse>> ObterPorIdAsync(int id, CancellationToken cancellationToken = default)
    {
        var m = await _context.ModelosMoto.AsNoTracking().FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (m == null)
        {
            return ApiResponse<ModeloMotoResponse>.Fail("Modelo de motocicleta não encontrado.");
        }

        var response = new ModeloMotoResponse
        {
            Id = m.Id,
            Marca = m.Marca,
            Modelo = m.Modelo,
            AnoInicio = m.AnoInicio,
            AnoFim = m.AnoFim
        };

        return ApiResponse<ModeloMotoResponse>.Ok(response);
    }

    public async Task<ApiResponse<ModeloMotoResponse>> CriarModeloAsync(CreateModeloMotoRequest request, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(request.Marca) || string.IsNullOrWhiteSpace(request.Modelo))
        {
            return ApiResponse<ModeloMotoResponse>.Fail("Marca e Modelo são obrigatórios.");
        }

        var anoMaximo = DateTime.UtcNow.Year + 2;
        if ((request.AnoInicio.HasValue && (request.AnoInicio < 1950 || request.AnoInicio > anoMaximo)) ||
            (request.AnoFim.HasValue && (request.AnoFim < 1950 || request.AnoFim > anoMaximo)))
        {
            return ApiResponse<ModeloMotoResponse>.Fail($"Os anos do modelo devem estar entre 1950 e {anoMaximo}.");
        }

        if (request.AnoInicio.HasValue && request.AnoFim.HasValue && request.AnoInicio > request.AnoFim)
        {
            return ApiResponse<ModeloMotoResponse>.Fail("O ano de início não pode ser maior que o ano final.");
        }

        var marca = request.Marca.Trim();
        var modeloNome = request.Modelo.Trim();
        var marcaNormalizada = marca.ToLowerInvariant();
        var modeloNormalizado = modeloNome.ToLowerInvariant();

        var jaExistia = false;
        var modelo = new ModeloMoto
        {
            Marca = marca,
            Modelo = modeloNome,
            AnoInicio = request.AnoInicio,
            AnoFim = request.AnoFim
        };

        await _context.ExecuteWithModeloMotoWriteLockAsync(async token =>
        {
            var modelosDaMarca = _context.ModelosMoto.AsNoTracking()
                .Where(m => m.Marca.Trim().ToLower() == marcaNormalizada)
                .OrderBy(m => m.Id);
            var existente = await modelosDaMarca
                .FirstOrDefaultAsync(m => m.Modelo.Trim().ToLower() == modeloNormalizado, token);

            if (existente != null)
            {
                modelo = existente;
                jaExistia = true;
                return;
            }

            modelo.Marca = await modelosDaMarca.Select(m => m.Marca.Trim()).FirstOrDefaultAsync(token) ?? marca;
            await _context.ModelosMoto.AddAsync(modelo, token);
            await _context.SaveChangesAsync(token);
        }, cancellationToken);

        var response = new ModeloMotoResponse
        {
            Id = modelo.Id,
            Marca = modelo.Marca,
            Modelo = modelo.Modelo,
            AnoInicio = modelo.AnoInicio,
            AnoFim = modelo.AnoFim
        };

        return ApiResponse<ModeloMotoResponse>.Ok(response, jaExistia
            ? "Modelo já cadastrado no catálogo."
            : "Modelo de motocicleta cadastrado com sucesso.");
    }

    public async Task<ApiResponse<List<string>>> ListarMarcasAsync(CancellationToken cancellationToken = default)
    {
        var marcas = await _context.ModelosMoto
            .AsNoTracking()
            .Select(m => m.Marca)
            .Distinct()
            .OrderBy(m => m)
            .ToListAsync(cancellationToken);

        return ApiResponse<List<string>>.Ok(marcas);
    }
}
