import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { User } from '../../auth/AuthContext';
import { AuthContext } from '../../auth/auth-context';
import { makeAuthValue } from '../../test/auth-fixture';
import { Layout } from '../Layout';

vi.mock('virtual:pwa-register', () => ({
  registerSW: vi.fn(() => async () => {}),
}));

const userMock: User = {
  id: 'u-1',
  nome: 'Lucas Oliveira',
  email: 'lucas@example.test',
  tipoUsuario: 'MOTOCICLISTA',
};

afterEach(cleanup);

describe('Layout', () => {
  it.each(['/busca', '/garagem'])(
    'mantém .userbox sem marginLeft inline na rota %s para ancorar perfil à direita no mobile',
    (rota) => {
      const { container } = render(
        <AuthContext.Provider value={makeAuthValue({ user: userMock })}>
          <MemoryRouter initialEntries={[rota]}>
            <Routes>
              <Route element={<Layout />}>
                <Route path="*" element={<div>Conteúdo</div>} />
              </Route>
            </Routes>
          </MemoryRouter>
        </AuthContext.Provider>,
      );

      const userbox = container.querySelector('.userbox') as HTMLElement | null;
      expect(userbox).not.toBeNull();
      expect(userbox?.style.marginLeft).toBe('');

      const menuUsuarioBtn = screen.getByRole('button', { name: 'Menu do Usuário' });
      expect(userbox).toContainElement(menuUsuarioBtn);
    },
  );
});
