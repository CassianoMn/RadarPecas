import {
  AlertTriangle,
  ChevronRight,
  Clock,
  Search,
  SlidersHorizontal,
  TrendingUp,
} from 'lucide-react';
import { SmartImage } from '../../components/SmartImage';
import { Button, TextInput } from '../../components/ui';
import {
  type ItemMaisProcuradoRegiao,
  type LojistaTab,
} from './lojistaTypes';

export type FiltroProcuradosTab = 'tudo' | 'buscados' | 'tendencias' | 'sem-estoque';

export interface ProcuradoNormalizado extends ItemMaisProcuradoRegiao {
  posicao: number;
  compatibilidade: string;
  buscasUltimos7Dias: number;
  quantidadeMeuEstoque: number;
}

interface LojistaMaisProcuradosTabProps {
  raioProcurados: string;
  setRaioProcurados: (v: string) => void;
  periodoProcurados: string;
  setPeriodoProcurados: (v: string) => void;
  totalBuscasRegiao: number;
  crescimentoMedioRegiao: number;
  motoMaisProcurada: { nome: string; percentual: number };
  horarioPicoCalculado: { faixa: string; dias: string };
  maisProcuradosNormalizados: ProcuradoNormalizado[];
  maisProcuradosFiltrados: ProcuradoNormalizado[];
  filtroProcuradosTab: FiltroProcuradosTab;
  setFiltroProcuradosTab: (tab: FiltroProcuradosTab) => void;
  buscaProcurados: string;
  setBuscaProcurados: (v: string) => void;
  onChangeTab: (tab: LojistaTab) => void;
  onPrefillNovoProduto: (nomePeca: string) => void;
  onCriarOfertaItem?: (item: ProcuradoNormalizado) => void;
}

export function LojistaMaisProcuradosTab({
  raioProcurados,
  setRaioProcurados,
  periodoProcurados,
  setPeriodoProcurados,
  totalBuscasRegiao,
  crescimentoMedioRegiao,
  motoMaisProcurada,
  horarioPicoCalculado,
  maisProcuradosNormalizados,
  maisProcuradosFiltrados,
  filtroProcuradosTab,
  setFiltroProcuradosTab,
  buscaProcurados,
  setBuscaProcurados,
  onChangeTab,
  onPrefillNovoProduto,
  onCriarOfertaItem,
}: LojistaMaisProcuradosTabProps) {
  return (
    <div>
      <div className="lojista-page-header">
        <div>
          <h1 className="lojista-title">Mais Procurados na Região</h1>
          <p className="lojista-subtitle">
            Descubra o que os motociclistas estão buscando perto de você (Raio de {raioProcurados}km)
            nos últimos {periodoProcurados} dias.
          </p>
        </div>
        <div className="lojista-page-header-actions">
          <select
            className="input lojista-header-select"
            value={raioProcurados}
            onChange={(e) => setRaioProcurados(e.target.value)}
          >
            <option value="5">Raio: 5 km</option>
            <option value="15">Raio: 15 km</option>
            <option value="30">Raio: 30 km</option>
          </select>
          <select
            className="input lojista-header-select"
            value={periodoProcurados}
            onChange={(e) => setPeriodoProcurados(e.target.value)}
          >
            <option value="7">Últimos 7 dias</option>
            <option value="15">Últimos 15 dias</option>
            <option value="30">Últimos 30 dias</option>
          </select>
        </div>
      </div>

      {/* 4 KPI Cards de Inteligência Regional */}
      <div className="lojista-kpi-grid">
        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Total de Buscas na Região</span>
            <Search size={15} color="var(--primary)" />
          </div>
          <div className="lojista-kpi-metric-row">
            <span className="lojista-kpi-number" style={{ color: 'var(--text)' }}>
              {totalBuscasRegiao.toLocaleString('pt-BR')}
            </span>
            {crescimentoMedioRegiao > 0 && (
              <span className="lojista-pill-badge lojista-pill-badge--teal">
                +{crescimentoMedioRegiao}%
              </span>
            )}
          </div>
        </div>

        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Motos Mais Buscadas</span>
            <TrendingUp size={15} color="var(--text-muted)" />
          </div>
          <div className="lojista-kpi-metric-row">
            <span
              className="lojista-kpi-number--compact"
              style={{
                color: 'var(--primary)',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                whiteSpace: 'nowrap',
                maxWidth: '100%',
              }}
              title={motoMaisProcurada.nome}
            >
              {motoMaisProcurada.nome}
            </span>
            {motoMaisProcurada.percentual > 0 && (
              <span className="lojista-pill-badge lojista-mono" style={{ background: 'var(--border)', color: 'var(--text-secondary)', borderRadius: 6, flexShrink: 0 }}>
                {motoMaisProcurada.percentual}%
              </span>
            )}
          </div>
        </div>

        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Horário de Pico</span>
            <Clock size={15} color="var(--text-muted)" />
          </div>
          <div className="lojista-kpi-metric-row">
            <span className="lojista-kpi-number--compact" style={{ color: 'var(--text)' }}>
              {horarioPicoCalculado.faixa}
            </span>
            <span className="lojista-pill-badge" style={{ background: 'var(--border)', color: 'var(--text-secondary)', borderRadius: 6, fontWeight: 600 }}>
              {horarioPicoCalculado.dias}
            </span>
          </div>
        </div>

        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Oportunidades Perdidas</span>
            <AlertTriangle size={15} color="var(--accent-red)" />
          </div>
          <div className="lojista-kpi-metric-row">
            <span className="lojista-kpi-number--compact" style={{ color: 'var(--danger-text)' }}>
              {maisProcuradosNormalizados.filter((i) => i.quantidadeMeuEstoque === 0).length} Peças
            </span>
            <span className="lojista-pill-badge lojista-pill-badge--danger" style={{ borderRadius: 6 }}>
              Sem Estoque
            </span>
          </div>
        </div>
      </div>

      {/* Barra de Filtros Mais Procurados */}
      <div className="card lojista-card lojista-ofertas-filterbar">
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          {[
            { id: 'tudo', label: 'Tudo' },
            { id: 'buscados', label: 'Mais Buscados' },
            { id: 'tendencias', label: 'Tendências' },
            { id: 'sem-estoque', label: 'Sem Estoque (Oportunidades)' },
          ].map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setFiltroProcuradosTab(tab.id as FiltroProcuradosTab)}
              className={`lojista-seg-tab${filtroProcuradosTab === tab.id ? ' lojista-seg-tab--active' : ''}`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="lojista-ofertas-search-group">
          <div style={{ position: 'relative', flex: 1, minWidth: 0 }}>
            <Search
              size={15}
              color="var(--text-muted)"
              style={{
                position: 'absolute',
                left: 12,
                top: '50%',
                transform: 'translateY(-50%)',
                pointerEvents: 'none',
              }}
            />
            <TextInput
              placeholder="Filtrar peça ou moto..."
              value={buscaProcurados}
              onChange={(e) => setBuscaProcurados(e.target.value)}
              style={{ paddingLeft: 36, background: 'var(--surface)', height: 36 }}
            />
          </div>
          <button
            type="button"
            className="lojista-square-icon-btn"
            style={{ width: 36, height: 36, borderRadius: 6 }}
            aria-label="Filtros adicionais"
          >
            <SlidersHorizontal size={15} />
          </button>
        </div>
      </div>

      {/* TOP 3 CARDS VISUAIS */}
      <div className="lojista-cards-grid-3">
        {maisProcuradosFiltrados.slice(0, 3).map((item) => {
          const semEstoque = item.quantidadeMeuEstoque === 0;
          const baixoEstoque = item.quantidadeMeuEstoque > 0 && item.quantidadeMeuEstoque <= 3;

          return (
            <div
              key={item.posicao}
              className="card lojista-card"
              style={{
                padding: 0,
                overflow: 'hidden',
                borderColor: semEstoque ? 'var(--danger-border)' : 'var(--border)',
                borderWidth: semEstoque ? '1.5px' : '1px',
                display: 'flex',
                flexDirection: 'column',
              }}
            >
              <div className="lojista-product-banner" style={{ height: 170 }}>
                <SmartImage
                  src={item.fotoPecaUrl}
                  alt={item.nomePeca}
                  width={360}
                  height={170}
                  className="lojista-product-banner-img"
                />
                <span
                  className="lojista-mono"
                  style={{
                    position: 'absolute',
                    top: 12,
                    left: 12,
                    width: 34,
                    height: 34,
                    borderRadius: 8,
                    background: item.posicao === 1 ? 'var(--primary)' : 'var(--text)',
                    color: 'var(--primary-contrast)',
                    display: 'inline-flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    fontWeight: 800,
                    fontSize: '0.88rem',
                    boxShadow: '0 2px 6px rgba(15, 23, 42, 0.2)',
                  }}
                >
                  {item.posicao}º
                </span>

                <div className="lojista-banner-status-pill lojista-mono">
                  <TrendingUp size={13} aria-hidden="true" />
                  <span>+{item.crescimentoPercentual}% em buscas</span>
                </div>
              </div>

              <div style={{ padding: '18px 20px', display: 'flex', flexDirection: 'column', flex: 1 }}>
                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: 8,
                    marginBottom: 8,
                  }}
                >
                  <span
                    className="lojista-mono"
                    style={{
                      fontSize: '0.7rem',
                      fontWeight: 700,
                      color: 'var(--text-muted)',
                      textTransform: 'uppercase',
                      letterSpacing: '0.06em',
                    }}
                  >
                    {item.categoria}
                  </span>
                  <span
                    className="lojista-mono"
                    style={{
                      fontSize: '0.7rem',
                      background: 'var(--surface-alt)',
                      color: 'var(--text-secondary)',
                      padding: '2px 8px',
                      borderRadius: 4,
                      fontWeight: 600,
                      maxWidth: 150,
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {item.compatibilidade}
                  </span>
                </div>

                <strong
                  style={{
                    fontSize: '1.02rem',
                    color: 'var(--text)',
                    lineHeight: 1.35,
                    marginBottom: 14,
                  }}
                >
                  {item.nomePeca}
                </strong>

                <div style={{ marginTop: 'auto', paddingTop: 12, borderTop: '1px solid var(--surface-alt)' }}>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'baseline',
                      marginBottom: 12,
                    }}
                  >
                    <span className="lojista-mono" style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                      Volume de Buscas (7d)
                    </span>
                    <span
                      className="lojista-mono"
                      style={{ fontSize: '1.35rem', fontWeight: 800, color: 'var(--primary)' }}
                    >
                      {item.buscasUltimos7Dias}
                    </span>
                  </div>

                  <div
                    style={{
                      padding: '8px 12px',
                      borderRadius: 8,
                      background: semEstoque || baixoEstoque ? 'var(--danger-bg)' : 'var(--surface-alt)',
                      border:
                        semEstoque || baixoEstoque ? '1px solid var(--danger-border)' : '1px solid var(--border)',
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      flexWrap: 'wrap',
                      gap: 8,
                    }}
                  >
                    <span
                      style={{
                        fontSize: '0.75rem',
                        fontWeight: 700,
                        color: semEstoque || baixoEstoque ? 'var(--danger-text)' : 'var(--primary)',
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: 6,
                      }}
                    >
                      <span
                        style={{
                          width: 7,
                          height: 7,
                          borderRadius: '50%',
                          background: semEstoque || baixoEstoque ? 'var(--accent-red)' : 'var(--primary)',
                        }}
                      />
                      {semEstoque
                        ? 'Sem Estoque (0 un.)'
                        : baixoEstoque
                          ? `Baixo Estoque (${item.quantidadeMeuEstoque} un.)`
                          : `Em Estoque (${item.quantidadeMeuEstoque} un.)`}
                    </span>

                    {semEstoque ? (
                      <button
                        type="button"
                        onClick={() => onPrefillNovoProduto(item.nomePeca)}
                        style={{
                          background: 'var(--primary)',
                          color: 'var(--primary-contrast)',
                          border: 'none',
                          borderRadius: 6,
                          padding: '5px 10px',
                          fontSize: '0.73rem',
                          fontWeight: 700,
                          cursor: 'pointer',
                        }}
                      >
                        + Cadastrar Peça
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          if (baixoEstoque) {
                            onChangeTab('estoque');
                          } else if (onCriarOfertaItem) {
                            onCriarOfertaItem(item);
                          } else {
                            onChangeTab('criar-oferta');
                          }
                        }}
                        style={{
                          background: 'none',
                          border: 'none',
                          color: baixoEstoque ? 'var(--danger-text)' : 'var(--primary)',
                          fontSize: '0.75rem',
                          fontWeight: 700,
                          cursor: 'pointer',
                          display: 'inline-flex',
                          alignItems: 'center',
                          gap: 2,
                        }}
                      >
                        <span>{baixoEstoque ? 'Repor' : 'Criar Oferta'}</span>
                        <ChevronRight size={13} />
                      </button>
                    )}
                  </div>
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Demais Itens no Ranking da Região */}
      {maisProcuradosFiltrados.length > 3 && (
        <div className="card lojista-card" style={{ padding: 0, overflow: 'hidden' }}>
          <div style={{ padding: '14px 20px', background: 'var(--surface-alt)', borderBottom: '1px solid var(--border)' }}>
            <strong className="lojista-mono" style={{ fontSize: '0.88rem', color: 'var(--text-secondary)' }}>
              DEMAIS ITENS NO RANKING REGIONAL
            </strong>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column' }}>
            {maisProcuradosFiltrados.slice(3).map((item) => {
              const semEstoque = item.quantidadeMeuEstoque === 0;
              return (
                <div key={item.posicao} className="lojista-ranking-row">
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12, flex: '1 1 240px', minWidth: 0 }}>
                    <span
                      className="lojista-mono"
                      style={{
                        width: 28,
                        height: 28,
                        borderRadius: 6,
                        background: 'var(--border)',
                        color: 'var(--text-secondary)',
                        display: 'inline-flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        fontWeight: 800,
                        fontSize: '0.78rem',
                        flexShrink: 0,
                      }}
                    >
                      {item.posicao}º
                    </span>
                    <div className="lojista-product-thumb-frame" style={{ width: 40, height: 40 }}>
                      <SmartImage
                        src={item.fotoPecaUrl}
                        alt={item.nomePeca}
                        width={40}
                        height={40}
                        style={{ width: '100%', height: '100%', objectFit: 'contain' }}
                      />
                    </div>
                    <div style={{ minWidth: 0, flex: 1 }}>
                      <strong
                        style={{
                          display: 'block',
                          fontSize: '0.92rem',
                          color: 'var(--text)',
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {item.nomePeca}
                      </strong>
                      <div
                        style={{
                          fontSize: '0.78rem',
                          color: 'var(--text-muted)',
                          marginTop: 2,
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap',
                        }}
                        title={`${item.categoria} • Compatível: ${item.compatibilidade}`}
                      >
                        {item.categoria} • Compatível: {item.compatibilidade}
                      </div>
                    </div>
                  </div>

                  <div className="lojista-ranking-right">
                    <div className="lojista-ranking-stats">
                      <strong className="lojista-mono" style={{ color: 'var(--primary)', fontSize: '0.95rem' }}>
                        {item.buscasUltimos7Dias} buscas
                      </strong>
                      <div
                        className="lojista-mono"
                        style={{ fontSize: '0.73rem', color: 'var(--primary)', fontWeight: 700 }}
                      >
                        +{item.crescimentoPercentual}% (7d)
                      </div>
                    </div>

                    <span
                      className={`lojista-pill-badge ${semEstoque ? 'lojista-pill-badge--danger' : 'lojista-pill-badge--teal'}`}
                    >
                      {semEstoque
                        ? 'Sem Estoque (0 un.)'
                        : `Em Estoque (${item.quantidadeMeuEstoque} un.)`}
                    </span>

                    {semEstoque ? (
                      <Button
                        type="button"
                        onClick={() => onPrefillNovoProduto(item.nomePeca)}
                        style={{ padding: '6px 12px', fontSize: '0.78rem' }}
                      >
                        + Cadastrar Peça
                      </Button>
                    ) : (
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() =>
                          onCriarOfertaItem ? onCriarOfertaItem(item) : onChangeTab('criar-oferta')
                        }
                        style={{ padding: '6px 12px', fontSize: '0.78rem' }}
                      >
                        Criar Oferta
                      </Button>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
