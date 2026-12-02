import { useId, useRef, useState } from 'react';
import type { ChangeEvent, DragEvent } from 'react';
import { ImagePlus, Trash2, Upload } from 'lucide-react';
import { processarImagemUpload, validarUrlImagemInput } from '../lib/imageUpload';
import { SmartImage } from './SmartImage';

interface ProdutoFotoUploadProps {
  value: string;
  onChange: (url: string) => void;
  disabled?: boolean;
  compact?: boolean;
  idPrefix?: string;
  previewAlt?: string;
}

export function ProdutoFotoUpload({
  value,
  onChange,
  disabled = false,
  compact = false,
  idPrefix = 'produto-foto',
  previewAlt = 'Pré-visualização da imagem do produto',
}: ProdutoFotoUploadProps) {
  const autoId = useId();
  const inputFileId = `${idPrefix}-${autoId}-file`;
  const inputUrlId = `${idPrefix}-${autoId}-url`;
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [dragging, setDragging] = useState(false);
  const [processing, setProcessing] = useState(false);
  const [erro, setErro] = useState('');

  const isDataUrl = value.trim().toLowerCase().startsWith('data:');

  async function handleFile(file: File | undefined) {
    if (!file || disabled) return;
    setErro('');
    setProcessing(true);
    try {
      const dataUrl = await processarImagemUpload(file);
      onChange(dataUrl);
    } catch (err) {
      setErro(err instanceof Error ? err.message : 'Não foi possível processar a imagem.');
    } finally {
      setProcessing(false);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  }

  function handleFileInputChange(e: ChangeEvent<HTMLInputElement>) {
    void handleFile(e.target.files?.[0]);
  }

  function handleDrop(e: DragEvent<HTMLElement>) {
    e.preventDefault();
    setDragging(false);
    if (disabled) return;
    void handleFile(e.dataTransfer.files?.[0]);
  }

  function handleUrlChange(nextUrl: string) {
    setErro(validarUrlImagemInput(nextUrl) ?? '');
    onChange(nextUrl);
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <input
        ref={fileInputRef}
        id={inputFileId}
        type="file"
        accept="image/png,image/jpeg,image/webp"
        disabled={disabled || processing}
        onChange={handleFileInputChange}
        style={{ display: 'none' }}
      />

      {value.trim() ? (
        <div className="lojista-photo-preview-card">
          <div
            className="lojista-photo-preview-frame"
            style={{ height: compact ? 150 : 185 }}
          >
            <SmartImage
              src={value}
              alt={previewAlt}
              width={320}
              height={compact ? 150 : 185}
              style={{ maxWidth: '100%', maxHeight: '100%', objectFit: 'contain' }}
            />
          </div>
          <div className="lojista-photo-preview-actions">
            <button
              type="button"
              disabled={disabled || processing}
              onClick={() => fileInputRef.current?.click()}
              className="lojista-upload-mini-btn"
            >
              <Upload size={13} aria-hidden="true" />
              <span>{processing ? 'Processando...' : 'Trocar imagem'}</span>
            </button>
            <button
              type="button"
              disabled={disabled || processing}
              onClick={() => {
                setErro('');
                onChange('');
              }}
              className="lojista-remove-mini-btn"
            >
              <Trash2 size={13} aria-hidden="true" />
              <span>Remover</span>
            </button>
          </div>
        </div>
      ) : (
        <button
          type="button"
          disabled={disabled || processing}
          onClick={() => fileInputRef.current?.click()}
          onDragOver={(e) => {
            e.preventDefault();
            if (!disabled) setDragging(true);
          }}
          onDragLeave={() => setDragging(false)}
          onDrop={handleDrop}
          className={`lojista-upload-box lojista-upload-box--interactive${dragging ? ' lojista-upload-box--dragging' : ''}`}
          style={{ padding: compact ? '22px 14px' : undefined }}
        >
          <ImagePlus size={30} color="var(--text-muted)" aria-hidden="true" />
          <div style={{ fontWeight: 600, fontSize: '0.85rem', color: 'var(--text-secondary)' }}>
            {processing ? 'Processando imagem...' : 'Clique para fazer upload ou arraste a imagem'}
          </div>
          <small className="lojista-mono" style={{ fontSize: '0.75rem' }}>
            PNG, JPG ou WEBP até 5MB
          </small>
        </button>
      )}

      <div>
        <label
          htmlFor={inputUrlId}
          className="field-label-mono"
          style={{ display: 'block', marginBottom: 6 }}
        >
          Ou informe a URL da imagem
        </label>
        {isDataUrl && (
          <div
            className="lojista-mono"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              fontSize: '0.72rem',
              fontWeight: 700,
              color: 'var(--primary)',
              background: 'var(--primary-light)',
              padding: '3px 9px',
              borderRadius: 999,
              marginBottom: 6,
            }}
          >
            Imagem enviada do dispositivo
          </div>
        )}
        <input
          id={inputUrlId}
          type="text"
          className="input"
          disabled={disabled || processing}
          placeholder="https://... ou /seed/..."
          value={isDataUrl ? '' : value}
          onChange={(e) => handleUrlChange(e.target.value)}
        />
      </div>

      {erro && (
        <div
          role="alert"
          style={{
            fontSize: '0.8rem',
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
    </div>
  );
}
