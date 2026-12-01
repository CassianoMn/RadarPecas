import '@testing-library/jest-dom/vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import type { User } from '../../auth/AuthContext';
import { AuthContext } from '../../auth/auth-context';
import { makeAuthValue } from '../../test/auth-fixture';
import { RequireAuth } from '../RequireAuth';

function LoginProbe() {
  const location = useLocation();
  const state = location.state as { from?: string } | null;
  return <div>Tela de Login (origem: {state?.from ?? 'nenhuma'})</div>;
}

describe('RequireAuth', () => {
  it('exibe indicador de carregamento enquanto loading=true', () => {
    render(
      <AuthContext.Provider value={makeAuthValue({ loading: true })}>
        <MemoryRouter initialEntries={['/garagem']}>
          <RequireAuth>
            <div>Conteúdo Protegido</div>
          </RequireAuth>
        </MemoryRouter>
      </AuthContext.Provider>,
    );

    expect(screen.getByText(/Carregando/i)).toBeInTheDocument();
    expect(screen.queryByText('Conteúdo Protegido')).not.toBeInTheDocument();
  });

  it('redireciona usuário anônimo para /login preservando state.from', () => {
    render(
      <AuthContext.Provider value={makeAuthValue({ loading: false, user: null })}>
        <MemoryRouter initialEntries={['/garagem']}>
          <Routes>
            <Route
              path="/garagem"
              element={
                <RequireAuth>
                  <div>Conteúdo Protegido</div>
                </RequireAuth>
              }
            />
            <Route path="/login" element={<LoginProbe />} />
          </Routes>
        </MemoryRouter>
      </AuthContext.Provider>,
    );

    expect(screen.getByText('Tela de Login (origem: /garagem)')).toBeInTheDocument();
  });

  it('renderiza filhos quando o usuário está autenticado', () => {
    const user: User = {
      id: 'u-1',
      nome: 'Lucas',
      email: 'lucas@radarpecas.com.br',
      tipoUsuario: 'MOTOCICLISTA',
    };

    render(
      <AuthContext.Provider value={makeAuthValue({ loading: false, user })}>
        <MemoryRouter initialEntries={['/garagem']}>
          <RequireAuth>
            <div>Conteúdo Protegido</div>
          </RequireAuth>
        </MemoryRouter>
      </AuthContext.Provider>,
    );

    expect(screen.getByText('Conteúdo Protegido')).toBeInTheDocument();
  });
});
