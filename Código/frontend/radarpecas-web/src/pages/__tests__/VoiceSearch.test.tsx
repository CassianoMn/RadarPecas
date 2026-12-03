import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthContext } from '../../auth/auth-context';
import { ActiveMotoContext } from '../../context/active-moto-context';
import { makeAuthValue } from '../../test/auth-fixture';
import { Layout } from '../../components/Layout';
import { HomePage } from '../HomePage';
import { BuscaPage } from '../BuscaPage';

vi.mock('../../components/MapaExplorar', () => ({
  default: () => <div data-testid="mapa-mock" />,
}));

type SpeechWindow = Window & {
  SpeechRecognition?: unknown;
  webkitSpeechRecognition?: unknown;
};

class FakeSpeechRecognition {
  static latest: FakeSpeechRecognition | null = null;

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
    FakeSpeechRecognition.latest = this;
  }

  triggerResult(transcript: string, isFinal: boolean) {
    this.onresult?.({
      resultIndex: 0,
      results: {
        length: 1,
        0: {
          isFinal,
          length: 1,
          0: { transcript, confidence: 0.96 },
        },
      },
    });
  }

  triggerError(error: string) {
    this.onerror?.({ error });
  }
}

function mockJsonResponse(data: unknown, status = 200) {
  return new Response(
    JSON.stringify({
      success: status < 400,
      message: 'OK',
      data,
    }),
    {
      status,
      headers: { 'Content-Type': 'application/json' },
    }
  );
}

function LocationSpy() {
  const location = useLocation();
  return <div data-testid="location-display">{`${location.pathname}${location.search}`}</div>;
}

function renderWithProviders(ui: React.ReactNode, initialEntries = ['/']) {
  return render(
    <AuthContext.Provider value={makeAuthValue({})}>
      <ActiveMotoContext.Provider
        value={{
          activeMoto: null,
          setActiveMoto: () => {},
        }}
      >
        <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
      </ActiveMotoContext.Provider>
    </AuthContext.Provider>
  );
}

beforeEach(() => {
  FakeSpeechRecognition.latest = null;
  const win = window as SpeechWindow;
  delete win.SpeechRecognition;
  delete win.webkitSpeechRecognition;

  globalThis.IntersectionObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  } as unknown as typeof IntersectionObserver;

  vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
    const url = typeof input === 'string' ? input : input.toString();
    if (url.includes('/pecas/categorias')) {
      return Promise.resolve(mockJsonResponse(['Freios', 'Pneus']));
    }
    if (url.includes('/lojas/proximas')) {
      return Promise.resolve(mockJsonResponse([]));
    }
    if (url.includes('/estoque/buscar')) {
      return Promise.resolve(mockJsonResponse({ totalCount: 0, items: [] }));
    }
    return Promise.resolve(mockJsonResponse([]));
  });
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  const win = window as SpeechWindow;
  delete win.SpeechRecognition;
  delete win.webkitSpeechRecognition;
});

describe('Pesquisa por áudio/voz na Web (#69)', () => {
  it('HomePage desabilita o botão de microfone quando o navegador não suporta Web Speech API', async () => {
    renderWithProviders(<HomePage />);

    const micBtn = await screen.findByRole('button', {
      name: /Busca por voz não suportada neste navegador/i,
    });
    expect(micBtn).toBeDisabled();
  });

  it('HomePage inicia escuta, exibe feedback parcial e navega para /busca?termo=... ao finalizar', async () => {
    (window as SpeechWindow).SpeechRecognition = FakeSpeechRecognition;

    renderWithProviders(
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/busca" element={<LocationSpy />} />
      </Routes>,
      ['/']
    );

    const micBtn = await screen.findByRole('button', { name: 'Buscar por voz' });
    fireEvent.click(micBtn);

    const instance = FakeSpeechRecognition.latest;
    expect(instance).not.toBeNull();
    expect(screen.getByRole('button', { name: 'Parar escuta por voz' })).toHaveAttribute(
      'aria-pressed',
      'true'
    );
    expect(screen.getByRole('status')).toHaveTextContent('Ouvindo...');

    act(() => {
      instance?.triggerResult('vela iridium', false);
    });
    expect(screen.getByRole('status')).toHaveTextContent('Ouvindo: "vela iridium"');

    act(() => {
      instance?.triggerResult('vela iridium titan 160', true);
    });

    await waitFor(() => {
      expect(screen.getByTestId('location-display')).toHaveTextContent(
        '/busca?termo=vela%20iridium%20titan%20160'
      );
    });
  });

  it('HomePage exibe erro em pt-BR quando permissão do microfone é negada e permite fechar', async () => {
    (window as SpeechWindow).SpeechRecognition = FakeSpeechRecognition;
    const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});

    renderWithProviders(<HomePage />);

    const micBtn = await screen.findByRole('button', { name: 'Buscar por voz' });
    fireEvent.click(micBtn);

    act(() => {
      FakeSpeechRecognition.latest?.triggerError('not-allowed');
    });

    const alert = screen.getByRole('alert');
    expect(alert).toHaveTextContent('Permissão de microfone negada');

    fireEvent.click(screen.getByRole('button', { name: 'Fechar aviso de busca por voz' }));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(consoleErrorSpy).not.toHaveBeenCalled();
  });

  it('BuscaPage sincroniza termo da URL e atualiza busca ao concluir reconhecimento por voz', async () => {
    (window as SpeechWindow).webkitSpeechRecognition = FakeSpeechRecognition;

    renderWithProviders(
      <Routes>
        <Route
          path="/busca"
          element={
            <>
              <BuscaPage />
              <LocationSpy />
            </>
          }
        />
      </Routes>,
      ['/busca?termo=oleo']
    );

    const searchInput = await screen.findByRole('searchbox', {
      name: 'Refinar busca de peças',
    });
    expect(searchInput).toHaveValue('oleo');

    const micBtn = screen.getByRole('button', { name: 'Buscar por voz' });
    fireEvent.click(micBtn);

    act(() => {
      FakeSpeechRecognition.latest?.triggerResult('pneu traseiro', true);
    });

    await waitFor(() => {
      expect(screen.getByTestId('location-display')).toHaveTextContent(
        '/busca?termo=pneu+traseiro'
      );
    });
    expect(screen.getByRole('searchbox', { name: 'Refinar busca de peças' })).toHaveValue(
      'pneu traseiro'
    );
  });

  it('Layout exibe busca por voz na topbar fora do painel lojista e oculta dentro de /lojista', () => {
    (window as SpeechWindow).SpeechRecognition = FakeSpeechRecognition;

    const { unmount } = renderWithProviders(
      <Routes>
        <Route element={<Layout />}>
          <Route path="/garagem" element={<div>Garagem</div>} />
          <Route path="/busca" element={<LocationSpy />} />
        </Route>
      </Routes>,
      ['/garagem']
    );

    const topVoiceBtn = screen.getByRole('button', { name: 'Buscar por voz' });
    fireEvent.click(topVoiceBtn);

    act(() => {
      FakeSpeechRecognition.latest?.triggerResult('corrente did', true);
    });

    expect(screen.getByTestId('location-display')).toHaveTextContent('/busca?termo=corrente%20did');
    unmount();

    renderWithProviders(
      <Routes>
        <Route element={<Layout />}>
          <Route path="/lojista" element={<div>Painel Lojista</div>} />
        </Route>
      </Routes>,
      ['/lojista']
    );

    expect(screen.getByPlaceholderText('Buscar no inventário...')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Buscar por voz' })).not.toBeInTheDocument();
  });

  it('Layout encerra escuta por voz da topbar ao trocar de rota', () => {
    (window as SpeechWindow).SpeechRecognition = FakeSpeechRecognition;

    renderWithProviders(
      <Routes>
        <Route element={<Layout />}>
          <Route path="/garagem" element={<div>Garagem</div>} />
          <Route path="/" element={<div>Home</div>} />
        </Route>
      </Routes>,
      ['/garagem']
    );

    fireEvent.click(screen.getByRole('button', { name: 'Buscar por voz' }));
    const activeInstance = FakeSpeechRecognition.latest;
    expect(activeInstance).not.toBeNull();
    expect(screen.getByRole('status')).toHaveTextContent('Ouvindo...');

    fireEvent.click(screen.getAllByRole('link', { name: 'Explorar' })[0]);

    expect(activeInstance?.stop).toHaveBeenCalled();
    expect(screen.getByText('Home')).toBeInTheDocument();
  });
});
