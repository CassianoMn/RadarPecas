import { useEffect, useId, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import {
  AlertTriangle,
  Clock,
  Eye,
  ImagePlus,
  Mail,
  MapPin,
  Pencil,
  Phone,
  PlusCircle,
  Power,
  ShieldCheck,
  Store,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { SmartImage } from '../../components/SmartImage';
import { Button, Field, TextInput } from '../../components/ui';
import { DEFAULT_HORARIOS_LOJA, type HorarioDia } from '../../lib/formatters';
import type { User } from '../../auth/AuthContext';
import type { Loja } from '../../types';
import { LojistaGaleriaModal } from './LojistaGaleriaModal';
import { GALERIA_LOJA_MAX_FOTOS } from './lojistaTypes';

interface LojistaPerfilTabProps {
  loja: Loja | null;
  user: User | null;
  editandoPerfil: boolean;
  setEditandoPerfil: React.Dispatch<React.SetStateAction<boolean>>;
  pfNomeFantasia: string;
  setPfNomeFantasia: (v: string) => void;
  pfFotoPerfilUrl: string;
  setPfFotoPerfilUrl: (v: string) => void;
  pfTelefone: string;
  setPfTelefone: (v: string) => void;
  pfEmailContato: string;
  setPfEmailContato: (v: string) => void;
  pfEndereco: string;
  setPfEndereco: (v: string) => void;
  pfHorarios: HorarioDia[];
  setPfHorarios: React.Dispatch<React.SetStateAction<HorarioDia[]>>;
  pfFotos: string[];
  galeriaSaving: boolean;
  pfSaving: boolean;
  lojaActionLoading?: boolean;
  statusLojaAtual: { aberto: boolean; label: string };
  onFotoFileChange: (e: ChangeEvent<HTMLInputElement>) => void;
  onAdicionarFotoGaleria: (fotoUrl: string) => Promise<string | null>;
  onRemoverFotoGaleria: (index: number) => Promise<void>;
  onDesativarLoja?: () => Promise<string | null>;
  onReativarLoja?: () => Promise<string | null>;
  onExcluirLoja?: () => Promise<string | null>;
  onSubmit: (e: FormEvent) => Promise<void>;
}

export function LojistaPerfilTab({
  loja,
  user,
  editandoPerfil,
  setEditandoPerfil,
  pfNomeFantasia,
  setPfNomeFantasia,
  pfFotoPerfilUrl,
  setPfFotoPerfilUrl,
  pfTelefone,
  setPfTelefone,
  pfEmailContato,
  setPfEmailContato,
  pfEndereco,
  setPfEndereco,
  pfHorarios,
  setPfHorarios,
  pfFotos,
  galeriaSaving,
  pfSaving,
  lojaActionLoading = false,
  statusLojaAtual,
  onFotoFileChange,
  onAdicionarFotoGaleria,
  onRemoverFotoGaleria,
  onDesativarLoja = async () => null,
  onReativarLoja = async () => null,
  onExcluirLoja = async () => null,
  onSubmit,
}: LojistaPerfilTabProps) {
  const [modalGaleriaOpen, setModalGaleriaOpen] = useState(false);
  const [fotoAmpliadaIdx, setFotoAmpliadaIdx] = useState<number | null>(null);
  const [modalDesativarOpen, setModalDesativarOpen] = useState(false);
  const [modalExcluirOpen, setModalExcluirOpen] = useState(false);
  const [confirmExcluirChecked, setConfirmExcluirChecked] = useState(false);
  const [acaoLojaErro, setAcaoLojaErro] = useState('');
  const lightboxTitleId = useId();
  const desativarTitleId = useId();
  const excluirTitleId = useId();
  const isPerfilDataUrl = pfFotoPerfilUrl.trim().toLowerCase().startsWith('data:');
  const lojaEstaAtiva = loja?.ativa !== false;

  useEffect(() => {
    if (fotoAmpliadaIdx === null) return undefined;

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setFotoAmpliadaIdx(null);
      }
    }

    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [fotoAmpliadaIdx]);

  useEffect(() => {
    if (fotoAmpliadaIdx !== null && !pfFotos[fotoAmpliadaIdx]) {
      setFotoAmpliadaIdx(null);
    }
  }, [fotoAmpliadaIdx, pfFotos]);

  useEffect(() => {
    if (!modalDesativarOpen && !modalExcluirOpen) return undefined;

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !lojaActionLoading) {
        setModalDesativarOpen(false);
        setModalExcluirOpen(false);
      }
    }

    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [modalDesativarOpen, modalExcluirOpen, lojaActionLoading]);

  async function handleConfirmDesativar() {
    setAcaoLojaErro('');
    const err = await onDesativarLoja();
    if (err) {
      setAcaoLojaErro(err);
    } else {
      setModalDesativarOpen(false);
    }
  }

  async function handleConfirmExcluir() {
    if (!confirmExcluirChecked) {
      setAcaoLojaErro('Confirme que entende que a exclusão da loja é permanente.');
      return;
    }
    setAcaoLojaErro('');
    const err = await onExcluirLoja();
    if (err) {
      setAcaoLojaErro(err);
    } else {
      setModalExcluirOpen(false);
      setConfirmExcluirChecked(false);
    }
  }

  return (
    <div>
      <div className="lojista-page-header">
        <div>
          <h1 className="lojista-title">Perfil da Loja</h1>
          <p className="lojista-subtitle">
            Gerencie as informações públicas da sua loja visíveis para os motociclistas.
          </p>
        </div>
        <Button
          type="button"
          variant={editandoPerfil ? 'ghost' : 'primary'}
          onClick={() => setEditandoPerfil((v) => !v)}
          className="lojista-header-cta"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8,
            padding: '10px 18px',
          }}
        >
          <Pencil size={15} />
          {editandoPerfil ? 'Cancelar Edição' : 'Editar Perfil'}
        </Button>
      </div>

      <div className="lojista-split-grid">
        {/* Card Principal da Loja */}
        <div className="card lojista-card lojista-section-card" style={{ minWidth: 0 }}>
          <div
            style={{
              display: 'flex',
              gap: 22,
              alignItems: 'center',
              flexWrap: 'wrap',
              paddingBottom: 24,
              borderBottom: '1px solid var(--border)',
            }}
          >
            {/* Foto de Perfil */}
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                gap: 8,
                flexShrink: 0,
              }}
            >
              <div className="lojista-avatar-box">
                {pfFotoPerfilUrl || loja?.fotoPerfilUrl ? (
                  <SmartImage
                    src={pfFotoPerfilUrl || loja?.fotoPerfilUrl || ''}
                    alt={loja?.nomeFantasia || 'Foto de Perfil'}
                    width={96}
                    height={96}
                    style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                  />
                ) : (
                  <>
                    <Store size={34} strokeWidth={1.8} />
                    <span
                      className="lojista-mono"
                      style={{
                        fontSize: '0.62rem',
                        fontWeight: 800,
                        letterSpacing: '0.06em',
                        color: 'var(--text-secondary)',
                      }}
                    >
                      OFICIAL
                    </span>
                  </>
                )}
              </div>

              {editandoPerfil && (
                <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', justifyContent: 'center' }}>
                  <label className="lojista-upload-mini-btn" title="Fazer upload de imagem do computador">
                    <Upload size={12} />
                    <span>Upload</span>
                    <input
                      type="file"
                      accept="image/png,image/jpeg,image/webp"
                      onChange={onFotoFileChange}
                      style={{ display: 'none' }}
                    />
                  </label>

                  {(pfFotoPerfilUrl || loja?.fotoPerfilUrl) && (
                    <button
                      type="button"
                      onClick={() => setPfFotoPerfilUrl('')}
                      className="lojista-remove-mini-btn"
                      title="Excluir foto de perfil"
                    >
                      <Trash2 size={12} />
                      <span>Excluir</span>
                    </button>
                  )}
                </div>
              )}
            </div>

            <div style={{ minWidth: 0, flex: 1 }}>
              <h2 style={{ margin: 0, fontSize: '1.5rem', color: 'var(--text)', overflowWrap: 'anywhere' }}>
                {loja?.nomeFantasia || user?.nome}
              </h2>
              <div
                className="lojista-mono"
                style={{ color: 'var(--text-muted)', fontSize: '0.84rem', marginTop: 4, overflowWrap: 'anywhere' }}
              >
                CNPJ: {loja?.cnpj || '12.345.678/0001-90'}
              </div>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginTop: 12 }}>
                <span
                  className={`lojista-pill-badge ${lojaEstaAtiva ? 'lojista-pill-badge--teal' : 'lojista-pill-badge--danger'}`}
                  style={{
                    padding: '4px 10px',
                    fontSize: '0.75rem',
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 5,
                  }}
                >
                  <ShieldCheck size={14} /> {lojaEstaAtiva ? 'Loja Ativa' : 'Loja Desativada'}
                </span>
                <span
                  className="lojista-pill-badge lojista-mono"
                  style={{
                    padding: '4px 10px',
                    background: 'var(--surface-alt)',
                    color: 'var(--text-secondary)',
                    fontSize: '0.75rem',
                    fontWeight: 600,
                  }}
                >
                  Desde 2026
                </span>
              </div>
            </div>
          </div>

          {editandoPerfil ? (
            <form
              onSubmit={onSubmit}
              style={{ marginTop: 22, display: 'flex', flexDirection: 'column', gap: 16 }}
            >
              <Field label="Nome Fantasia da Loja">
                <TextInput
                  required
                  value={pfNomeFantasia}
                  onChange={(e) => setPfNomeFantasia(e.target.value)}
                />
              </Field>
              <Field label="URL da Foto de Perfil (ou use o botão de Upload acima)">
                {isPerfilDataUrl && (
                  <div
                    className="lojista-mono"
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      width: 'fit-content',
                      fontSize: '0.72rem',
                      fontWeight: 700,
                      color: 'var(--primary)',
                      background: 'var(--primary-light)',
                      padding: '3px 9px',
                      borderRadius: 999,
                    }}
                  >
                    Imagem enviada do dispositivo
                  </div>
                )}
                <TextInput
                  type="text"
                  placeholder="https://exemplo.com/foto-loja.jpg ou /seed/..."
                  value={isPerfilDataUrl ? '' : pfFotoPerfilUrl}
                  onChange={(e) => setPfFotoPerfilUrl(e.target.value)}
                />
              </Field>
              <div className="lojista-form-grid-2">
                <Field label="Telefone / WhatsApp">
                  <TextInput
                    value={pfTelefone}
                    onChange={(e) => setPfTelefone(e.target.value)}
                    placeholder="(11) 98765-4321"
                  />
                </Field>
                <Field label="E-mail Comercial">
                  <TextInput
                    type="email"
                    value={pfEmailContato}
                    onChange={(e) => setPfEmailContato(e.target.value)}
                    placeholder="contato@motopecas.com.br"
                  />
                </Field>
              </div>
              <Field label="Endereço Principal Completo">
                <TextInput value={pfEndereco} onChange={(e) => setPfEndereco(e.target.value)} />
              </Field>

              <div
                style={{
                  display: 'flex',
                  justifyContent: 'flex-end',
                  gap: 10,
                  marginTop: 8,
                  flexWrap: 'wrap',
                }}
              >
                <Button type="button" variant="ghost" onClick={() => setEditandoPerfil(false)}>
                  Cancelar
                </Button>
                <Button type="submit" disabled={pfSaving}>
                  {pfSaving ? 'Salvando...' : 'Salvar Alterações'}
                </Button>
              </div>
            </form>
          ) : (
            <div className="lojista-info-grid-2" style={{ marginTop: 24 }}>
              <div>
                <div
                  className="lojista-mono"
                  style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginBottom: 8 }}
                >
                  Endereço Principal
                </div>
                <div style={{ display: 'flex', alignItems: 'flex-start', gap: 10 }}>
                  <MapPin size={18} color="var(--primary)" style={{ flexShrink: 0, marginTop: 2 }} />
                  <div
                    style={{
                      fontWeight: 500,
                      fontSize: '0.92rem',
                      lineHeight: 1.55,
                      color: 'var(--text)',
                      minWidth: 0,
                      overflowWrap: 'anywhere',
                    }}
                  >
                    {loja?.enderecoCompleto ||
                      'Av. dos Bandeirantes, 1450 - Vila Olímpia, São Paulo - SP'}
                  </div>
                </div>
              </div>
              <div>
                <div
                  className="lojista-mono"
                  style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginBottom: 8 }}
                >
                  Contato
                </div>
                <div
                  style={{
                    display: 'flex',
                    flexDirection: 'column',
                    gap: 10,
                    fontSize: '0.92rem',
                    color: 'var(--text)',
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                    <Phone size={16} color="var(--primary)" style={{ flexShrink: 0 }} />
                    <span style={{ minWidth: 0, overflowWrap: 'anywhere' }}>
                      {loja?.telefoneContato || '(11) 98765-4321'} (WhatsApp)
                    </span>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                    <Mail size={16} color="var(--primary)" style={{ flexShrink: 0 }} />
                    <span style={{ minWidth: 0, overflowWrap: 'anywhere' }}>
                      {loja?.emailContato || user?.email || 'contato@motopecas.com.br'}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Card Horário de Funcionamento */}
        <div className="card lojista-card lojista-section-card" style={{ minWidth: 0 }}>
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              marginBottom: 18,
            }}
          >
            <strong style={{ fontSize: '1.05rem', color: 'var(--text)' }}>Horário</strong>
            <Clock size={18} color="var(--text-muted)" />
          </div>

          {editandoPerfil && (
            <div style={{ marginBottom: 14, paddingBottom: 10, borderBottom: '1px solid var(--border)' }}>
              <button
                type="button"
                onClick={() => setPfHorarios(DEFAULT_HORARIOS_LOJA)}
                style={{
                  background: 'var(--surface-alt)',
                  border: '1px solid var(--border-strong)',
                  borderRadius: 6,
                  padding: '6px 10px',
                  fontSize: '0.72rem',
                  color: 'var(--primary)',
                  fontWeight: 700,
                  cursor: 'pointer',
                  maxWidth: '100%',
                  textAlign: 'left',
                  whiteSpace: 'normal',
                }}
              >
                Preencher Padrão Comercial (08h-18h / Sáb até 13h)
              </button>
            </div>
          )}

          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {pfHorarios.map((h, idx) => (
              <div
                key={h.dia}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  fontSize: '0.86rem',
                  flexWrap: 'wrap',
                  gap: 8,
                }}
              >
                <span style={{ color: 'var(--text-secondary)', minWidth: 65, fontWeight: 500 }}>{h.dia}</span>
                {editandoPerfil ? (
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
                    <label
                      style={{
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: 5,
                        fontSize: '0.8rem',
                        cursor: 'pointer',
                      }}
                    >
                      <input
                        type="checkbox"
                        checked={!h.fechado}
                        onChange={(e) => {
                          const next = [...pfHorarios];
                          next[idx] = { ...h, fechado: !e.target.checked };
                          setPfHorarios(next);
                        }}
                      />
                      <span style={{ color: h.fechado ? 'var(--text-muted)' : 'var(--primary)', fontWeight: 600 }}>
                        {h.fechado ? 'Fechado' : 'Aberto'}
                      </span>
                    </label>

                    {!h.fechado && (
                      <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <input
                          type="time"
                          value={h.abre}
                          onChange={(e) => {
                            const next = [...pfHorarios];
                            next[idx] = { ...h, abre: e.target.value };
                            setPfHorarios(next);
                          }}
                          className="lojista-time-input lojista-mono"
                        />
                        <span style={{ color: 'var(--text-muted)', fontSize: '0.75rem' }}>às</span>
                        <input
                          type="time"
                          value={h.fecha}
                          onChange={(e) => {
                            const next = [...pfHorarios];
                            next[idx] = { ...h, fecha: e.target.value };
                            setPfHorarios(next);
                          }}
                          className="lojista-time-input lojista-mono"
                        />
                      </div>
                    )}
                  </div>
                ) : h.fechado ? (
                  <strong className="lojista-mono" style={{ color: 'var(--danger-text)' }}>
                    Fechado
                  </strong>
                ) : (
                  <strong className="lojista-mono" style={{ color: 'var(--text)' }}>
                    {h.abre} - {h.fecha}
                  </strong>
                )}
              </div>
            ))}
          </div>

          <div
            style={{
              marginTop: 20,
              paddingTop: 16,
              borderTop: '1px solid var(--border)',
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              flexWrap: 'wrap',
              gap: 8,
            }}
          >
            <span className="lojista-mono" style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
              Status Atual:
            </span>
            <span
              className={`lojista-pill-badge ${statusLojaAtual.aberto ? 'lojista-pill-badge--teal' : 'lojista-pill-badge--danger'}`}
              style={{
                padding: '4px 10px',
                fontSize: '0.75rem',
                fontWeight: 800,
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
                  background: statusLojaAtual.aberto ? 'var(--primary)' : 'var(--danger-text)',
                }}
              />
              {statusLojaAtual.label}
            </span>
          </div>
        </div>
      </div>

      {/* Galeria da Loja */}
      <div style={{ marginTop: 28 }}>
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: 10,
            marginBottom: 14,
          }}
        >
          <div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
              <strong style={{ fontSize: '1.08rem', color: 'var(--text)' }}>Galeria da Loja</strong>
              <span
                className="lojista-mono"
                style={{ fontSize: '0.76rem', fontWeight: 700, color: 'var(--text-muted)' }}
              >
                ({pfFotos.length}/{GALERIA_LOJA_MAX_FOTOS} fotos)
              </span>
            </div>
            <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginTop: 2 }}>
              Fotos visíveis na página pública da sua loja.
            </div>
          </div>
          <button
            type="button"
            disabled={galeriaSaving || pfFotos.length >= GALERIA_LOJA_MAX_FOTOS}
            onClick={() => setModalGaleriaOpen(true)}
            className="lojista-link-btn"
            style={{
              fontSize: '0.82rem',
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              opacity: galeriaSaving || pfFotos.length >= GALERIA_LOJA_MAX_FOTOS ? 0.55 : 1,
            }}
          >
            <ImagePlus size={15} aria-hidden="true" />
            <span>+ Adicionar Foto</span>
          </button>
        </div>

        {pfFotos.length === 0 && (
          <div className="lojista-gallery-empty">
            Sua loja ainda não possui fotos na galeria. Adicione imagens da fachada, balcão ou
            estoque para exibir aos motociclistas.
          </div>
        )}

        <div className="lojista-gallery-grid">
          {pfFotos.map((fotoUrl, i) => (
            <div key={`${i}-${fotoUrl.slice(0, 40)}`} className="lojista-gallery-card">
              <button
                type="button"
                onClick={() => setFotoAmpliadaIdx(i)}
                aria-label={`Visualizar foto ${i + 1} da galeria em tamanho maior`}
                className="lojista-gallery-img-btn"
              >
                <SmartImage
                  src={fotoUrl}
                  alt={`Foto ${i + 1} da galeria da loja`}
                  width={320}
                  height={180}
                  className="lojista-gallery-img"
                />
              </button>
              <div className="lojista-gallery-card-bar">
                <span className="lojista-mono">Foto {i + 1}</span>
                <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                  <button
                    type="button"
                    onClick={() => setFotoAmpliadaIdx(i)}
                    aria-label={`Ampliar foto ${i + 1} da galeria`}
                    title="Ampliar foto"
                    className="lojista-gallery-icon-btn"
                  >
                    <Eye size={14} aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    disabled={galeriaSaving}
                    onClick={() => void onRemoverFotoGaleria(i)}
                    aria-label={`Remover foto ${i + 1} da galeria`}
                    title="Remover foto"
                    className="lojista-gallery-icon-btn lojista-gallery-icon-btn--danger"
                  >
                    <Trash2 size={14} aria-hidden="true" />
                  </button>
                </div>
              </div>
            </div>
          ))}

          {pfFotos.length < GALERIA_LOJA_MAX_FOTOS && (
            <button
              type="button"
              disabled={galeriaSaving}
              onClick={() => setModalGaleriaOpen(true)}
              className="lojista-gallery-add-card"
            >
              <PlusCircle size={26} color="var(--text-muted)" aria-hidden="true" />
              <span className="lojista-mono" style={{ fontSize: '0.8rem', fontWeight: 600 }}>
                {galeriaSaving ? 'Salvando...' : 'Nova Foto'}
              </span>
            </button>
          )}
        </div>
      </div>

      {/* Gerenciamento da Loja (Desativação / Exclusão) */}
      <section className="lojista-danger-card" aria-label="Gerenciamento da loja">
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <AlertTriangle size={20} color="var(--danger-text)" aria-hidden="true" />
          <strong style={{ fontSize: '1.05rem', color: 'var(--danger-text)' }}>
            Gerenciamento da Loja
          </strong>
        </div>
        <p style={{ margin: '6px 0 0', fontSize: '0.86rem', color: 'var(--text-secondary)' }}>
          Pause a exibição pública da sua loja temporariamente ou remova o estabelecimento
          permanentemente da plataforma.
        </p>

        <div className="lojista-danger-actions">
          <div className="lojista-danger-box">
            <div>
              <strong style={{ fontSize: '0.94rem', color: 'var(--text)' }}>
                {lojaEstaAtiva ? 'Desativar Loja Temporariamente' : 'Reativar Loja no Radar'}
              </strong>
              <p style={{ margin: '6px 0 0', fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                {lojaEstaAtiva
                  ? 'Oculta a loja e suas ofertas das buscas públicas e do mapa, preservando todo o estoque e avaliações para quando quiser reativar.'
                  : 'Sua loja está pausada nas buscas públicas. Reative quando estiver pronto para receber clientes novamente.'}
              </p>
            </div>
            <div>
              {lojaEstaAtiva ? (
                <Button
                  type="button"
                  variant="outline"
                  disabled={lojaActionLoading || pfSaving}
                  onClick={() => {
                    setAcaoLojaErro('');
                    setModalDesativarOpen(true);
                  }}
                >
                  <Power size={15} aria-hidden="true" />
                  Desativar Loja
                </Button>
              ) : (
                <Button
                  type="button"
                  variant="primary"
                  disabled={lojaActionLoading || pfSaving}
                  onClick={() => void onReativarLoja()}
                >
                  <Power size={15} aria-hidden="true" />
                  {lojaActionLoading ? 'Reativando...' : 'Reativar Loja'}
                </Button>
              )}
            </div>
          </div>

          <div className="lojista-danger-box" style={{ borderColor: 'var(--danger-border)' }}>
            <div>
              <strong style={{ fontSize: '0.94rem', color: 'var(--danger-text)' }}>
                Excluir Loja Permanentemente
              </strong>
              <p style={{ margin: '6px 0 0', fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                Remove em definitivo esta loja, estoque, promoções, estatísticas e avaliações. Sua
                conta de usuário permanecerá ativa para cadastrar uma nova loja se desejar.
              </p>
            </div>
            <div>
              <Button
                type="button"
                variant="danger"
                disabled={lojaActionLoading || pfSaving}
                onClick={() => {
                  setAcaoLojaErro('');
                  setConfirmExcluirChecked(false);
                  setModalExcluirOpen(true);
                }}
              >
                <Trash2 size={15} aria-hidden="true" />
                Excluir Loja Permanentemente
              </Button>
            </div>
          </div>
        </div>
      </section>

      <LojistaGaleriaModal
        open={modalGaleriaOpen}
        saving={galeriaSaving}
        onClose={() => setModalGaleriaOpen(false)}
        onAdd={onAdicionarFotoGaleria}
      />

      {modalDesativarOpen && (
        <div
          className="lojista-modal-backdrop"
          onClick={() => {
            if (!lojaActionLoading) setModalDesativarOpen(false);
          }}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby={desativarTitleId}
            className="card lojista-modal-card"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="modal-header">
              <h3 id={desativarTitleId} className="modal-title">
                Desativar loja no Radar?
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                disabled={lojaActionLoading}
                onClick={() => setModalDesativarOpen(false)}
                aria-label="Fechar confirmação de desativação"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>
            <p style={{ fontSize: '0.9rem', lineHeight: 1.5 }}>
              A loja <strong>{loja?.nomeFantasia}</strong> deixará de aparecer no mapa e nos
              resultados de busca, mas seu estoque, métricas e avaliações serão mantidos. Você pode
              reativá-la a qualquer momento.
            </p>
            {acaoLojaErro && (
              <div className="perfil-alert-error" role="alert" style={{ marginBottom: 0 }}>
                <span>{acaoLojaErro}</span>
              </div>
            )}
            <div className="modal-actions">
              <Button
                type="button"
                variant="ghost"
                disabled={lojaActionLoading}
                onClick={() => setModalDesativarOpen(false)}
              >
                Cancelar
              </Button>
              <Button
                type="button"
                variant="danger"
                disabled={lojaActionLoading}
                onClick={() => void handleConfirmDesativar()}
              >
                {lojaActionLoading ? 'Desativando...' : 'Confirmar desativação'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {modalExcluirOpen && (
        <div
          className="lojista-modal-backdrop"
          onClick={() => {
            if (!lojaActionLoading) setModalExcluirOpen(false);
          }}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby={excluirTitleId}
            className="card lojista-modal-card"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="modal-header">
              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <AlertTriangle size={20} color="var(--accent-red)" aria-hidden="true" />
                <h3 id={excluirTitleId} className="modal-title">
                  Excluir loja permanentemente?
                </h3>
              </div>
              <button
                type="button"
                className="modal-close-btn"
                disabled={lojaActionLoading}
                onClick={() => setModalExcluirOpen(false)}
                aria-label="Fechar confirmação de exclusão da loja"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>
            <p style={{ fontSize: '0.9rem', lineHeight: 1.5, marginBottom: 14 }}>
              Esta ação apagará permanentemente a loja <strong>{loja?.nomeFantasia}</strong>, todo o
              estoque cadastrado, ofertas promocionais, métricas e avaliações recebidas. Sua conta
              de usuário continuará ativa.
            </p>
            <label className="danger-confirm-checkbox">
              <input
                type="checkbox"
                checked={confirmExcluirChecked}
                onChange={(e) => setConfirmExcluirChecked(e.target.checked)}
                disabled={lojaActionLoading}
              />
              <span>
                Confirmo que desejo excluir permanentemente a loja e todo o seu estoque.
              </span>
            </label>
            {acaoLojaErro && (
              <div className="perfil-alert-error" role="alert" style={{ marginTop: 12, marginBottom: 0 }}>
                <span>{acaoLojaErro}</span>
              </div>
            )}
            <div className="modal-actions">
              <Button
                type="button"
                variant="ghost"
                disabled={lojaActionLoading}
                onClick={() => setModalExcluirOpen(false)}
              >
                Cancelar
              </Button>
              <Button
                type="button"
                className="btn-danger-solid"
                disabled={lojaActionLoading || !confirmExcluirChecked}
                onClick={() => void handleConfirmExcluir()}
              >
                {lojaActionLoading ? 'Excluindo...' : 'Excluir loja permanentemente'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {fotoAmpliadaIdx !== null && pfFotos[fotoAmpliadaIdx] && (
        <div
          className="lojista-modal-backdrop"
          onClick={() => setFotoAmpliadaIdx(null)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby={lightboxTitleId}
            className="card lojista-modal-card lojista-gallery-lightbox-card"
            onClick={(e) => e.stopPropagation()}
          >
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                gap: 12,
                marginBottom: 12,
              }}
            >
              <strong id={lightboxTitleId} style={{ fontSize: '1.05rem', color: 'var(--text)' }}>
                Foto {fotoAmpliadaIdx + 1} de {pfFotos.length}
              </strong>
              <button
                type="button"
                onClick={() => setFotoAmpliadaIdx(null)}
                aria-label="Fechar visualização ampliada"
                className="lojista-icon-ghost-btn"
                style={{ padding: 6 }}
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>
            <div className="lojista-gallery-lightbox-frame">
              <SmartImage
                src={pfFotos[fotoAmpliadaIdx]}
                alt={`Foto ${fotoAmpliadaIdx + 1} da galeria da loja`}
                width={720}
                height={420}
                className="lojista-gallery-lightbox-img"
              />
            </div>
            <div className="lojista-form-footer" style={{ marginTop: 14, paddingTop: 14 }}>
              <Button
                type="button"
                variant="ghost"
                disabled={galeriaSaving}
                onClick={async () => {
                  const idx = fotoAmpliadaIdx;
                  setFotoAmpliadaIdx(null);
                  await onRemoverFotoGaleria(idx);
                }}
                style={{ color: 'var(--danger-text)', borderColor: 'var(--danger-border)' }}
              >
                Remover foto
              </Button>
              <Button type="button" onClick={() => setFotoAmpliadaIdx(null)}>
                Fechar
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
