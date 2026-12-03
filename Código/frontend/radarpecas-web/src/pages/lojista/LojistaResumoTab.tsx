import type { CSSProperties } from 'react';
import { AlertTriangle, Camera, ChevronRight, PackageCheck, Plus, Radar, TrendingUp } from 'lucide-react';
import { SmartImage } from '../../components/SmartImage';
import { Button } from '../../components/ui';
import {
  type DashboardLojistaResponse,
  type EstoqueItemExtended,
  type ItemMaisProcuradoRegiao,
  type LojistaTab,
  getCategoriaEstoque,
  renderCategoryIcon,
} from './lojistaTypes';

interface LojistaResumoTabProps {
  dashboard: DashboardLojistaResponse | null;
  estoque: EstoqueItemExtended[];
  ofertasAtivasCount: number;
  maisProcuradosNormalizados: (ItemMaisProcuradoRegiao & {
    posicao: number;
    compatibilidade: string;
    buscasUltimos7Dias: number;
    quantidadeMeuEstoque: number;
  })[];
  onChangeTab: (tab: LojistaTab) => void;
  onExportCsv: () => void;
  onQuickUpdateItem: (
    item: EstoqueItemExtended,
    novaQuantidade: number,
    novoPreco: number,
    emPromocao: boolean,
    precoPromocional: number | null,
  ) => Promise<void>;
  onEditFoto: (item: EstoqueItemExtended) => void;
}

export function LojistaResumoTab({
  dashboard,
  estoque,
  ofertasAtivasCount,
  maisProcuradosNormalizados,
  onChangeTab,
  onExportCsv,
  onQuickUpdateItem,
  onEditFoto,
}: LojistaResumoTabProps) {
  return (
    <div>
      <div className="lojista-page-header">
        <div>
          <h1 className="lojista-title">Dashboard da Loja</h1>
          <p className="lojista-subtitle">
            Gerencie seu inventário e acompanhe tendências da região.
          </p>
        </div>
        <Button
          type="button"
          onClick={() => onChangeTab('novo-produto')}
          className="lojista-header-cta"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8,
            padding: '10px 18px',
          }}
        >
          <Plus size={16} />
          Novo Produto
        </Button>
      </div>

      {/* 4 KPI Cards */}
      <div className="lojista-kpi-grid">
        <div
          className="card lojista-kpi-card stagger-item"
          style={{ '--stagger-index': 0 } as CSSProperties}
        >
          <div className="lojista-kpi-header">
            <span>Total Produtos</span>
            <PackageCheck size={16} color="var(--text-muted)" />
          </div>
          <div className="lojista-kpi-value">
            {dashboard?.totalProdutosCadastrados ?? dashboard?.totalPecasDistintas ?? estoque.length}
          </div>
        </div>

        <div
          className="card lojista-kpi-card stagger-item"
          style={{ '--stagger-index': 1 } as CSSProperties}
        >
          <div className="lojista-kpi-header">
            <span>Itens Baixo Estoque</span>
            <AlertTriangle size={16} color="var(--accent-red)" />
          </div>
          <div className="lojista-kpi-value" style={{ color: 'var(--danger-text)' }}>
            {dashboard?.totalItensEstoqueBaixo ??
              dashboard?.itensEstoqueBaixo ??
              estoque.filter((i) => i.quantidadeEstoque <= 3).length}
          </div>
        </div>

        <div
          className="card lojista-kpi-card stagger-item"
          style={{ '--stagger-index': 2 } as CSSProperties}
        >
          <div className="lojista-kpi-header">
            <span>Buscas no Radar (24h)</span>
            <Radar size={16} color="var(--primary)" />
          </div>
          <div className="lojista-kpi-value" style={{ color: 'var(--primary)' }}>
            {dashboard?.buscasRadar24h ??
              (dashboard?.totalVisualizacoesOfertas ?? 0) + (dashboard?.totalCliquesOfertas ?? 0)}
          </div>
        </div>

        <div
          className="card lojista-kpi-card stagger-item"
          style={{ '--stagger-index': 3 } as CSSProperties}
        >
          <div className="lojista-kpi-header">
            <span>Ofertas Ativas</span>
            <button
              type="button"
              onClick={() => onChangeTab('ofertas')}
              className="lojista-link-btn"
            >
              Gerenciar
            </button>
          </div>
          <div className="lojista-kpi-value">
            {dashboard?.totalOfertasAtivas ?? ofertasAtivasCount}
          </div>
        </div>
      </div>

      {/* Grid Gestão Rápida + Em Alta no Radar */}
      <div className="lojista-split-grid">
        <div className="card lojista-card" style={{ padding: 0, overflow: 'hidden', minWidth: 0 }}>
          <div className="lojista-card-head">
            <strong style={{ fontSize: '1.05rem', color: 'var(--text)' }}>Gestão Rápida</strong>
            <div style={{ display: 'flex', gap: 16 }}>
              <button
                type="button"
                onClick={() => onChangeTab('estoque')}
                className="lojista-muted-mono-btn"
              >
                Filtrar
              </button>
              <button type="button" onClick={onExportCsv} className="lojista-muted-mono-btn">
                Exportar
              </button>
            </div>
          </div>

          {estoque.length === 0 ? (
            <div style={{ padding: 36, textAlign: 'center', color: 'var(--text-muted)' }}>
              Nenhum produto cadastrado ainda. Clique em <strong>+ Novo Produto</strong> para
              começar!
            </div>
          ) : (
            <>
              <div className="lojista-table-scroll lojista-desktop-table">
                <table className="lojista-table">
                  <thead>
                    <tr className="lojista-table-head">
                      <th style={{ padding: '12px 22px' }}>Produto</th>
                      <th style={{ padding: '12px' }}>Estoque</th>
                      <th style={{ padding: '12px' }}>Preço (R$)</th>
                      <th style={{ padding: '12px 22px', textAlign: 'center' }}>Promo</th>
                    </tr>
                  </thead>
                  <tbody>
                    {estoque.slice(0, 5).map((item) => {
                      const isLowStock = item.quantidadeEstoque <= 3;
                      return (
                        <tr key={item.id} style={{ borderBottom: '1px solid var(--surface-alt)' }}>
                          <td style={{ padding: '14px 22px' }}>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                              <button
                                type="button"
                                onClick={() => onEditFoto(item)}
                                title={`Alterar foto de ${item.nomePeca}`}
                                aria-label={`Alterar foto de ${item.nomePeca}`}
                                className="lojista-product-thumb-btn"
                              >
                                {item.fotoPecaUrl ? (
                                  <SmartImage
                                    src={item.fotoPecaUrl}
                                    alt={item.nomePeca}
                                    width={40}
                                    height={40}
                                    style={{ width: '100%', height: '100%', objectFit: 'contain' }}
                                  />
                                ) : (
                                  renderCategoryIcon(getCategoriaEstoque(item), 18)
                                )}
                              </button>
                              <div>
                                <div style={{ fontWeight: 700, color: 'var(--text)' }}>
                                  {item.nomePeca}
                                </div>
                                <div
                                  className="lojista-mono"
                                  style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}
                                >
                                  SKU: {item.sku || `SKU-${item.pecaId}`} •{' '}
                                  {item.descricaoCompatibilidade || 'Universal'}
                                </div>
                              </div>
                            </div>
                          </td>
                          <td style={{ padding: '14px 12px' }}>
                            <input
                              key={`res-qty-${item.id}-${item.quantidadeEstoque}`}
                              type="number"
                              min={0}
                              aria-label={`Quantidade em estoque de ${item.nomePeca}`}
                              defaultValue={item.quantidadeEstoque}
                              onBlur={(e) => {
                                const raw = e.target.value.trim();
                                if (!raw) {
                                  e.target.value = String(item.quantidadeEstoque);
                                  return;
                                }
                                const val = Number(raw);
                                if (Number.isFinite(val) && val >= 0 && val !== item.quantidadeEstoque) {
                                  void onQuickUpdateItem(
                                    item,
                                    val,
                                    item.precoVenda,
                                    item.emPromocao,
                                    item.precoPromocional ?? null,
                                  );
                                }
                              }}
                              className={`lojista-qty-input${isLowStock ? ' lojista-qty-input--low' : ''}`}
                            />
                          </td>
                          <td style={{ padding: '14px 12px' }}>
                            <input
                              key={`res-price-${item.id}-${item.precoVenda}`}
                              type="number"
                              step="0.01"
                              min={0.01}
                              aria-label={`Preço de venda de ${item.nomePeca}`}
                              defaultValue={item.precoVenda}
                              onBlur={(e) => {
                                const raw = e.target.value.trim();
                                if (!raw) {
                                  e.target.value = String(item.precoVenda);
                                  return;
                                }
                                const val = Number(raw);
                                if (Number.isFinite(val) && val > 0 && val !== item.precoVenda) {
                                  void onQuickUpdateItem(
                                    item,
                                    item.quantidadeEstoque,
                                    val,
                                    item.emPromocao,
                                    item.precoPromocional ?? null,
                                  );
                                }
                              }}
                              className="lojista-price-input"
                            />
                          </td>
                          <td style={{ padding: '14px 22px', textAlign: 'center' }}>
                            <button
                              type="button"
                              role="switch"
                              aria-checked={item.emPromocao}
                              aria-label={`Alternar promoção de ${item.nomePeca}`}
                              onClick={() =>
                                void onQuickUpdateItem(
                                  item,
                                  item.quantidadeEstoque,
                                  item.precoVenda,
                                  !item.emPromocao,
                                  item.precoPromocional ?? Number((item.precoVenda * 0.85).toFixed(2)),
                                )
                              }
                              style={{
                                width: 42,
                                height: 22,
                                borderRadius: 999,
                                border: 'none',
                                background: item.emPromocao ? 'var(--primary)' : 'var(--border-strong)',
                                position: 'relative',
                                cursor: 'pointer',
                                transition: 'background 0.2s',
                              }}
                            >
                              <span
                                style={{
                                  position: 'absolute',
                                  top: 3,
                                  left: item.emPromocao ? 23 : 3,
                                  width: 16,
                                  height: 16,
                                  borderRadius: '50%',
                                  background: 'var(--surface)',
                                  transition: 'left 0.2s',
                                }}
                              />
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              <div className="lojista-mobile-cards">
                {estoque.slice(0, 5).map((item) => {
                  const isLowStock = item.quantidadeEstoque <= 3;
                  return (
                    <div key={item.id} className="lojista-mobile-item-card">
                      <div className="lojista-mobile-item-head">
                        <button
                          type="button"
                          onClick={() => onEditFoto(item)}
                          title={`Alterar foto de ${item.nomePeca}`}
                          aria-label={`Alterar foto de ${item.nomePeca}`}
                          className="lojista-product-thumb-btn"
                        >
                          {item.fotoPecaUrl ? (
                            <SmartImage
                              src={item.fotoPecaUrl}
                              alt={item.nomePeca}
                              width={40}
                              height={40}
                              style={{ width: '100%', height: '100%', objectFit: 'contain' }}
                            />
                          ) : (
                            renderCategoryIcon(getCategoriaEstoque(item), 18)
                          )}
                        </button>
                        <div style={{ minWidth: 0, flex: 1 }}>
                          <div style={{ fontWeight: 700, color: 'var(--text)', fontSize: '0.94rem' }}>
                            {item.nomePeca}
                          </div>
                          <div className="lojista-mono" style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>
                            SKU: {item.sku || `SKU-${item.pecaId}`}
                          </div>
                        </div>
                      </div>

                      <div className="lojista-mobile-item-fields">
                        <label className="lojista-mobile-field">
                          <span className="lojista-mono">Estoque</span>
                          <input
                            key={`mob-res-qty-${item.id}-${item.quantidadeEstoque}`}
                            type="number"
                            min={0}
                            defaultValue={item.quantidadeEstoque}
                            onBlur={(e) => {
                              const raw = e.target.value.trim();
                              if (!raw) {
                                e.target.value = String(item.quantidadeEstoque);
                                return;
                              }
                              const val = Number(raw);
                              if (Number.isFinite(val) && val >= 0 && val !== item.quantidadeEstoque) {
                                void onQuickUpdateItem(
                                  item,
                                  val,
                                  item.precoVenda,
                                  item.emPromocao,
                                  item.precoPromocional ?? null,
                                );
                              }
                            }}
                            className={`lojista-qty-input${isLowStock ? ' lojista-qty-input--low' : ''}`}
                            style={{ width: '100%' }}
                          />
                        </label>
                        <label className="lojista-mobile-field">
                          <span className="lojista-mono">Preço (R$)</span>
                          <input
                            key={`mob-res-price-${item.id}-${item.precoVenda}`}
                            type="number"
                            step="0.01"
                            min={0.01}
                            defaultValue={item.precoVenda}
                            onBlur={(e) => {
                              const raw = e.target.value.trim();
                              if (!raw) {
                                e.target.value = String(item.precoVenda);
                                return;
                              }
                              const val = Number(raw);
                              if (Number.isFinite(val) && val > 0 && val !== item.precoVenda) {
                                void onQuickUpdateItem(
                                  item,
                                  item.quantidadeEstoque,
                                  val,
                                  item.emPromocao,
                                  item.precoPromocional ?? null,
                                );
                              }
                            }}
                            className="lojista-price-input"
                            style={{ width: '100%' }}
                          />
                        </label>
                      </div>

                      <div className="lojista-mobile-item-actions">
                        <button
                          type="button"
                          onClick={() => onEditFoto(item)}
                          className="lojista-promo-cfg-btn"
                          style={{ gap: 5, fontSize: '0.75rem', fontWeight: 700 }}
                        >
                          <Camera size={14} aria-hidden="true" />
                          <span>Foto</span>
                        </button>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                          <span className="lojista-mono" style={{ fontSize: '0.75rem', color: 'var(--text-secondary)' }}>
                            Promo
                          </span>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={item.emPromocao}
                            aria-label={`Alternar promoção de ${item.nomePeca}`}
                            onClick={() =>
                              void onQuickUpdateItem(
                                item,
                                item.quantidadeEstoque,
                                item.precoVenda,
                                !item.emPromocao,
                                item.precoPromocional ?? Number((item.precoVenda * 0.85).toFixed(2)),
                              )
                            }
                            style={{
                              width: 42,
                              height: 22,
                              borderRadius: 999,
                              border: 'none',
                              background: item.emPromocao ? 'var(--primary)' : 'var(--border-strong)',
                              position: 'relative',
                              cursor: 'pointer',
                              transition: 'background 0.2s',
                            }}
                          >
                            <span
                              style={{
                                position: 'absolute',
                                top: 3,
                                left: item.emPromocao ? 23 : 3,
                                width: 16,
                                height: 16,
                                borderRadius: '50%',
                                background: 'var(--surface)',
                                transition: 'left 0.2s',
                              }}
                            />
                          </button>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            </>
          )}

          <div
            style={{
              padding: '14px 22px',
              textAlign: 'center',
              borderTop: '1px solid var(--border)',
              background: 'var(--surface)',
            }}
          >
            <button
              type="button"
              onClick={() => onChangeTab('estoque')}
              className="lojista-link-btn"
              style={{ fontSize: '0.82rem' }}
            >
              Ver todo o inventário
            </button>
          </div>
        </div>

        {/* Card Em Alta no Radar (Sua Região) */}
        <div className="card lojista-card lojista-section-card">
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <TrendingUp size={18} color="var(--primary)" />
            <strong style={{ fontSize: '0.98rem', color: 'var(--text)' }}>
              Em Alta no Radar (Sua Região)
            </strong>
          </div>
          <p
            className="lojista-mono"
            style={{ fontSize: '0.78rem', color: 'var(--text-muted)', margin: '6px 0 16px' }}
          >
            Itens mais buscados num raio de 15km
          </p>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {maisProcuradosNormalizados.slice(0, 4).map((rank) => (
              <div key={rank.posicao} className="lojista-mini-rank-row">
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0 }}>
                  <span
                    className="lojista-mono"
                    style={{
                      width: 24,
                      height: 24,
                      borderRadius: '50%',
                      background: rank.posicao === 1 ? 'var(--primary)' : 'var(--border)',
                      color: rank.posicao === 1 ? 'var(--primary-contrast)' : 'var(--text-secondary)',
                      display: 'inline-flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      fontSize: '0.75rem',
                      fontWeight: 800,
                      flexShrink: 0,
                    }}
                  >
                    {rank.posicao}
                  </span>
                  <span
                    style={{
                      fontSize: '0.84rem',
                      fontWeight: 600,
                      color: 'var(--text)',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {rank.nomePeca}
                  </span>
                </div>
                <span
                  className="lojista-mono"
                  style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--primary)', flexShrink: 0 }}
                >
                  {rank.buscasUltimos7Dias} buscas
                </span>
              </div>
            ))}
          </div>

          <button
            type="button"
            onClick={() => onChangeTab('mais-procurados')}
            className="lojista-link-btn"
            style={{
              marginTop: 18,
              width: '100%',
              padding: 8,
              fontSize: '0.8rem',
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: 4,
            }}
          >
            <span>Ver Relatório Completo</span>
            <ChevronRight size={14} />
          </button>
        </div>
      </div>
    </div>
  );
}
