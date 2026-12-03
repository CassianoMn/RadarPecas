import { AlertCircle, Square, X } from 'lucide-react';
import { MicIcon } from './ui';

interface VoiceSearchButtonProps {
  isSupported: boolean;
  isListening: boolean;
  onClick: () => void;
  disabled?: boolean;
  className?: string;
  iconSize?: number;
}

export function VoiceSearchButton({
  isSupported,
  isListening,
  onClick,
  disabled = false,
  className = '',
  iconSize = 18,
}: VoiceSearchButtonProps) {
  const isDisabled = disabled || !isSupported;
  const label = !isSupported
    ? 'Busca por voz não suportada neste navegador'
    : isListening
      ? 'Parar escuta por voz'
      : 'Buscar por voz';

  return (
    <button
      type="button"
      onClick={onClick}
      disabled={isDisabled}
      aria-pressed={isListening}
      aria-label={label}
      title={label}
      className={[
        'voice-search-btn',
        isListening ? 'is-listening' : '',
        !isSupported ? 'is-unsupported' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      {isListening ? (
        <Square size={Math.max(12, iconSize - 4)} fill="currentColor" aria-hidden="true" />
      ) : (
        <MicIcon size={iconSize} />
      )}
    </button>
  );
}

interface VoiceSearchFeedbackProps {
  isListening: boolean;
  transcript: string;
  error: string | null;
  onDismissError?: () => void;
  compact?: boolean;
}

export function VoiceSearchFeedback({
  isListening,
  transcript,
  error,
  onDismissError,
  compact = false,
}: VoiceSearchFeedbackProps) {
  if (!isListening && !error) return null;

  if (isListening) {
    return (
      <div
        className={`voice-feedback-bar is-listening ${compact ? 'is-compact' : ''}`}
        role="status"
        aria-live="polite"
      >
        <span className="voice-pulse-dot" aria-hidden="true" />
        <span className="voice-feedback-text">
          {transcript
            ? `Ouvindo: "${transcript}"`
            : 'Ouvindo... Fale o nome da peça, marca ou modelo'}
        </span>
      </div>
    );
  }

  return (
    <div
      className={`voice-feedback-bar is-error ${compact ? 'is-compact' : ''}`}
      role="alert"
    >
      <AlertCircle size={15} aria-hidden="true" className="voice-feedback-error-icon" />
      <span className="voice-feedback-text">{error}</span>
      {onDismissError && (
        <button
          type="button"
          className="voice-feedback-dismiss"
          onClick={onDismissError}
          aria-label="Fechar aviso de busca por voz"
        >
          <X size={14} aria-hidden="true" />
        </button>
      )}
    </div>
  );
}
