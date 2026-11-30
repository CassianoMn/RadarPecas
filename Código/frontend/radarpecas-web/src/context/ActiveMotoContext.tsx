import { useCallback, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { useAuth } from '../auth/useAuth';
import { ActiveMotoContext } from './active-moto-context';
import type { ActiveMoto } from './active-moto-context';

export type { ActiveMoto } from './active-moto-context';

function getStorageKey(userId?: string | null): string | null {
  return userId ? `radarpecas:active_moto:${userId}` : null;
}

function lerMotoSalva(userId: string | null): ActiveMoto | null {
  const key = getStorageKey(userId);
  if (!key) return null;

  try {
    const saved = localStorage.getItem(key);
    return saved ? (JSON.parse(saved) as ActiveMoto) : null;
  } catch {
    return null;
  }
}

export function ActiveMotoProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const userId = user?.id ?? null;

  const [selecao, setSelecao] = useState(() => ({ userId, moto: lerMotoSalva(userId) }));
  const activeMoto = selecao.userId === userId ? selecao.moto : null;

  useEffect(() => {
    // Descarta a chave sem identificação de conta usada em versões anteriores.
    try {
      localStorage.removeItem('radarpecas:active_moto');
    } catch {
      // ignora erro de storage
    }

    setSelecao((atual) => atual.userId === userId ? atual : { userId, moto: lerMotoSalva(userId) });
  }, [userId]);

  const setActiveMoto = useCallback(
    (moto: ActiveMoto | null) => {
      const key = getStorageKey(userId);
      if (!key) return;

      setSelecao((atual) => atual.userId === userId ? { userId, moto } : atual);
      try {
        if (moto) {
          localStorage.setItem(key, JSON.stringify(moto));
        } else {
          localStorage.removeItem(key);
        }
      } catch {
        // ignora erro de storage
      }
    },
    [userId],
  );

  return (
    <ActiveMotoContext.Provider value={{ activeMoto, setActiveMoto }}>
      {children}
    </ActiveMotoContext.Provider>
  );
}

