import { useEffect, useId, useState } from 'react';
import type { FormEvent } from 'react';
import { X } from 'lucide-react';
import { ProdutoFotoUpload } from '../../components/ProdutoFotoUpload';
import { Button } from '../../components/ui';
import { validarUrlImagemInput } from '../../lib/imageUpload';

interface LojistaGaleriaModalProps {
  open: boolean;
  saving: boolean;
  onClose: () => void;
  onAdd: (fotoUrl: string) => Promise<string | null>;
}

export function LojistaGaleriaModal({
  open,
  saving,
  onClose,
  onAdd,
}: LojistaGaleriaModalProps) {
  const titleId = useId();
  const [fotoUrl, setFotoUrl] = useState('');
  const [erro, setErro] = useState('');

  useEffect(() => {
    if (open) {
      setFotoUrl('');
      setErro('');
    }
  }, [open]);

  useEffect(() => {
    if (!open) return undefined;

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !saving) {
        onClose();
      }
    }

    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [open, saving, onClose]);

  if (!open) return null;

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const normalizada = fotoUrl.trim();
    if (!normalizada) {
      setErro('Selecione uma imagem ou informe uma URL válida.');
      return;
    }

    const erroValidacao = validarUrlImagemInput(normalizada);
    if (erroValidacao) {
      setErro(erroValidacao);
      return;
    }

    setErro('');
    const erroApi = await onAdd(normalizada);
    if (erroApi === null) {
      setFotoUrl('');
      onClose();
    } else {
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
              Adicionar Foto à Galeria
            </h3>
            <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: 4, lineHeight: 1.45 }}>
              Envie uma imagem do dispositivo (PNG, JPG ou WEBP até 5MB) ou informe uma URL pública.
            </div>
          </div>
          <button
            type="button"
            disabled={saving}
            onClick={onClose}
            aria-label="Fechar janela de adição de foto"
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
            idPrefix="modal-galeria-loja"
            previewAlt="Pré-visualização da foto da loja"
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
              {saving ? 'Salvando...' : 'Adicionar à Galeria'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
