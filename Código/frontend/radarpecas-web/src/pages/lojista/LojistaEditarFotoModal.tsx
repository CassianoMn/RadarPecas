import { useEffect, useId, useState } from 'react';
import type { FormEvent } from 'react';
import { X } from 'lucide-react';
import { ProdutoFotoUpload } from '../../components/ProdutoFotoUpload';
import { Button } from '../../components/ui';
import { validarUrlImagemInput } from '../../lib/imageUpload';

export interface ItemParaEditarFoto {
  pecaId: number;
  nomePeca: string;
  sku?: string | null;
  fotoPecaUrl?: string | null;
}

interface LojistaEditarFotoModalProps {
  item: ItemParaEditarFoto | null;
  saving: boolean;
  onClose: () => void;
  onSave: (pecaId: number, fotoPecaUrl: string | null) => Promise<string | null>;
}

export function LojistaEditarFotoModal({
  item,
  saving,
  onClose,
  onSave,
}: LojistaEditarFotoModalProps) {
  const titleId = useId();
  const [fotoUrl, setFotoUrl] = useState('');
  const [erro, setErro] = useState('');

  useEffect(() => {
    setFotoUrl(item?.fotoPecaUrl || '');
    setErro('');
  }, [item]);

  useEffect(() => {
    if (!item) return undefined;

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !saving) {
        onClose();
      }
    }

    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [item, saving, onClose]);

  if (!item) return null;

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!item) return;

    const erroValidacao = validarUrlImagemInput(fotoUrl);
    if (erroValidacao) {
      setErro(erroValidacao);
      return;
    }

    setErro('');
    const normalizada = fotoUrl.trim() || null;
    const erroApi = await onSave(item.pecaId, normalizada);
    if (erroApi) {
      setErro(erroApi);
    }
  }

  return (
    <div
      className="lojista-modal-backdrop"
      onClick={() => {
        if (!saving) onClose();
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className="card lojista-modal-card"
        onClick={(e) => e.stopPropagation()}
      >
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'flex-start',
            gap: 12,
            marginBottom: 14,
          }}
        >
          <div style={{ minWidth: 0 }}>
            <h3 id={titleId} style={{ margin: 0, fontSize: '1.12rem', color: 'var(--text)' }}>
              Editar Foto da Peça
            </h3>
            <div style={{ fontWeight: 600, fontSize: '0.9rem', color: 'var(--text-secondary)', marginTop: 4 }}>
              {item.nomePeca}
            </div>
            {item.sku && (
              <div className="lojista-mono" style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}>
                SKU: {item.sku}
              </div>
            )}
          </div>
          <button
            type="button"
            disabled={saving}
            onClick={onClose}
            aria-label="Fechar janela de edição de foto"
            className="lojista-icon-ghost-btn"
            style={{ padding: 6 }}
          >
            <X size={18} aria-hidden="true" />
          </button>
        </div>

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <ProdutoFotoUpload
            value={fotoUrl}
            onChange={(url) => {
              setFotoUrl(url);
              if (erro) setErro('');
            }}
            disabled={saving}
            compact
            idPrefix="modal-foto-peca"
          />

          {erro && (
            <div
              role="alert"
              style={{
                fontSize: '0.82rem',
                fontWeight: 600,
                color: 'var(--danger-text)',
                background: 'var(--danger-bg)',
                border: '1px solid var(--danger-border)',
                borderRadius: 8,
                padding: '8px 12px',
              }}
            >
              {erro}
            </div>
          )}

          <div className="lojista-form-footer" style={{ marginTop: 4, paddingTop: 14 }}>
            <Button type="button" variant="ghost" disabled={saving} onClick={onClose}>
              Cancelar
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? 'Salvando...' : 'Salvar Foto'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
