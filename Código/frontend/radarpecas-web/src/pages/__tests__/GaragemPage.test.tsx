import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { User } from '../../auth/AuthContext';
import { AuthContext } from '../../auth/auth-context';
import { ActiveMotoProvider } from '../../context/ActiveMotoContext';
import { api } from '../../lib/api';
import { makeAuthValue } from '../../test/auth-fixture';
import type { GaragemItem, OfertaBuscaItem } from '../../types';
import { GaragemPage } from '../GaragemPage';

vi.mock('../../lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../../lib/api')>();
  return {
    ...actual,
    api: vi.fn(),
  };
});

const apiMock = vi.mocked(api);

const motoUser: User = {
  id: 'user-moto-1',
  nome: 'Lucas',
  email: 'lucas@example.test',
  tipoUsuario: 'MOTOCICLISTA',
};

const motosMock: GaragemItem[] = [
  {
    id: 'garagem-1',
    usuarioId: motoUser.id,
    modeloMotoId: 10,
    marca: 'Honda',
    modelo: 'CG 160 Titan',
    anoFabricacao: 2022,
    apelido: 'Titan',
    fotoMotoUrl: '/seed/honda-cg160-titan.webp',
  },
];

const oleoItem: OfertaBuscaItem = {
  estoqueId: 'est-oleo-1',
  pecaId: 7,
  nomePeca: 'Óleo de Motor Mobil Super Moto 4T 10W-30 Semissintético 1L',
  categoria: 'Lubrificantes',
  fotoPecaUrl: '/seed/oleo-mobil-4t.webp',
  lojaId: 'loja-1',
  nomeLoja: 'Radar Motos',
  enderecoCompleto: 'Av. Ivo de Carvalho, 100',
  latitude: -10.685,
  longitude: -37.425,
  mediaAvaliacaoLoja: 5,
  totalAvaliacoesLoja: 1,
  precoVenda: 38,
  emPromocao: false,
  precoEfetivo: 38,
  promocaoAtiva: false,
  quantidadeEstoque: 10,
  compativel: true,
  scoreRecomendacao: 0.9,
};

afterEach(() => {
  cleanup();
  localStorage.clear();
  vi.clearAllMocks();
});

describe('GaragemPage', () => {
  it('carrega categorias reais compatíveis e filtra peças recomendadas ao clicar em Lubrificantes', async () => {
    apiMock.mockImplementation(async (path: string) => {
      if (path === '/garagem') {
        return motosMock;
      }
      if (path === '/pecas/categorias?modeloMotoId=10&anoFabricacao=2022') {
        return ['Freios', 'Lubrificantes'];
      }
      if (path === '/busca?modeloMotoId=10&anoFabricacao=2022&pageSize=4') {
        return { ofertas: { items: [oleoItem], totalCount: 1 } };
      }
      if (path === '/busca?modeloMotoId=10&anoFabricacao=2022&categoria=Lubrificantes&pageSize=4') {
        return { ofertas: { items: [oleoItem], totalCount: 1 } };
      }
      if (path === '/busca?modeloMotoId=10&anoFabricacao=2022&categoria=Freios&pageSize=4') {
        return { ofertas: { items: [], totalCount: 0 } };
      }
      return null;
    });

    render(
      <AuthContext.Provider value={makeAuthValue({ user: motoUser })}>
        <ActiveMotoProvider>
          <MemoryRouter>
            <GaragemPage />
          </MemoryRouter>
        </ActiveMotoProvider>
      </AuthContext.Provider>,
    );

    const btnLubrificantes = await screen.findByRole('button', { name: 'Lubrificantes' });
    expect(screen.getByRole('button', { name: 'Todas' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Freios' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Óleo' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Pastilhas de Freio' })).not.toBeInTheDocument();

    fireEvent.click(btnLubrificantes);

    await waitFor(() => {
      expect(apiMock).toHaveBeenCalledWith(
        '/busca?modeloMotoId=10&anoFabricacao=2022&categoria=Lubrificantes&pageSize=4',
        expect.any(Object),
      );
    });
    expect(
      await screen.findByText('Óleo de Motor Mobil Super Moto 4T 10W-30 Semissintético 1L'),
    ).toBeInTheDocument();

    const verTodas = screen.getByRole('link', { name: /Ver todas as peças compatíveis/i });
    expect(verTodas).toHaveAttribute(
      'href',
      '/busca?modeloMotoId=10&anoFabricacao=2022&categoria=Lubrificantes',
    );

    fireEvent.click(screen.getByRole('button', { name: 'Freios' }));
    expect(
      await screen.findByText('Nenhuma peça compatível encontrada na categoria "Freios".'),
    ).toBeInTheDocument();
  });
});
