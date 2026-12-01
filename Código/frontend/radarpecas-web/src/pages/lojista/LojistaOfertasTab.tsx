import {
  AlertTriangle,
  Camera,
  Clock,
  Eye,
  MousePointerClick,
  Pencil,
  Search,
  SlidersHorizontal,
  Tag,
  Trash2,
} from 'lucide-react';
import { SmartImage } from '../../components/SmartImage';
import { Button, TextInput } from '../../components/ui';
import { formatMoneyBR } from '../../lib/formatters';
import {
  type DashboardLojistaResponse,
  type EstoqueItemExtended,
  type LojistaTab,
  getCategoriaEstoque,
} from './lojistaTypes';

export type FiltroOfertasTab = 'todas' | 'populares' | 'finalizando';

interface LojistaOfertasTabProps {
  dashboard: DashboardLojistaResponse | null;
  ofertasAtivasList: EstoqueItemExtended[];
  ofertasExpirandoEmBreve: number;
  filtroOfertasTab: FiltroOfertasTab;
  setFiltroOfertasTab: (tab: FiltroOfertasTab) => void;
  buscaOfertas: string;
  setBuscaOfertas: (v: string) => void;
  onChangeTab: (tab: LojistaTab) => void;
  onEditOferta: (oferta: EstoqueItemExtended, precoPromo: number) => void;
  onEncerrarOferta: (oferta: EstoqueItemExtended) => Promise<void>;
  onEditFoto: (item: EstoqueItemExtended) => void;
}

function formatarVigenciaOferta(dataFimPromocao?: string | null): {
  texto: string;
  expirando: boolean;
} {
  if (!dataFimPromocao) {
    return { texto: 'Oferta ativa', expirando: false };
  }

  const fim = new Date(dataFimPromocao);
  if (Number.isNaN(fim.getTime())) {
    return { texto: 'Oferta ativa', expirando: false };
  }

  const fimDia = new Date(fim.getTime());
  if (/^\d{4}-\d{2}-\d{2}$/.test(dataFimPromocao.trim())) {
    fimDia.setHours(23, 59, 59, 999);
  }

  const diffHoras = Math.ceil((fimDia.getTime() - Date.now()) / (1000 * 60 * 60));
  if (diffHoras <= 0) {
    return { texto: 'Expira hoje', expirando: true };
  }
  if (diffHoras <= 48) {
    return {
      texto: `Expira em ${diffHoras} ${diffHoras === 1 ? 'hora' : 'horas'}`,
      expirando: true,
    };
  }

  const diffDias = Math.ceil(diffHoras / 24);
  return {
    texto: `Expira em ${diffDias} ${diffDias === 1 ? 'dia' : 'dias'}`,
    expirando: false,
  };
}

export function LojistaOfertasTab({
  dashboard,
  ofertasAtivasList,
  ofertasExpirandoEmBreve,
  filtroOfertasTab,
  setFiltroOfertasTab,
  buscaOfertas,
  setBuscaOfertas,
  onChangeTab,
  onEditOferta,
  onEncerrarOferta,
  onEditFoto,
}: LojistaOfertasTabProps) {
  return (
    <div>
      <div className="lojista-page-header">
        <div>
          <h1 className="lojista-title">Ofertas Ativas</h1>
          <p className="lojista-subtitle">
            Promova peças do seu estoque e atraia mais motociclistas pelo Radar.
          </p>
        </div>
        <Button
          type="button"
          onClick={() => onChangeTab('criar-oferta')}
          className="lojista-header-cta"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8,
            padding: '10px 18px',
          }}
        >
          <Tag size={16} />
          + Criar Nova Oferta
        </Button>
      </div>

      {/* 4 KPI Cards de Ofertas */}
      <div className="lojista-kpi-grid">
        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Total em Oferta</span>
            <Tag size={15} color="#006375" />
          </div>
          <div style={{ display: 'flex', alignItems: 'baseline', gap: 10, marginTop: 10 }}>
            <span style={{ fontSize: '1.9rem', fontWeight: 800, color: '#0f172a' }}>
              {ofertasAtivasList.length}
            </span>
            <span className="lojista-pill-badge lojista-pill-badge--teal">+3 essa semana</span>
          </div>
        </div>

        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Visualizações (Ofertas)</span>
            <Eye size={15} color="#64748b" />
          </div>
          <div style={{ display: 'flex', alignItems: 'baseline', gap: 10, marginTop: 10 }}>
            <span style={{ fontSize: '1.9rem', fontWeight: 800, color: '#006375' }}>
              {dashboard?.totalVisualizacoesOfertas ??
                ofertasAtivasList.reduce((acc, i) => acc + (i.visualizacoes || 0), 0)}
            </span>
            <span className="lojista-pill-badge lojista-pill-badge--teal">Total Real</span>
          </div>
        </div>

        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Cliques no WhatsApp/Rota</span>
            <MousePointerClick size={15} color="#64748b" />
          </div>
          <div style={{ display: 'flex', alignItems: 'baseline', gap: 10, marginTop: 10 }}>
            <span style={{ fontSize: '1.9rem', fontWeight: 800, color: '#0f172a' }}>
              {dashboard?.totalCliquesOfertas ??
                ofertasAtivasList.reduce((acc, i) => acc + (i.cliques || 0), 0)}
            </span>
            <span className="lojista-pill-badge lojista-pill-badge--teal">Conversões</span>
          </div>
        </div>

        <div className="card lojista-kpi-card">
          <div className="lojista-kpi-header">
            <span>Expirando em Breve</span>
            <AlertTriangle size={15} color="#dc2626" />
          </div>
          <div style={{ display: 'flex', alignItems: 'baseline', gap: 10, marginTop: 10 }}>
            <span style={{ fontSize: '1.9rem', fontWeight: 800, color: '#b91c1c' }}>
              {ofertasExpirandoEmBreve}
            </span>
            <span className="lojista-pill-badge lojista-pill-badge--danger">&lt; 48h</span>
          </div>
        </div>
      </div>

      {/* Barra de Filtros de Ofertas */}
      <div className="card lojista-card lojista-ofertas-filterbar">
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          {[
            { id: 'todas', label: `Todas (${ofertasAtivasList.length})` },
            { id: 'populares', label: 'Mais Populares' },
            { id: 'finalizando', label: 'Finalizando' },
          ].map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setFiltroOfertasTab(tab.id as FiltroOfertasTab)}
              className={`lojista-seg-tab${filtroOfertasTab === tab.id ? ' lojista-seg-tab--active' : ''}`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="lojista-ofertas-search-group">
          <div style={{ position: 'relative', flex: 1, minWidth: 0 }}>
            <Search
              size={15}
              color="#64748b"
              style={{
                position: 'absolute',
                left: 12,
                top: '50%',
                transform: 'translateY(-50%)',
                pointerEvents: 'none',
              }}
            />
            <TextInput
              placeholder="Buscar oferta ativa..."
              value={buscaOfertas}
              onChange={(e) => setBuscaOfertas(e.target.value)}
              style={{ paddingLeft: 36, background: '#ffffff', height: 36 }}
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

      {/* Grid de 3 Colunas com Cards Visuais */}
      {ofertasAtivasList.length === 0 ? (
        <div className="card lojista-card" style={{ padding: 48, textAlign: 'center' }}>
          <Tag size={32} color="#94a3b8" style={{ marginBottom: 10 }} />
          <h3 style={{ marginTop: 0 }}>Nenhuma oferta ativa no momento</h3>
          <p style={{ color: '#64748b', marginBottom: 18 }}>
            Destaque peças do seu estoque para aparecer na aba Explorar Produtos dos motociclistas da sua
            região.
          </p>
          <Button type="button" onClick={() => onChangeTab('criar-oferta')}>
            Criar Primeira Oferta
          </Button>
        </div>
      ) : (
        <div className="lojista-cards-grid-3">
          {ofertasAtivasList.map((oferta) => {
            const precoPromo =
              oferta.precoPromocional ?? Number((oferta.precoVenda * 0.8).toFixed(2));
            const pctDesconto = Math.max(5, Math.round((1 - precoPromo / oferta.precoVenda) * 100));
            const views = oferta.visualizacoes ?? 0;
            const clicks = oferta.cliques ?? 0;
            const convPct = views > 0 ? Math.round((clicks / views) * 100) : 0;
            const vigencia = formatarVigenciaOferta(oferta.dataFimPromocao);

            return (
              <div
                key={oferta.id}
                className="card lojista-card"
                style={{
                  padding: 0,
                  overflow: 'hidden',
                  borderColor: vigencia.expirando ? '#fca5a5' : '#e2e8f0',
                  borderWidth: vigencia.expirando ? '1.5px' : '1px',
                  display: 'flex',
                  flexDirection: 'column',
                }}
              >
                <div className="lojista-product-banner" style={{ height: 170 }}>
                  <SmartImage
                    src={oferta.fotoPecaUrl}
                    alt={oferta.nomePeca}
                    width={360}
                    height={170}
                    className="lojista-product-banner-img"
                  />
                  <span className="lojista-discount-flag lojista-mono">-{pctDesconto}%</span>

                  <div
                    className={`lojista-banner-status-pill lojista-mono${
                      vigencia.expirando ? ' lojista-banner-status-pill--danger' : ''
                    }`}
                  >
                    {vigencia.expirando ? (
                      <AlertTriangle size={13} aria-hidden="true" />
                    ) : (
                      <Clock size={13} aria-hidden="true" />
                    )}
                    <span>{vigencia.texto}</span>
                  </div>
                </div>

                <div
                  style={{
                    padding: '18px 20px',
                    display: 'flex',
                    flexDirection: 'column',
                    flex: 1,
                  }}
                >
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      marginBottom: 6,
                    }}
                  >
                    <span
                      className="lojista-mono"
                      style={{
                        fontSize: '0.72rem',
                        fontWeight: 700,
                        color: '#64748b',
                        textTransform: 'uppercase',
                        letterSpacing: '0.06em',
                      }}
                    >
                      {getCategoriaEstoque(oferta) || 'PEÇAS'}
                    </span>
                    <div style={{ display: 'flex', gap: 4 }}>
                      <button
                        type="button"
                        title="Alterar foto da peça"
                        aria-label={`Alterar foto de ${oferta.nomePeca}`}
                        onClick={() => onEditFoto(oferta)}
                        className="lojista-icon-ghost-btn"
                      >
                        <Camera size={14} aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        title="Editar oferta"
                        aria-label={`Editar oferta de ${oferta.nomePeca}`}
                        onClick={() => onEditOferta(oferta, precoPromo)}
                        className="lojista-icon-ghost-btn"
                      >
                        <Pencil size={14} />
                      </button>
                      <button
                        type="button"
                        title="Encerrar oferta"
                        aria-label={`Encerrar oferta de ${oferta.nomePeca}`}
                        onClick={() => void onEncerrarOferta(oferta)}
                        className="lojista-icon-ghost-btn"
                        style={{ color: '#b91c1c' }}
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  </div>

                  <strong
                    style={{
                      fontSize: '1.02rem',
                      color: '#0f172a',
                      lineHeight: 1.35,
                      marginBottom: 14,
                    }}
                  >
                    {oferta.nomePeca}
                  </strong>

                  <div style={{ marginTop: 'auto' }}>
                    <div
                      className="lojista-mono"
                      style={{
                        fontSize: '0.78rem',
                        color: '#94a3b8',
                        textDecoration: 'line-through',
                      }}
                    >
                      De {formatMoneyBR(oferta.precoVenda)}
                    </div>
                    <div style={{ display: 'flex', alignItems: 'baseline', gap: 6, marginTop: 2 }}>
                      <span style={{ fontSize: '1.45rem', fontWeight: 800, color: '#006375' }}>
                        {formatMoneyBR(precoPromo)}
                      </span>
                      <span
                        className="lojista-mono"
                        style={{ fontSize: '0.75rem', color: '#64748b' }}
                      >
                        à vista
                      </span>
                    </div>
                  </div>

                  <div
                    style={{
                      marginTop: 16,
                      paddingTop: 14,
                      borderTop: '1px solid #f1f5f9',
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                    }}
                  >
                    <div style={{ display: 'flex', gap: 18 }}>
                      <div>
                        <span
                          className="lojista-mono"
                          style={{ display: 'block', fontSize: '0.68rem', color: '#64748b' }}
                        >
                          Visualizações
                        </span>
                        <span
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 5,
                            fontWeight: 700,
                            fontSize: '0.84rem',
                            color: '#0f172a',
                            marginTop: 2,
                          }}
                        >
                          <Eye size={13} color="#64748b" /> {views}
                        </span>
                      </div>
                      <div>
                        <span
                          className="lojista-mono"
                          style={{ display: 'block', fontSize: '0.68rem', color: '#64748b' }}
                        >
                          Cliques
                        </span>
                        <span
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 5,
                            fontWeight: 700,
                            fontSize: '0.84rem',
                            color: '#0f172a',
                            marginTop: 2,
                          }}
                        >
                          <MousePointerClick size={13} color="#64748b" /> {clicks}
                        </span>
                      </div>
                    </div>

                    <span
                      className="lojista-mono"
                      style={{
                        padding: '4px 9px',
                        borderRadius: 6,
                        background: '#c8e6f0',
                        color: '#006375',
                        fontWeight: 800,
                        fontSize: '0.75rem',
                      }}
                    >
                      {convPct}%
                    </span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
