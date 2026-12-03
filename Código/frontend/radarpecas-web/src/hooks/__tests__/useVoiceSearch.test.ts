import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useVoiceSearch } from '../useVoiceSearch';

type SpeechWindow = Window & {
  SpeechRecognition?: unknown;
  webkitSpeechRecognition?: unknown;
};

class MockSpeechRecognition {
  static instances: MockSpeechRecognition[] = [];

  lang = '';
  interimResults = false;
  continuous = true;
  maxAlternatives = 1;
  onstart: (() => void) | null = null;
  onresult: ((event: unknown) => void) | null = null;
  onerror: ((event: unknown) => void) | null = null;
  onend: (() => void) | null = null;
  start = vi.fn(() => {
    this.onstart?.();
  });
  stop = vi.fn(() => {
    this.onend?.();
  });
  abort = vi.fn();

  constructor() {
    MockSpeechRecognition.instances.push(this);
  }

  emitResult(transcript: string, isFinal: boolean) {
    this.onresult?.({
      resultIndex: 0,
      results: {
        length: 1,
        0: {
          isFinal,
          length: 1,
          0: { transcript, confidence: 0.94 },
        },
      },
    });
  }

  emitError(error: string) {
    this.onerror?.({ error });
  }

  emitEnd() {
    this.onend?.();
  }
}

beforeEach(() => {
  MockSpeechRecognition.instances = [];
  const win = window as SpeechWindow;
  delete win.SpeechRecognition;
  delete win.webkitSpeechRecognition;
});

afterEach(() => {
  vi.restoreAllMocks();
  const win = window as SpeechWindow;
  delete win.SpeechRecognition;
  delete win.webkitSpeechRecognition;
});

describe('useVoiceSearch (#69)', () => {
  it('informa isSupported=false quando Web Speech API não está disponível', () => {
    const onResult = vi.fn();
    const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});

    const { result } = renderHook(() => useVoiceSearch({ onResult }));

    expect(result.current.isSupported).toBe(false);
    expect(result.current.isListening).toBe(false);

    act(() => {
      result.current.start();
    });

    expect(result.current.error).toContain('não suportada');
    expect(onResult).not.toHaveBeenCalled();
    expect(consoleErrorSpy).not.toHaveBeenCalled();
  });

  it('configura pt-BR com webkitSpeechRecognition, exibe transcrição parcial e emite resultado final', () => {
    (window as SpeechWindow).webkitSpeechRecognition = MockSpeechRecognition;
    const onResult = vi.fn();

    const { result } = renderHook(() => useVoiceSearch({ onResult }));
    expect(result.current.isSupported).toBe(true);

    act(() => {
      result.current.toggle();
    });

    const instance = MockSpeechRecognition.instances[0];
    expect(instance).toBeDefined();
    expect(instance.lang).toBe('pt-BR');
    expect(instance.interimResults).toBe(true);
    expect(instance.continuous).toBe(false);
    expect(result.current.isListening).toBe(true);

    act(() => {
      instance.emitResult('pastilha', false);
    });
    expect(result.current.transcript).toBe('pastilha');
    expect(onResult).not.toHaveBeenCalled();

    act(() => {
      instance.emitResult('pastilha de freio', true);
      instance.emitEnd();
    });

    expect(result.current.isListening).toBe(false);
    expect(onResult).toHaveBeenCalledTimes(1);
    expect(onResult).toHaveBeenCalledWith('pastilha de freio');
  });

  it('usa transcrição parcial como fallback se navegador encerrar sem isFinal', () => {
    (window as SpeechWindow).SpeechRecognition = MockSpeechRecognition;
    const onResult = vi.fn();

    const { result } = renderHook(() => useVoiceSearch({ onResult }));

    act(() => {
      result.current.start();
    });

    const instance = MockSpeechRecognition.instances[0];
    act(() => {
      instance.emitResult('kit relação cg 160', false);
      instance.emitEnd();
    });

    expect(onResult).toHaveBeenCalledTimes(1);
    expect(onResult).toHaveBeenCalledWith('kit relação cg 160');
  });

  it('mapeia erros comuns da Speech API para pt-BR sem gerar console.error e ignora aborted', () => {
    (window as SpeechWindow).SpeechRecognition = MockSpeechRecognition;
    const onResult = vi.fn();
    const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});

    const { result } = renderHook(() => useVoiceSearch({ onResult }));

    act(() => {
      result.current.start();
    });
    act(() => {
      MockSpeechRecognition.instances[0].emitError('not-allowed');
    });
    expect(result.current.isListening).toBe(false);
    expect(result.current.error).toContain('Permissão de microfone negada');

    act(() => {
      result.current.clearError();
    });
    expect(result.current.error).toBeNull();

    act(() => {
      result.current.start();
    });
    act(() => {
      MockSpeechRecognition.instances[1].emitError('no-speech');
    });
    expect(result.current.error).toContain('Nenhuma fala detectada');

    act(() => {
      result.current.start();
    });
    act(() => {
      MockSpeechRecognition.instances[2].emitError('aborted');
    });
    expect(result.current.error).toBeNull();
    expect(onResult).not.toHaveBeenCalled();
    expect(consoleErrorSpy).not.toHaveBeenCalled();
  });

  it('aborta escuta ativa ao desmontar o componente', () => {
    (window as SpeechWindow).SpeechRecognition = MockSpeechRecognition;
    const onResult = vi.fn();

    const { result, unmount } = renderHook(() => useVoiceSearch({ onResult }));

    act(() => {
      result.current.start();
    });

    const instance = MockSpeechRecognition.instances[0];
    unmount();

    expect(instance.abort).toHaveBeenCalledTimes(1);
  });

  it('ignora eventos assíncronos da instância abortada ao reiniciar a escuta', () => {
    (window as SpeechWindow).SpeechRecognition = MockSpeechRecognition;
    const onResult = vi.fn();

    const { result } = renderHook(() => useVoiceSearch({ onResult }));

    act(() => {
      result.current.start();
    });
    const first = MockSpeechRecognition.instances[0];
    const staleOnError = first.onerror;
    const staleOnEnd = first.onend;

    act(() => {
      result.current.start();
    });
    const second = MockSpeechRecognition.instances[1];
    expect(first.abort).toHaveBeenCalledTimes(1);
    expect(first.onerror).toBeNull();
    expect(first.onend).toBeNull();

    // Mesmo que o navegador ainda invoque callbacks antigos em fila, a sessão nova permanece intacta
    act(() => {
      staleOnError?.({ error: 'aborted' });
      staleOnEnd?.();
    });

    expect(result.current.isListening).toBe(true);
    expect(result.current.error).toBeNull();

    act(() => {
      second.emitResult('vela ngk', true);
      second.emitEnd();
    });

    expect(onResult).toHaveBeenCalledTimes(1);
    expect(onResult).toHaveBeenCalledWith('vela ngk');
    expect(result.current.isListening).toBe(false);
  });
});
