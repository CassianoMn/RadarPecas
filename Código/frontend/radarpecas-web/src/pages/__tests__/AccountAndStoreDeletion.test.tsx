import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthContext } from '../../auth/auth-context';
import type { User } from '../../auth/AuthContext';
import { ActiveMotoContext } from '../../context/active-moto-context';
import { makeAuthValue } from '../../test/auth-fixture';
import { PerfilPage } from '../PerfilPage';
import { LojistaPage } from '../LojistaPage';

const usuarioTeste: User = {
  id: 'user-1',
  nome: 'Carlos Eduardo',
  email: 'carlos@example.test',
  tipoUsuario: 'MOTOCICLISTA',
};

const lojistaTeste: User = {
  id: 'lojista-1',
  nome: 'Oficina Central',
  email: 'oficina@example.test',
  tipoUsuario: 'LOJISTA',
  lojaId: 'loja-1',
  nomeLoja: 'Oficina Central Motos',
};

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  localStorage.clear();
  sessionStorage.clear();
});

function mockJsonResponse(data: unknown, status = 200, message = 'OK') {
  return new Response(
    JSON.stringify({
      success: status < 400,
      message,
      data,
    }),
    {
      status,
      headers: { 'Content-Type': 'application/json' },
    },
  );
}

describe('Exclusão de conta e desativação/exclusão de loja (#71)', () => {
  it('PerfilPage exige senha e confirmação para excluir conta, trata erro e redireciona ao /login', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(mockJsonResponse([]));

    const deleteAccount = vi
      .fn()
      .mockRejectedValueOnce(new Error('A senha atual informada está incorreta.'))
      .mockResolvedValueOnce(undefined);

    // Importa ApiError para simular erro tipado na primeira tentativa
    const { ApiError } = await import('../../lib/api');
    deleteAccount.mockReset();
    deleteAccount
      .mockRejectedValueOnce(new ApiError('A senha atual informada está incorreta.', 422))
      .mockResolvedValueOnce(undefined);

    render(
      <AuthContext.Provider value={makeAuthValue({ user: usuarioTeste, deleteAccount })}>
        <ActiveMotoContext.Provider
          value={{
            activeMoto: null,
            setActiveMoto: vi.fn(),
          }}
        >
          <MemoryRouter initialEntries={['/perfil']}>
            <Routes>
              <Route path="/perfil" element={<PerfilPage />} />
              <Route path="/login" element={<div>Tela de Login</div>} />
            </Routes>
          </MemoryRouter>
        </ActiveMotoContext.Provider>
      </AuthContext.Provider>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Excluir minha conta' }));
    const dialog = screen.getByRole('dialog');
    expect(dialog).toBeInTheDocument();

    const submitBtn = screen.getByRole('button', { name: 'Excluir conta permanentemente' });
    expect(submitBtn).toBeDisabled();

    fireEvent.change(screen.getByPlaceholderText('Digite sua senha atual'), {
      target: { value: 'SenhaErrada1' },
    });
    expect(submitBtn).toBeDisabled();

    fireEvent.click(
      screen.getByLabelText('Entendo que esta ação é permanente e não pode ser desfeita.'),
    );
    expect(submitBtn).toBeEnabled();

    fireEvent.click(submitBtn);
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'A senha atual informada está incorreta.',
    );

    fireEvent.change(screen.getByPlaceholderText('Digite sua senha atual'), {
      target: { value: 'SenhaForte123' },
    });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(deleteAccount).toHaveBeenLastCalledWith('SenhaForte123');
      expect(screen.getByText('Tela de Login')).toBeInTheDocument();
    });
  });

  it('LojistaPage permite desativar, reativar e excluir a loja exibindo o estado sem loja', async () => {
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

    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = init?.method ?? 'GET';

      if (url.endsWith('/lojas/minha-loja')) return mockJsonResponse(lojaAtiva);
      if (url.includes('/pecas?')) return mockJsonResponse({ items: [] });
      if (url.endsWith('/modelos-moto')) return mockJsonResponse([]);
      if (url.includes('/estoque?')) return mockJsonResponse({ items: [] });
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
      if (url.endsWith('/lojas/loja-1/desativar') && method === 'PATCH') {
        return mockJsonResponse({ ...lojaAtiva, ativa: false });
      }
      if (url.endsWith('/lojas/loja-1/reativar') && method === 'PATCH') {
        return mockJsonResponse({ ...lojaAtiva, ativa: true });
      }
      if (url.endsWith('/lojas/loja-1') && method === 'DELETE') {
        return mockJsonResponse(true);
      }
      return mockJsonResponse({});
    });

    const refreshUser = vi.fn().mockResolvedValue(undefined);

    render(
      <AuthContext.Provider value={makeAuthValue({ user: lojistaTeste, refreshUser })}>
        <MemoryRouter initialEntries={['/lojista']}>
          <Routes>
            <Route path="/lojista" element={<LojistaPage />} />
            <Route path="/perfil" element={<div>Perfil</div>} />
            <Route path="/" element={<div>Home</div>} />
          </Routes>
        </MemoryRouter>
      </AuthContext.Provider>,
    );

    const perfilTabBtn = await screen.findByRole('button', { name: /Perfil da Loja/i });
    fireEvent.click(perfilTabBtn);

    // Desativar loja
    fireEvent.click(await screen.findByRole('button', { name: 'Desativar Loja' }));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar desativação' }));

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        expect.stringContaining('/lojas/loja-1/desativar'),
        expect.objectContaining({ method: 'PATCH' }),
      );
      expect(screen.getByText(/Loja desativada:/i)).toBeInTheDocument();
    });

    // Reativar loja pelo banner superior
    const reativarBtns = screen.getAllByRole('button', { name: 'Reativar Loja' });
    fireEvent.click(reativarBtns[0]);

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        expect.stringContaining('/lojas/loja-1/reativar'),
        expect.objectContaining({ method: 'PATCH' }),
      );
      expect(screen.queryByText(/Loja desativada:/i)).not.toBeInTheDocument();
    });

    // Excluir loja permanentemente
    fireEvent.click(screen.getByRole('button', { name: 'Excluir Loja Permanentemente' }));
    const confirmExcluirBtn = screen.getByRole('button', { name: 'Excluir loja permanentemente' });
    expect(confirmExcluirBtn).toBeDisabled();

    fireEvent.click(
      screen.getByLabelText(
        'Confirmo que desejo excluir permanentemente a loja e todo o seu estoque.',
      ),
    );
    expect(confirmExcluirBtn).toBeEnabled();
    fireEvent.click(confirmExcluirBtn);

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        expect.stringContaining('/lojas/loja-1'),
        expect.objectContaining({ method: 'DELETE' }),
      );
      expect(screen.getByText('Nenhuma loja vinculada à sua conta')).toBeInTheDocument();
    });
  });
});
