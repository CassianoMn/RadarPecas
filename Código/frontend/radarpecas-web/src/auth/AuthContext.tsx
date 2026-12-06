import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { api, ApiError, getToken, setToken } from '../lib/api';
import { AuthContext } from './auth-context';

export interface User {
  id: string;
  nome: string;
  email: string;
  tipoUsuario: string;
  dataCadastro?: string;
  lojaId?: string | null;
  nomeLoja?: string | null;
}

interface LoginResponse {
  token: string;
  userId: string;
  nome: string;
  email: string;
  tipoUsuario: string;
  lojaId?: string | null;
  nomeLoja?: string | null;
}

function toLoggedUser(data: LoginResponse): User {
  return {
    id: data.userId,
    nome: data.nome,
    email: data.email,
    tipoUsuario: data.tipoUsuario,
    lojaId: data.lojaId,
    nomeLoja: data.nomeLoja,
  };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(() => Boolean(getToken()));
  const authGenRef = useRef(0);

  const applyLoginResponse = useCallback(
    (data: LoginResponse | null | undefined, errorMessage: string, remember = true): User => {
      if (!data?.token || !data?.userId) {
        throw new ApiError(errorMessage, 500);
      }
      authGenRef.current += 1;
      setToken(data.token, remember);
      const loggedUser = toLoggedUser(data);
      setUser(loggedUser);
      setLoading(false);
      return loggedUser;
    },
    [],
  );

  useEffect(() => {
    const gen = authGenRef.current;
    async function load() {
      if (!getToken()) {
        setLoading(false);
        return;
      }
      try {
        const me = await api<User>('/auth/me');
        if (authGenRef.current === gen) {
          setUser(me);
        }
      } catch (err) {
        if (authGenRef.current !== gen) return;
        if (err instanceof ApiError && (err.status === 401 || err.status === 403)) {
          setToken(null);
          setUser(null);
        }
      } finally {
        if (authGenRef.current === gen) {
          setLoading(false);
        }
      }
    }
    void load();
  }, []);

  const login = useCallback(
    async (email: string, senha: string, remember = true): Promise<User> => {
      const data = await api<LoginResponse>('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email, senha }),
      });
      return applyLoginResponse(data, 'Resposta de login inválida.', remember);
    },
    [applyLoginResponse],
  );

  const registerMotociclista = useCallback(
    async (nome: string, email: string, senha: string): Promise<User> => {
      const data = await api<LoginResponse>('/auth/register-motociclista', {
        method: 'POST',
        body: JSON.stringify({ nome, email, senha }),
      });
      return applyLoginResponse(data, 'Resposta de cadastro inválida.');
    },
    [applyLoginResponse],
  );

  const registerLojista = useCallback(
    async (input: {
      nome: string;
      nomeFantasia: string;
      cnpj?: string;
      email: string;
      senha: string;
      enderecoCompleto?: string;
      latitude?: number;
      longitude?: number;
      telefoneContato?: string;
    }): Promise<User> => {
      const data = await api<LoginResponse>('/auth/register-lojista', {
        method: 'POST',
        body: JSON.stringify({
          nome: input.nome || input.nomeFantasia,
          nomeFantasia: input.nomeFantasia,
          cnpj: input.cnpj,
          email: input.email,
          emailContato: input.email,
          senha: input.senha,
          enderecoCompleto: input.enderecoCompleto,
          latitude: input.latitude,
          longitude: input.longitude,
          telefoneContato: input.telefoneContato,
        }),
      });
      return applyLoginResponse(data, 'Resposta de cadastro de lojista inválida.');
    },
    [applyLoginResponse],
  );

  const refreshUser = useCallback(async () => {
    if (!getToken()) return;
    const gen = authGenRef.current;
    try {
      const me = await api<User>('/auth/me');
      if (authGenRef.current === gen) {
        setUser(me);
      }
    } catch {
      // noop
    }
  }, []);

  const updateProfile = useCallback(
    async (input: { nome: string; email?: string; senhaAtual?: string; novaSenha?: string }) => {
      const updated = await api<User>('/auth/profile', {
        method: 'PUT',
        body: JSON.stringify(input),
      });
      if (updated) {
        setUser((prev) =>
          prev
            ? {
                ...prev,
                nome: updated.nome || prev.nome,
                email: updated.email || prev.email,
                dataCadastro: updated.dataCadastro || prev.dataCadastro,
              }
            : updated,
        );
      }
    },
    [],
  );

  const logout = useCallback(() => {
    authGenRef.current += 1;
    setToken(null);
    setUser(null);
    if (typeof caches !== 'undefined') {
      void caches.keys().then((keys) => {
        keys
          .filter((key) => key.startsWith('radarpecas-api-'))
          .forEach((key) => void caches.delete(key));
      });
    }
  }, []);

  const deleteAccount = useCallback(
    async (senhaAtual: string) => {
      await api<boolean>('/auth/profile', {
        method: 'DELETE',
        body: JSON.stringify({ senhaAtual }),
      });
      if (user?.id) {
        try {
          localStorage.removeItem(`radarpecas:active_moto:${user.id}`);
        } catch {
          // noop
        }
      }
      logout();
    },
    [user, logout],
  );

  const value = useMemo(
    () => ({
      user,
      loading,
      login,
      registerMotociclista,
      registerLojista,
      updateProfile,
      deleteAccount,
      refreshUser,
      logout,
    }),
    [
      user,
      loading,
      login,
      registerMotociclista,
      registerLojista,
      updateProfile,
      deleteAccount,
      refreshUser,
      logout,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
