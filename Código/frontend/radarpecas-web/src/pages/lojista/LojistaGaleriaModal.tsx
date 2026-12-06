import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { ProdutoFotoUpload } from '../../components/ProdutoFotoUpload';
import { Button, Modal } from '../../components/ui';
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
  const [fotoUrl, setFotoUrl] = useState('');
  const [erro, setErro] = useState('');

  useEffect(() => {
    if (open) {
      setFotoUrl('');
      setErro('');
    }
  }, [open]);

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
    <Modal
      open={open}
      onClose={onClose}
      disabled={saving}
      title="Adicionar Foto à Galeria"
      subtitle={
        <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: 4, lineHeight: 1.45 }}>
          Envie uma imagem do dispositivo (PNG, JPG ou WEBP até 5MB) ou informe uma URL pública.
        </div>
      }
      closeLabel="Fechar janela de adição de foto"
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
    </Modal>
  );
}
