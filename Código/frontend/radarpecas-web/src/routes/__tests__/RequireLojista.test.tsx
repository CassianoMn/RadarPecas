import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { afterEach, describe, expect, it } from 'vitest';
import type { User } from '../../auth/AuthContext';
import { AuthContext } from '../../auth/auth-context';
import type { AuthContextValue } from '../../auth/auth-context';
import { makeAuthValue } from '../../test/auth-fixture';
import { RequireLojista } from '../RequireLojista';

const motociclista: User = {
  id: 'motociclista',
  nome: 'Cliente',
  email: 'cliente@example.test',
  tipoUsuario: 'MOTOCICLISTA',
};
const lojista: User = { ...motociclista, id: 'lojista', tipoUsuario: 'LOJISTA' };

function Login() {
  const { state } = useLocation();
  const { from } = (state ?? {}) as { from?: string };
  return <h1>Login vindo de {from}</h1>;
}

function renderizarGuarda(auth: Partial<AuthContextValue>) {
  render(
    <AuthContext.Provider value={makeAuthValue(auth)}>
      <MemoryRouter initialEntries={['/lojista']}>
        <Routes>
          <Route
            path="/lojista"
            element={
              <RequireLojista>
                <h1>Painel do lojista</h1>
              </RequireLojista>
            }
          />
          <Route path="/login" element={<Login />} />
          <Route path="/" element={<h1>Página inicial</h1>} />
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  );
}

afterEach(cleanup);

describe('RequireLojista', () => {
  it('não exibe o painel enquanto a sessão é verificada', () => {
    renderizarGuarda({ user: lojista, loading: true });

    expect(screen.getByText('Carregando...')).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Painel do lojista' })).not.toBeInTheDocument();
  });

  it('envia anônimos ao login com a rota de origem', () => {
    renderizarGuarda({ user: null });

    expect(screen.getByRole('heading', { name: 'Login vindo de /lojista' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Painel do lojista' })).not.toBeInTheDocument();
  });

  it('redireciona motociclistas para a página inicial', () => {
    renderizarGuarda({ user: motociclista });

    expect(screen.getByRole('heading', { name: 'Página inicial' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Painel do lojista' })).not.toBeInTheDocument();
  });

  it('permite o acesso ao painel para lojistas', () => {
    renderizarGuarda({ user: lojista });

    expect(screen.getByRole('heading', { name: 'Painel do lojista' })).toBeInTheDocument();
  });
});
