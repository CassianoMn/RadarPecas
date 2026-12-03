import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useAuth } from '../auth/useAuth';
import { ActiveMotoContext } from './active-moto-context';
import type { ActiveMoto } from './active-moto-context';

export type { ActiveMoto } from './active-moto-context';

function getStorageKey(userId?: string | null): string | null {
  return userId ? `radarpecas:active_moto:${userId}` : null;
}

function isValidActiveMoto(value: unknown): value is ActiveMoto {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Record<string, unknown>;
  return (
    typeof candidate.id === 'string' &&
    candidate.id.length > 0 &&
    typeof candidate.modeloMotoId === 'number' &&
    Number.isFinite(candidate.modeloMotoId) &&
    typeof candidate.anoFabricacao === 'number' &&
    Number.isFinite(candidate.anoFabricacao) &&
    typeof candidate.marca === 'string' &&
    typeof candidate.modelo === 'string'
  );
}

function lerMotoSalva(userId: string | null): ActiveMoto | null {
  const key = getStorageKey(userId);
  if (!key) return null;

  try {
    const saved = localStorage.getItem(key);
    if (!saved) return null;
    const parsed: unknown = JSON.parse(saved);
    return isValidActiveMoto(parsed) ? parsed : null;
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

    setSelecao((atual) => (atual.userId === userId ? atual : { userId, moto: lerMotoSalva(userId) }));
  }, [userId]);

  const setActiveMoto = useCallback(
    (moto: ActiveMoto | null) => {
      const key = getStorageKey(userId);
      if (!key) return;

      setSelecao({ userId, moto });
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

  const value = useMemo(() => ({ activeMoto, setActiveMoto }), [activeMoto, setActiveMoto]);

  return (
    <ActiveMotoContext.Provider value={value}>
      {children}
    </ActiveMotoContext.Provider>
  );
}

