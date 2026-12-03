import type { User } from '../auth/AuthContext';
import type { AuthContextValue } from '../auth/auth-context';

const dummyUser: User = {
  id: '1',
  nome: 'Teste',
  email: 'teste@example.test',
  tipoUsuario: 'MOTOCICLISTA',
};

export function makeAuthValue(overrides: Partial<AuthContextValue>): AuthContextValue {
  return {
    user: null,
    loading: false,
    login: async () => dummyUser,
    registerMotociclista: async () => dummyUser,
    registerLojista: async () => ({ ...dummyUser, tipoUsuario: 'LOJISTA' }),
    updateProfile: async () => {},
    deleteAccount: async () => {},
    refreshUser: async () => {},
    logout: () => {},
    ...overrides,
  };
}
