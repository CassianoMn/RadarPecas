import {
  Camera,
  ChevronLeft,
  ChevronRight,
  Download,
  Plus,
  Search,
  SlidersHorizontal,
  Tag,
} from 'lucide-react';
import { SmartImage } from '../../components/SmartImage';
import { Button, TextInput } from '../../components/ui';
import {
  type EstoqueItemExtended,
  type LojistaTab,
  getCategoriaEstoque,
  renderCategoryIcon,
} from './lojistaTypes';

export type FiltroStatusEstoque = 'todos' | 'alto' | 'baixo' | 'zerado' | 'promo';

interface LojistaEstoqueTabProps {
  buscaEstoque: string;
  setBuscaEstoque: (v: string) => void;
  filtroCategoriaEstoque: string;
  setFiltroCategoriaEstoque: (v: string) => void;
  filtroStatusEstoque: FiltroStatusEstoque;
  setFiltroStatusEstoque: (v: FiltroStatusEstoque) => void;
  categoriasDisponiveis: string[];
  estoqueFiltrado: EstoqueItemExtended[];
  estoquePaginado: EstoqueItemExtended[];
  paginaEstoqueSegura: number;
  totalPaginasEstoque: number;
  pageSize: number;
  setPaginaEstoque: React.Dispatch<React.SetStateAction<number>>;
  onExportCsv: () => void;
  onChangeTab: (tab: LojistaTab) => void;
  onQuickUpdateItem: (
    item: EstoqueItemExtended,
    novaQuantidade: number,
    novoPreco: number,
    emPromocao: boolean,
    precoPromocional: number | null,
  ) => Promise<void>;
  onConfigurarOferta: (item: EstoqueItemExtended) => void;
  onEditFoto: (item: EstoqueItemExtended) => void;
}

export function LojistaEstoqueTab({
  buscaEstoque,
  setBuscaEstoque,
  filtroCategoriaEstoque,
  setFiltroCategoriaEstoque,
  filtroStatusEstoque,
  setFiltroStatusEstoque,
  categoriasDisponiveis,
  estoqueFiltrado,
  estoquePaginado,
  paginaEstoqueSegura,
  totalPaginasEstoque,
  pageSize,
  setPaginaEstoque,
  onExportCsv,
  onChangeTab,
  onQuickUpdateItem,
  onConfigurarOferta,
  onEditFoto,
}: LojistaEstoqueTabProps) {
  return (
    <div>
      <div className="lojista-page-header">
        <div>
          <h1 className="lojista-title">Gestão de Estoque</h1>
          <p className="lojista-subtitle">
            Controle completo do seu inventário, preços e disponibilidade.
          </p>
        </div>
        <div className="lojista-page-header-actions">
          <Button
            type="button"
            variant="ghost"
            onClick={onExportCsv}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 8,
              background: 'var(--surface)',
              border: '1px solid var(--border-strong)',
            }}
          >
            <Download size={15} />
            Exportar CSV
          </Button>
          <Button
            type="button"
            onClick={() => onChangeTab('novo-produto')}
            style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}
          >
            <Plus size={16} />
            Novo Produto
          </Button>
        </div>
      </div>

      {/* Barra de Busca e Filtros */}
      <div className="card lojista-card lojista-filter-bar lojista-filter-surface">
        <div className="lojista-filter-search">
          <Search
            size={16}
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
            placeholder="Buscar por nome, código SKU ou moto compatível..."
            value={buscaEstoque}
            onChange={(e) => setBuscaEstoque(e.target.value)}
            style={{ paddingLeft: 38, background: 'var(--surface)' }}
          />
        </div>
        <select
          className="input lojista-filter-select"
          value={filtroCategoriaEstoque}
          onChange={(e) => setFiltroCategoriaEstoque(e.target.value)}
          style={{ background: 'var(--surface)' }}
        >
          <option value="">Todas Categorias</option>
          {categoriasDisponiveis.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>
        <select
          className="input lojista-filter-select"
          value={filtroStatusEstoque}
          onChange={(e) => setFiltroStatusEstoque(e.target.value as FiltroStatusEstoque)}
          style={{ background: 'var(--surface)' }}
        >
          <option value="todos">Status: Todos</option>
          <option value="alto">Estoque Alto (&gt;10)</option>
          <option value="baixo">Estoque Baixo (1-3)</option>
          <option value="zerado">Zerado (0)</option>
          <option value="promo">Em Promoção</option>
        </select>
        <button
          type="button"
          title="Filtros Avançados"
          aria-label="Filtros Avançados"
          className="lojista-square-icon-btn"
        >
          <SlidersHorizontal size={16} />
        </button>
      </div>

      {/* Tabela Completa de Estoque */}
      <div className="card lojista-card" style={{ padding: 0, overflow: 'hidden' }}>
        <div className="lojista-table-scroll lojista-desktop-table">
          <table className="lojista-table">
            <thead>
              <tr className="lojista-table-head">
                <th style={{ padding: '14px 22px' }}>PRODUTO</th>
                <th style={{ padding: '14px 12px' }}>SKU</th>
                <th style={{ padding: '14px 12px' }}>ESTOQUE</th>
                <th style={{ padding: '14px 12px' }}>PREÇO (R$)</th>
                <th style={{ padding: '14px 22px', textAlign: 'right' }}>PROMO / FOTO</th>
              </tr>
            </thead>
            <tbody>
              {estoquePaginado.map((item) => {
                const statusBadge =
                  item.quantidadeEstoque === 0
                    ? { text: 'Zerado', bg: 'var(--border)', color: 'var(--text-secondary)' }
                    : item.quantidadeEstoque <= 3
                      ? { text: 'Baixo', bg: 'var(--danger-bg)', color: 'var(--danger-text)' }
                      : item.quantidadeEstoque > 10
                        ? { text: 'Alto', bg: 'var(--primary-light)', color: 'var(--primary)' }
                        : { text: 'Ok', bg: 'var(--primary-light)', color: 'var(--primary)' };

                return (
                  <tr key={item.id} style={{ borderBottom: '1px solid var(--surface-alt)' }}>
                    <td style={{ padding: '16px 22px' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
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
                          <div style={{ fontWeight: 700, color: 'var(--text)' }}>{item.nomePeca}</div>
                          <div style={{ fontSize: '0.76rem', color: 'var(--text-muted)', marginTop: 2 }}>
                            {item.descricaoCompatibilidade || 'Universal'}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td
                      className="lojista-mono"
                      style={{ padding: '16px 12px', color: 'var(--text-secondary)', fontSize: '0.82rem' }}
                    >
                      {item.sku || `SKU-${item.pecaId}`}
                    </td>
                    <td style={{ padding: '16px 12px' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                        <input
                          key={`qty-${item.id}-${item.quantidadeEstoque}`}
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
                          className={`lojista-qty-input${item.quantidadeEstoque <= 3 ? ' lojista-qty-input--low' : ''}`}
                        />
                        <span
                          className="lojista-pill-badge"
                          style={{ background: statusBadge.bg, color: statusBadge.color }}
                        >
                          {statusBadge.text}
                        </span>
                      </div>
                    </td>
                    <td style={{ padding: '16px 12px' }}>
                      <input
                        key={`price-${item.id}-${item.precoVenda}`}
                        type="number"
                        step="0.01"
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
                    <td style={{ padding: '16px 22px', textAlign: 'right' }}>
                      <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                        {item.emPromocao && item.precoPromocional ? (
                          <span
                            className="lojista-mono"
                            style={{ fontWeight: 800, color: 'var(--primary)' }}
                          >
                            {item.precoPromocional.toFixed(2).replace('.', ',')}
                          </span>
                        ) : (
                          <span className="lojista-mono" style={{ color: 'var(--text-muted)' }}>
                            --
                          </span>
                        )}
                        <button
                          type="button"
                          onClick={() => onConfigurarOferta(item)}
                          title="Configurar oferta"
                          aria-label={`Configurar oferta de ${item.nomePeca}`}
                          className="lojista-promo-cfg-btn"
                        >
                          <Tag size={14} />
                        </button>
                        <button
                          type="button"
                          onClick={() => onEditFoto(item)}
                          title="Alterar foto da peça"
                          aria-label={`Alterar foto de ${item.nomePeca}`}
                          className="lojista-promo-cfg-btn"
                        >
                          <Camera size={14} aria-hidden="true" />
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        {/* Lista em cards para mobile (<= 768px) */}
        <div className="lojista-mobile-cards">
          {estoquePaginado.map((item) => {
            const statusBadge =
              item.quantidadeEstoque === 0
                ? { text: 'Zerado', bg: 'var(--border)', color: 'var(--text-secondary)' }
                : item.quantidadeEstoque <= 3
                  ? { text: 'Baixo', bg: 'var(--danger-bg)', color: 'var(--danger-text)' }
                  : item.quantidadeEstoque > 10
                    ? { text: 'Alto', bg: 'var(--primary-light)', color: 'var(--primary)' }
                    : { text: 'Ok', bg: 'var(--primary-light)', color: 'var(--primary)' };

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
                      {item.sku || `SKU-${item.pecaId}`} • {item.descricaoCompatibilidade || 'Universal'}
                    </div>
                  </div>
                  <span
                    className="lojista-pill-badge"
                    style={{ background: statusBadge.bg, color: statusBadge.color, flexShrink: 0 }}
                  >
                    {statusBadge.text}
                  </span>
                </div>

                <div className="lojista-mobile-item-fields">
                  <label className="lojista-mobile-field">
                    <span className="lojista-mono">Estoque</span>
                    <input
                      key={`mob-qty-${item.id}-${item.quantidadeEstoque}`}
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
                      className={`lojista-qty-input${item.quantidadeEstoque <= 3 ? ' lojista-qty-input--low' : ''}`}
                      style={{ width: '100%' }}
                    />
                  </label>

                  <label className="lojista-mobile-field">
                    <span className="lojista-mono">Preço (R$)</span>
                    <input
                      key={`mob-price-${item.id}-${item.precoVenda}`}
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
                  <div className="lojista-mono" style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                    {item.emPromocao && item.precoPromocional ? (
                      <strong style={{ color: 'var(--primary)' }}>
                        Promo: R$ {item.precoPromocional.toFixed(2).replace('.', ',')}
                      </strong>
                    ) : (
                      <span>Sem promoção</span>
                    )}
                  </div>
                  <div style={{ display: 'flex', gap: 8 }}>
                    <button
                      type="button"
                      onClick={() => onEditFoto(item)}
                      className="lojista-promo-cfg-btn"
                      style={{ gap: 5, fontSize: '0.75rem', fontWeight: 700 }}
                    >
                      <Camera size={14} aria-hidden="true" />
                      <span>Foto</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => onConfigurarOferta(item)}
                      className="lojista-promo-cfg-btn"
                      style={{ gap: 5, fontSize: '0.75rem', fontWeight: 700 }}
                    >
                      <Tag size={14} aria-hidden="true" />
                      <span>Oferta</span>
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>

        <div className="lojista-pagination-bar lojista-mono">
          <span>
            {estoqueFiltrado.length === 0
              ? 'Nenhum produto encontrado'
              : `Mostrando ${(paginaEstoqueSegura - 1) * pageSize + 1}-${Math.min(
                  paginaEstoqueSegura * pageSize,
                  estoqueFiltrado.length,
                )} de ${estoqueFiltrado.length} produtos`}
          </span>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap', justifyContent: 'center' }}>
            <button
              type="button"
              aria-label="Página anterior"
              disabled={paginaEstoqueSegura <= 1}
              onClick={() => setPaginaEstoque((p) => Math.max(1, p - 1))}
              className="lojista-page-btn"
            >
              <ChevronLeft size={14} />
            </button>
            {Array.from({ length: totalPaginasEstoque }, (_, idx) => idx + 1).map((p) => (
              <button
                key={p}
                type="button"
                onClick={() => setPaginaEstoque(p)}
                className={`lojista-page-btn${paginaEstoqueSegura === p ? ' lojista-page-btn--active' : ''}`}
              >
                {p}
              </button>
            ))}
            <button
              type="button"
              aria-label="Próxima página"
              disabled={paginaEstoqueSegura >= totalPaginasEstoque}
              onClick={() => setPaginaEstoque((p) => Math.min(totalPaginasEstoque, p + 1))}
              className="lojista-page-btn"
            >
              <ChevronRight size={14} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
