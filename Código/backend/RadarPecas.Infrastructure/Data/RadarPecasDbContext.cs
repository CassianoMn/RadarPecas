using System.Linq.Expressions;
using System.Reflection;
using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Infrastructure.Data;

public class RadarPecasDbContext : DbContext, IApplicationDbContext
{
    private const int MaxTermosBusca = 20;

    private static readonly MethodInfo ILikeMethod = typeof(NpgsqlDbFunctionsExtensions).GetMethod(
        nameof(NpgsqlDbFunctionsExtensions.ILike),
        [typeof(DbFunctions), typeof(string), typeof(string), typeof(string)])!;

    private static readonly MethodInfo StringContainsMethod = typeof(string).GetMethod(
        nameof(string.Contains),
        [typeof(string), typeof(StringComparison)])!;

    private sealed class TermoParam(string value)
    {
        public string Value { get; } = value;
    }

    public RadarPecasDbContext(DbContextOptions<RadarPecasDbContext> options) : base(options) { }

    public DbSet<Usuario> Usuarios => Set<Usuario>();
    public DbSet<Loja> Lojas => Set<Loja>();
    public DbSet<ModeloMoto> ModelosMoto => Set<ModeloMoto>();
    public DbSet<GaragemVirtual> GaragemVirtual => Set<GaragemVirtual>();
    public DbSet<Peca> Pecas => Set<Peca>();
    public DbSet<CompatibilidadePecaMoto> CompatibilidadesPecaMoto => Set<CompatibilidadePecaMoto>();
    public DbSet<EstoqueLoja> EstoqueLojas => Set<EstoqueLoja>();
    public DbSet<AvaliacaoLoja> AvaliacoesLoja => Set<AvaliacaoLoja>();
    public DbSet<EstatisticaOferta> EstatisticasOferta => Set<EstatisticaOferta>();

    public bool IsRelationalDatabase => Database.IsRelational();

    public async Task ExecuteInTransactionAsync(Func<CancellationToken, Task> action, CancellationToken cancellationToken = default)
    {
        if (!Database.IsRelational())
        {
            await action(cancellationToken);
            return;
        }

        await using var transaction = await Database.BeginTransactionAsync(cancellationToken);
        await action(cancellationToken);
        await transaction.CommitAsync(cancellationToken);
    }

    public Task ExecuteWithModeloMotoWriteLockAsync(Func<CancellationToken, Task> action, CancellationToken cancellationToken = default) =>
        ExecuteInTransactionAsync(async token =>
        {
            if (Database.IsNpgsql())
                await Database.ExecuteSqlRawAsync("LOCK TABLE modelos_moto IN SHARE ROW EXCLUSIVE MODE", token);
            await action(token);
        }, cancellationToken);

    public Task<int> ExecuteSqlRawAsync(string sql, params object[] parameters) =>
        Database.ExecuteSqlRawAsync(sql, parameters);

    public IQueryable<T> FiltrarPorTexto<T>(IQueryable<T> query, string termo, params Expression<Func<T, string?>>[] campos) =>
        string.IsNullOrWhiteSpace(termo) || campos.Length == 0
            ? query
            : FiltrarPorTermosQualquer(query, [termo.Trim()], campos);

    public IQueryable<T> FiltrarPorTermosQualquer<T>(
        IQueryable<T> query,
        IReadOnlyCollection<string> termos,
        params Expression<Func<T, string?>>[] campos)
    {
        var termosLimpos = termos
            .Where(t => !string.IsNullOrWhiteSpace(t))
            .Select(t => t.Trim())
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .Take(MaxTermosBusca)
            .ToArray();

        if (termosLimpos.Length == 0 || campos.Length == 0) return query;

        var useNpgsql = Database.IsNpgsql();
        var param = Expression.Parameter(typeof(T), "x");
        var efFunctions = Expression.Property(null, typeof(EF), nameof(EF.Functions));
        var escapeChar = Expression.Constant("\\");
        var nullString = Expression.Constant(null, typeof(string));
        var ignoreCase = Expression.Constant(StringComparison.OrdinalIgnoreCase);

        // Pré-substitui parâmetros de cada campo uma única vez e parametriza os termos via TermoParam (reuso de plano EF/SQL)
        var bodies = campos.Select(c => new ParameterReplacer(c.Parameters[0], param).Visit(c.Body)!).ToArray();
        Expression? combined = null;

        foreach (var termo in termosLimpos)
        {
            var valorParam = Expression.Property(
                Expression.Constant(new TermoParam(useNpgsql ? $"%{EscapeLike(termo)}%" : termo)),
                nameof(TermoParam.Value));

            foreach (var body in bodies)
            {
                Expression match = useNpgsql
                    ? Expression.Call(ILikeMethod, efFunctions, body, valorParam, escapeChar)
                    : Expression.Call(body, StringContainsMethod, valorParam, ignoreCase);

                var guarded = Expression.AndAlso(Expression.NotEqual(body, nullString), match);
                combined = combined == null ? guarded : Expression.OrElse(combined, guarded);
            }
        }

        return combined == null ? query : query.Where(Expression.Lambda<Func<T, bool>>(combined, param));
    }

    private static string EscapeLike(string value) =>
        value.Replace("\\", "\\\\").Replace("%", "\\%").Replace("_", "\\_");

    private sealed class ParameterReplacer(ParameterExpression from, ParameterExpression to) : ExpressionVisitor
    {
        protected override Expression VisitParameter(ParameterExpression node) =>
            node == from ? to : base.VisitParameter(node);
    }

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        base.OnModelCreating(modelBuilder);

        modelBuilder.Entity<Usuario>(e =>
        {
            e.ToTable("usuarios");
            e.Property(p => p.Id).HasDefaultValueSql("gen_random_uuid()");
            e.Property(p => p.Nome).HasMaxLength(100).IsRequired();
            e.Property(p => p.Email).HasMaxLength(150).IsRequired();
            e.HasIndex(p => p.Email).IsUnique();
            e.Property(p => p.SenhaHash).HasMaxLength(255).IsRequired();
            e.Property(p => p.TipoUsuario).HasConversion<string>().HasMaxLength(20).IsRequired();
            e.Property(p => p.DataCadastro).HasDefaultValueSql("CURRENT_TIMESTAMP");
        });

        modelBuilder.Entity<Loja>(e =>
        {
            e.ToTable("lojas");
            e.Property(p => p.Id).HasDefaultValueSql("gen_random_uuid()");
            e.Property(p => p.NomeFantasia).HasMaxLength(150).IsRequired();
            e.Property(p => p.Cnpj).HasMaxLength(18);
            e.HasIndex(p => p.Cnpj).IsUnique();
            e.Property(p => p.EnderecoCompleto).IsRequired();
            e.Property(p => p.Latitude).HasPrecision(10, 8).IsRequired();
            e.Property(p => p.Longitude).HasPrecision(11, 8).IsRequired();
            e.Property(p => p.TelefoneContato).HasMaxLength(20);
            e.Property(p => p.EmailContato).HasMaxLength(150);
            e.Property(p => p.HorariosFuncionamento).HasColumnType("jsonb");
            e.Property(p => p.GaleriaFotosUrls).HasColumnType("text[]");
            e.Property(p => p.Ativa).HasDefaultValue(true);
            e.HasOne(p => p.Usuario).WithMany(u => u.Lojas).HasForeignKey(p => p.UsuarioId).OnDelete(DeleteBehavior.Cascade);
        });

        modelBuilder.Entity<ModeloMoto>(e =>
        {
            e.ToTable("modelos_moto");
            e.Property(p => p.Id).ValueGeneratedOnAdd();
            e.Property(p => p.Marca).HasMaxLength(50).IsRequired();
            e.Property(p => p.Modelo).HasMaxLength(100).IsRequired();
        });

        modelBuilder.Entity<GaragemVirtual>(e =>
        {
            e.ToTable("garagem_virtual");
            e.Property(p => p.Id).HasDefaultValueSql("gen_random_uuid()");
            e.Property(p => p.AnoFabricacao).IsRequired();
            e.Property(p => p.Apelido).HasMaxLength(50);
            e.HasOne(p => p.Usuario).WithMany(u => u.MotosGaragem).HasForeignKey(p => p.UsuarioId).OnDelete(DeleteBehavior.Cascade);
            e.HasOne(p => p.ModeloMoto).WithMany(m => m.Garagens).HasForeignKey(p => p.ModeloMotoId).OnDelete(DeleteBehavior.Restrict);
        });

        modelBuilder.Entity<Peca>(e =>
        {
            e.ToTable("pecas");
            e.Property(p => p.Id).ValueGeneratedOnAdd();
            e.Property(p => p.Sku).HasMaxLength(50);
            e.HasIndex(p => p.Sku).IsUnique();
            e.Property(p => p.CodigoEan).HasMaxLength(13);
            e.HasIndex(p => p.CodigoEan).IsUnique();
            e.Property(p => p.Nome).HasMaxLength(150).IsRequired();
            e.Property(p => p.Categoria).HasMaxLength(50).IsRequired();
            e.Property(p => p.Especificacoes).HasColumnType("jsonb");
        });

        modelBuilder.Entity<CompatibilidadePecaMoto>(e =>
        {
            e.ToTable("compatibilidade_peca_moto");
            e.HasKey(p => new { p.PecaId, p.ModeloMotoId });
            e.HasOne(p => p.Peca).WithMany(x => x.Compatibilidades).HasForeignKey(p => p.PecaId).OnDelete(DeleteBehavior.Cascade);
            e.HasOne(p => p.ModeloMoto).WithMany(x => x.Compatibilidades).HasForeignKey(p => p.ModeloMotoId).OnDelete(DeleteBehavior.Cascade);
        });

        modelBuilder.Entity<EstoqueLoja>(e =>
        {
            e.ToTable("estoque_loja");
            e.Property(p => p.Id).HasDefaultValueSql("gen_random_uuid()");
            e.Property(p => p.QuantidadeEstoque).HasDefaultValue(0);
            e.Property(p => p.AlertaEstoqueMinimo).HasDefaultValue(5);
            e.Property(p => p.PrecoVenda).HasPrecision(10, 2).IsRequired();
            e.Property(p => p.EmPromocao).HasDefaultValue(false);
            e.Property(p => p.PrecoPromocional).HasPrecision(10, 2);
            e.Property(p => p.DataAtualizacao).HasDefaultValueSql("CURRENT_TIMESTAMP");
            e.HasOne(p => p.Loja).WithMany(l => l.Estoques).HasForeignKey(p => p.LojaId).OnDelete(DeleteBehavior.Cascade);
            e.HasOne(p => p.Peca).WithMany(x => x.Estoques).HasForeignKey(p => p.PecaId).OnDelete(DeleteBehavior.Restrict);
            e.Ignore(p => p.PrecoEfetivo);
            e.Ignore(p => p.PromocaoAtiva);
        });

        modelBuilder.Entity<AvaliacaoLoja>(e =>
        {
            e.ToTable("avaliacoes_loja");
            e.Property(p => p.Id).HasDefaultValueSql("gen_random_uuid()");
            e.Property(p => p.Nota).IsRequired();
            e.Property(p => p.Recomenda).IsRequired();
            e.Property(p => p.DataAvaliacao).HasDefaultValueSql("CURRENT_TIMESTAMP");
            e.HasOne(p => p.Loja).WithMany(l => l.Avaliacoes).HasForeignKey(p => p.LojaId).OnDelete(DeleteBehavior.Cascade);
            e.HasOne(p => p.Usuario).WithMany(u => u.Avaliacoes).HasForeignKey(p => p.UsuarioId).OnDelete(DeleteBehavior.Cascade);
        });

        modelBuilder.Entity<EstatisticaOferta>(e =>
        {
            e.ToTable("estatisticas_oferta");
            e.Property(p => p.Id).HasDefaultValueSql("gen_random_uuid()");
            e.Property(p => p.Visualizacoes).HasDefaultValue(0);
            e.Property(p => p.Cliques).HasDefaultValue(0);
            e.Property(p => p.DataRegistro).HasDefaultValueSql("CURRENT_DATE");
            e.HasIndex(p => new { p.EstoqueLojaId, p.DataRegistro }).IsUnique();
            e.HasOne(p => p.EstoqueLoja).WithMany(s => s.Estatisticas).HasForeignKey(p => p.EstoqueLojaId).OnDelete(DeleteBehavior.Cascade);
        });
    }
}
