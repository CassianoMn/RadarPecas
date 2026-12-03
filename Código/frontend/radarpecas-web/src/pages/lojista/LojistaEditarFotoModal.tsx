import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { ProdutoFotoUpload } from '../../components/ProdutoFotoUpload';
import { Button, Modal } from '../../components/ui';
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
  const [fotoUrl, setFotoUrl] = useState('');
  const [erro, setErro] = useState('');

  useEffect(() => {
    setFotoUrl(item?.fotoPecaUrl || '');
    setErro('');
  }, [item]);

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
    <Modal
      open={Boolean(item)}
      onClose={onClose}
      disabled={saving}
      title="Editar Foto da Peça"
      subtitle={
        item ? (
          <>
            <div style={{ fontWeight: 600, fontSize: '0.9rem', color: 'var(--text-secondary)', marginTop: 4 }}>
              {item.nomePeca}
            </div>
            {item.sku && (
              <div className="lojista-mono" style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}>
                SKU: {item.sku}
              </div>
            )}
          </>
        ) : undefined
      }
      closeLabel="Fechar janela de edição de foto"
      backdropClassName="lojista-modal-backdrop"
      cardClassName="card lojista-modal-card"
    >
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
    </Modal>
  );
}
