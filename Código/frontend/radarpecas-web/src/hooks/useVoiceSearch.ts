import { useCallback, useEffect, useRef, useState } from 'react';

interface SpeechRecognitionResultItem {
  readonly transcript: string;
  readonly confidence: number;
}

interface SpeechRecognitionResultLike {
  readonly isFinal: boolean;
  readonly length: number;
  readonly [index: number]: SpeechRecognitionResultItem;
}

interface SpeechRecognitionResultListLike {
  readonly length: number;
  readonly [index: number]: SpeechRecognitionResultLike;
}

interface SpeechRecognitionEventLike extends Event {
  readonly resultIndex: number;
  readonly results: SpeechRecognitionResultListLike;
}

interface SpeechRecognitionErrorEventLike extends Event {
  readonly error: string;
  readonly message?: string;
}

export interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  maxAlternatives: number;
  onstart: (() => void) | null;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: SpeechRecognitionErrorEventLike) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
  abort(): void;
}

type SpeechRecognitionConstructor = new () => SpeechRecognitionInstance;

type SpeechWindow = Window & {
  SpeechRecognition?: SpeechRecognitionConstructor;
  webkitSpeechRecognition?: SpeechRecognitionConstructor;
};

export function getSpeechRecognitionConstructor(): SpeechRecognitionConstructor | null {
  if (typeof window === 'undefined') return null;
  const win = window as SpeechWindow;
  return win.SpeechRecognition ?? win.webkitSpeechRecognition ?? null;
}

export function mapSpeechRecognitionError(errorCode: string): string | null {
  switch (errorCode) {
    case 'not-allowed':
    case 'service-not-allowed':
      return 'Permissão de microfone negada. Habilite o acesso nas configurações do navegador.';
    case 'no-speech':
      return 'Nenhuma fala detectada. Tente falar mais perto do microfone.';
    case 'audio-capture':
      return 'Nenhum microfone disponível foi encontrado neste dispositivo.';
    case 'network':
      return 'Erro de conexão ao processar o reconhecimento de voz.';
    case 'aborted':
      return null;
    default:
      return 'Não foi possível concluir a busca por voz. Tente novamente.';
  }
}

interface UseVoiceSearchOptions {
  onResult: (transcript: string) => void;
  lang?: string;
}

export interface UseVoiceSearchResult {
  isSupported: boolean;
  isListening: boolean;
  transcript: string;
  error: string | null;
  start: () => void;
  stop: () => void;
  toggle: () => void;
  clearError: () => void;
}

export function useVoiceSearch({
  onResult,
  lang = 'pt-BR',
}: UseVoiceSearchOptions): UseVoiceSearchResult {
  const isSupported = getSpeechRecognitionConstructor() !== null;

  const [isListening, setIsListening] = useState(false);
  const [transcript, setTranscript] = useState('');
  const [error, setError] = useState<string | null>(null);

  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);
  const onResultRef = useRef(onResult);
  const hasEmittedFinalRef = useRef(false);
  const hadErrorRef = useRef(false);
  const stoppedManuallyRef = useRef(false);
  const lastTranscriptRef = useRef('');

  useEffect(() => {
    onResultRef.current = onResult;
  }, [onResult]);

  useEffect(() => {
    return () => {
      const active = recognitionRef.current;
      if (active) {
        active.onstart = null;
        active.onresult = null;
        active.onerror = null;
        active.onend = null;
        try {
          active.abort();
        } catch {
          // Ignora erro ao encerrar instancia no desmonte
        }
        recognitionRef.current = null;
      }
    };
  }, []);

  const stop = useCallback(() => {
    stoppedManuallyRef.current = true;
    lastTranscriptRef.current = '';
    const instance = recognitionRef.current;
    if (instance) {
      try {
        instance.stop();
      } catch {
        recognitionRef.current = null;
      }
    }
    setIsListening(false);
  }, []);

  const start = useCallback(() => {
    const RecognitionCtor = getSpeechRecognitionConstructor();
    if (!RecognitionCtor) {
      setError('Busca por voz não suportada neste navegador.');
      return;
    }

    const previous = recognitionRef.current;
    if (previous) {
      previous.onstart = null;
      previous.onresult = null;
      previous.onerror = null;
      previous.onend = null;
      recognitionRef.current = null;
      try {
        previous.abort();
      } catch {
        // Ignora instancia anterior ja encerrada
      }
    }

    hasEmittedFinalRef.current = false;
    hadErrorRef.current = false;
    stoppedManuallyRef.current = false;
    lastTranscriptRef.current = '';
    setTranscript('');
    setError(null);

    try {
      const recognition = new RecognitionCtor();
      recognition.lang = lang;
      recognition.interimResults = true;
      recognition.continuous = false;
      recognition.maxAlternatives = 1;

      recognition.onstart = () => {
        if (recognitionRef.current !== recognition) return;
        setIsListening(true);
      };

      recognition.onresult = (event) => {
        if (recognitionRef.current !== recognition) return;
        const chunks: string[] = [];
        let sawFinal = false;

        for (let i = 0; i < event.results.length; i += 1) {
          const result = event.results[i];
          const text = result?.[0]?.transcript ?? '';
          if (text) chunks.push(text.trim());
          if (result?.isFinal) sawFinal = true;
        }

        const combined = chunks.filter(Boolean).join(' ').trim();
        lastTranscriptRef.current = combined;
        setTranscript(combined);

        if (sawFinal && combined && !hasEmittedFinalRef.current) {
          hasEmittedFinalRef.current = true;
          onResultRef.current(combined);
        }
      };

      recognition.onerror = (event) => {
        if (recognitionRef.current !== recognition) return;
        hadErrorRef.current = true;
        lastTranscriptRef.current = '';
        recognitionRef.current = null;
        setIsListening(false);

        const friendlyError = mapSpeechRecognitionError(event.error);
        if (friendlyError) {
          setError(friendlyError);
        }
      };

      recognition.onend = () => {
        if (recognitionRef.current !== recognition) return;
        recognitionRef.current = null;
        setIsListening(false);

        const fallback = lastTranscriptRef.current.trim();
        if (!stoppedManuallyRef.current && !hadErrorRef.current && !hasEmittedFinalRef.current && fallback) {
          hasEmittedFinalRef.current = true;
          onResultRef.current(fallback);
        }
      };

      recognitionRef.current = recognition;
      recognition.start();
      if (recognitionRef.current === recognition) {
        setIsListening(true);
      }
    } catch {
      recognitionRef.current = null;
      setIsListening(false);
      setError('Não foi possível iniciar o reconhecimento de voz. Verifique a permissão do microfone.');
    }
  }, [lang]);

  const toggle = useCallback(() => {
    if (isListening) {
      stop();
    } else {
      start();
    }
  }, [isListening, start, stop]);

  const clearError = useCallback(() => {
    setError(null);
  }, []);

  return {
    isSupported,
    isListening,
    transcript,
    error,
    start,
    stop,
    toggle,
    clearError,
  };
}
