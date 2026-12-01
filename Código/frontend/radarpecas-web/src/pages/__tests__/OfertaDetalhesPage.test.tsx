import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthContext } from '../../auth/auth-context';
import { ActiveMotoProvider } from '../../context/ActiveMotoContext';
import { api } from '../../lib/api';
import { makeAuthValue } from '../../test/auth-fixture';
import type { OfertaDetalhe } from '../../types';
import { OfertaDetalhesPage } from '../OfertaDetalhesPage';

vi.mock('../../lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../../lib/api')>();
  return {
    ...actual,
    api: vi.fn(),
  };
});

vi.mock('../../components/MiniMapaLoja', () => ({
  default: () => <div data-testid="mini-mapa-mock" />,
}));

const apiMock = vi.mocked(api);

const ofertaMock: OfertaDetalhe = {
  estoqueId: 'oferta-1',
  peca: {
    id: 7,
    sku: 'OLEO-MOBIL-10W30-4T',
    nome: 'Óleo de Motor Mobil Super Moto 4T 10W-30',
    categoria: 'Lubrificantes',
    fotoPecaUrl: '/seed/oleo-mobil-4t.webp',
  },
  loja: {
    id: 'loja-1',
    usuarioId: 'user-loja-1',
    nomeFantasia: 'Radar Motos & Peças Central',
    enderecoCompleto: 'Av. Barão de Maruim, 500 - Aracaju/SE',
    latitude: -10.9184,
    longitude: -37.0492,
    galeriaFotosUrls: ['https://images.unsplash.com/photo-1558981359-219d6364c9c8?w=600'],
    ativa: true,
    mediaAvaliacao: 5,
    totalAvaliacoes: 2,
  },
  compatibilidades: [],
  quantidadeEstoque: 10,
  precoVenda: 38,
  emPromocao: false,
  precoEfetivo: 38,
  promocaoAtiva: false,
  visualizacoes: 15,
  cliques: 4,
};

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('OfertaDetalhesPage', () => {
  it('exibe somente a imagem correspondente à peça e ignora galeria genérica da loja', async () => {
    apiMock.mockResolvedValue(ofertaMock);

    render(
      <AuthContext.Provider value={makeAuthValue({ user: null })}>
        <ActiveMotoProvider>
          <MemoryRouter initialEntries={['/ofertas/oferta-1']}>
            <Routes>
              <Route path="/ofertas/:id" element={<OfertaDetalhesPage />} />
            </Routes>
          </MemoryRouter>
        </ActiveMotoProvider>
      </AuthContext.Provider>,
    );

    const imgProduto = await screen.findByRole('img', {
      name: 'Óleo de Motor Mobil Super Moto 4T 10W-30',
    });
    expect(imgProduto).toHaveAttribute('src', '/seed/oleo-mobil-4t.webp');

    const todasImagens = screen.getAllByRole('img');
    expect(todasImagens).toHaveLength(1);
    expect(screen.queryByAltText(/Foto miniatura/i)).not.toBeInTheDocument();
  });
});
