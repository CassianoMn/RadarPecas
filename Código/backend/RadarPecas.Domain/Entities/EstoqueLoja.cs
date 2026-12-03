namespace RadarPecas.Domain.Entities;

public class EstoqueLoja
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid LojaId { get; set; }
    public int PecaId { get; set; }
    public int QuantidadeEstoque { get; set; } = 0;
    public int AlertaEstoqueMinimo { get; set; } = 5;
    public decimal PrecoVenda { get; set; }
    public bool EmPromocao { get; set; } = false;
    public decimal? PrecoPromocional { get; set; }
    public DateOnly? DataInicioPromocao { get; set; }
    public DateOnly? DataFimPromocao { get; set; }
    public DateTime DataAtualizacao { get; set; } = DateTime.UtcNow;

    public virtual Loja? Loja { get; set; }
    public virtual Peca? Peca { get; set; }
    public virtual ICollection<EstatisticaOferta> Estatisticas { get; set; } = new List<EstatisticaOferta>();

    public bool PromocaoAtivaEm(DateOnly data) =>
        EmPromocao &&
        PrecoPromocional.HasValue &&
        (!DataInicioPromocao.HasValue || DataInicioPromocao.Value <= data) &&
        (!DataFimPromocao.HasValue || DataFimPromocao.Value >= data);

    public bool PromocaoAtiva => PromocaoAtivaEm(DateOnly.FromDateTime(DateTime.UtcNow));

    public decimal PrecoEfetivo => PromocaoAtiva ? PrecoPromocional!.Value : PrecoVenda;
}
