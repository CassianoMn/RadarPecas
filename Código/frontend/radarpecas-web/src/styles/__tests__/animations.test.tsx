import { act, cleanup, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthContext } from '../../auth/auth-context';
import type { User } from '../../auth/AuthContext';
import { makeAuthValue } from '../../test/auth-fixture';
import { Layout } from '../../components/Layout';
import { LojistaPage } from '../../pages/LojistaPage';
import { LojasPage } from '../../pages/LojasPage';
import { LojistaResumoTab } from '../../pages/lojista/LojistaResumoTab';

const lojistaTeste: User = {
  id: 'lojista-1',
  nome: 'Oficina Central',
  email: 'oficina@example.test',
  tipoUsuario: 'LOJISTA',
  lojaId: 'loja-1',
  nomeLoja: 'Oficina Central Motos',
};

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

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('Animações e microinterações Web (#72)', () => {
  it('Layout aplica classes de transição de página em rotas padrão e largura total', () => {
    const { container, unmount } = render(
      <AuthContext.Provider value={makeAuthValue({})}>
        <MemoryRouter initialEntries={['/garagem']}>
          <Routes>
            <Route element={<Layout />}>
              <Route path="/garagem" element={<div>Conteúdo Garagem</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </AuthContext.Provider>
    );

    const standardTransition = container.querySelector('.content-wrap.page-transition-enter');
    expect(standardTransition).toBeInTheDocument();
    expect(standardTransition).toHaveTextContent('Conteúdo Garagem');
    unmount();

    const { container: fullContainer } = render(
      <AuthContext.Provider value={makeAuthValue({})}>
        <MemoryRouter initialEntries={['/']}>
          <Routes>
            <Route element={<Layout />}>
              <Route path="/" element={<div>Mapa Inicial</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </AuthContext.Provider>
    );

    const fullTransition = fullContainer.querySelector(
      '.page-transition-enter.page-transition-enter--full'
    );
    expect(fullTransition).toBeInTheDocument();
    expect(fullTransition).toHaveTextContent('Mapa Inicial');
  });

  it('LojistaResumoTab aplica entrada escalonada nos 4 cartões de KPI', () => {
    const { container } = render(
      <LojistaResumoTab
        dashboard={{
          lojaId: 'loja-1',
          totalProdutosCadastrados: 12,
          totalItensEstoqueBaixo: 2,
          buscasRadar24h: 48,
          totalOfertasAtivas: 10,
          totalAvaliacoes: 5,
          maisProcuradosRegiao: [],
        }}
        estoque={[]}
        ofertasAtivasCount={10}
        maisProcuradosNormalizados={[]}
        onChangeTab={vi.fn()}
        onExportCsv={vi.fn()}
        onQuickUpdateItem={vi.fn(async () => {})}
        onEditFoto={vi.fn()}
      />
    );

    expect(screen.getByText('Dashboard da Loja')).toBeInTheDocument();
    const kpiCards = container.querySelectorAll('.lojista-kpi-card.stagger-item');
    expect(kpiCards).toHaveLength(4);
    expect(kpiCards[0]).toHaveStyle('--stagger-index: 0');
    expect(kpiCards[3]).toHaveStyle('--stagger-index: 3');
  });

  it('LojistaPage renderiza spinner animado no carregamento e tab-transition-enter após carregar', async () => {
    let resolveMinhaLoja: ((res: Response) => void) | null = null;
    const minhaLojaPromise = new Promise<Response>((resolve) => {
      resolveMinhaLoja = resolve;
    });

    const lojaAtiva = {
      id: 'loja-1',
      usuarioId: 'lojista-1',
      nomeFantasia: 'Oficina Central Motos',
      cnpj: '12345678000190',
      enderecoCompleto: 'Av. Ivo de Carvalho, 100 - Itabaiana/SE',
      latitude: -10.685,
      longitude: -37.425,
      telefoneContato: '79999990000',
      emailContato: 'oficina@example.test',
      horariosFuncionamento: null,
      fotoPerfilUrl: null,
      galeriaFotosUrls: [],
      ativa: true,
      mediaAvaliacao: 4.8,
      totalAvaliacoes: 5,
    };

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/lojas/minha-loja')) return minhaLojaPromise;
      if (url.includes('/pecas')) return mockJsonResponse({ items: [] });
      if (url.endsWith('/modelos-moto')) return mockJsonResponse([]);
      if (url.includes('/estoque')) return mockJsonResponse({ items: [] });
      if (url.endsWith('/dashboard')) {
        return mockJsonResponse({
          lojaId: 'loja-1',
          nomeLoja: 'Oficina Central Motos',
          totalProdutosCadastrados: 0,
          totalItensEstoqueBaixo: 0,
          totalOfertasAtivas: 0,
          buscasRadar24h: 0,
          totalVisualizacoesOfertas: 0,
          totalCliquesOfertas: 0,
          mediaAvaliacaoLoja: 4.8,
          totalAvaliacoes: 5,
          itensEstoqueCritico: [],
          ofertasMaisAcessadas: [],
          maisProcuradosRegiao: [],
        });
      }
      return mockJsonResponse({});
    });

    const { container } = render(
      <AuthContext.Provider value={makeAuthValue({ user: lojistaTeste })}>
        <MemoryRouter initialEntries={['/lojista']}>
          <LojistaPage />
        </MemoryRouter>
      </AuthContext.Provider>
    );

    expect(container.querySelector('.lojista-loading-wrap .icon-spin')).toBeInTheDocument();

    await act(async () => {
      resolveMinhaLoja?.(mockJsonResponse(lojaAtiva));
    });

    await waitFor(() => {
      expect(container.querySelector('.tab-transition-enter')).toBeInTheDocument();
    });
  });

  it('LojasPage aplica stagger-item com índices sequenciais nos cartões de loja', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      mockJsonResponse({
        items: [
          {
            id: 'loja-1',
            nomeFantasia: 'Moto Peças Centro',
            enderecoCompleto: 'Rua Principal, 10',
            latitude: -10.68,
            longitude: -37.42,
            mediaAvaliacao: 4.7,
            totalAvaliacoes: 12,
            ativa: true,
          },
          {
            id: 'loja-2',
            nomeFantasia: 'Oficina Duas Rodas',
            enderecoCompleto: 'Av. Secundária, 220',
            latitude: -10.69,
            longitude: -37.43,
            mediaAvaliacao: 0,
            totalAvaliacoes: 0,
            ativa: true,
          },
        ],
        page: 1,
        pageSize: 12,
        totalCount: 2,
        totalPages: 1,
        hasNextPage: false,
      })
    );

    const { container } = render(
      <MemoryRouter>
        <LojasPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Moto Peças Centro')).toBeInTheDocument();
    });

    const storeCards = container.querySelectorAll('.store-catalog-card.stagger-item');
    expect(storeCards).toHaveLength(2);
    expect(storeCards[0]).toHaveStyle('--stagger-index: 0');
    expect(storeCards[1]).toHaveStyle('--stagger-index: 1');
  });
});
