import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { useLayoutEffect } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { User } from '../../auth/AuthContext';
import { AuthContext } from '../../auth/auth-context';
import { makeAuthValue } from '../../test/auth-fixture';
import { ActiveMotoProvider } from '../ActiveMotoContext';
import type { ActiveMoto } from '../active-moto-context';
import { useActiveMoto } from '../useActiveMoto';

const ana: User = {
  id: 'ana',
  nome: 'Ana',
  email: 'ana@example.test',
  tipoUsuario: 'MOTOCICLISTA',
};
const bia: User = { ...ana, id: 'bia', nome: 'Bia', email: 'bia@example.test' };

const motoAna: ActiveMoto = { id: 'moto-ana', modeloMotoId: 1, marca: 'Honda', modelo: 'CG', anoFabricacao: 2022 };
const motoBia: ActiveMoto = { id: 'moto-bia', modeloMotoId: 2, marca: 'Yamaha', modelo: 'Fazer', anoFabricacao: 2023 };
const chave = (usuario: User) => `radarpecas:active_moto:${usuario.id}`;
const chaveLegada = 'radarpecas:active_moto';

function LeituraDaGaragem({ observar }: { observar?: (moto: ActiveMoto | null) => void }) {
  const { activeMoto, setActiveMoto } = useActiveMoto();

  useLayoutEffect(() => {
    observar?.(activeMoto);
  });

  return (
    <>
      <p>{activeMoto?.modelo ?? 'Sem moto ativa'}</p>
      <button onClick={() => setActiveMoto(motoBia)}>Ativar Fazer</button>
      <button onClick={() => setActiveMoto(null)}>Limpar seleção</button>
    </>
  );
}

function sessao(user: User | null, observar?: (moto: ActiveMoto | null) => void) {
  return (
    <AuthContext.Provider value={makeAuthValue({ user })}>
      <ActiveMotoProvider>
        <LeituraDaGaragem observar={observar} />
      </ActiveMotoProvider>
    </AuthContext.Provider>
  );
}

afterEach(() => {
  cleanup();
  localStorage.clear();
});

describe('ActiveMotoProvider', () => {
  it('mantém a seleção de cada conta ao gravar, limpar e voltar à sessão anterior', () => {
    localStorage.setItem(chave(ana), JSON.stringify(motoAna));
    localStorage.setItem(chaveLegada, JSON.stringify(motoAna));
    const { rerender } = render(sessao(ana));
    expect(screen.getByText('CG')).toBeInTheDocument();
    expect(localStorage.getItem(chaveLegada)).toBeNull();

    rerender(sessao(bia));
    expect(screen.getByText('Sem moto ativa')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Ativar Fazer' }));
    expect(screen.getByText('Fazer')).toBeInTheDocument();
    expect(localStorage.getItem(chave(bia))).toBe(JSON.stringify(motoBia));
    expect(localStorage.getItem(chave(ana))).toBe(JSON.stringify(motoAna));

    fireEvent.click(screen.getByRole('button', { name: 'Limpar seleção' }));
    expect(screen.getByText('Sem moto ativa')).toBeInTheDocument();
    expect(localStorage.getItem(chave(bia))).toBeNull();

    rerender(sessao(ana));
    expect(screen.getByText('CG')).toBeInTheDocument();
    expect(localStorage.getItem(chave(ana))).toBe(JSON.stringify(motoAna));
  });

  it('nunca entrega aos consumidores a moto de outra sessão durante troca ou logout', () => {
    localStorage.setItem(chave(ana), JSON.stringify(motoAna));
    localStorage.setItem(chave(bia), JSON.stringify(motoBia));
    const observar = vi.fn<(moto: ActiveMoto | null) => void>();
    const { rerender } = render(sessao(ana, observar));
    expect(observar).toHaveBeenLastCalledWith(motoAna);

    observar.mockClear();
    rerender(sessao(bia, observar));
    expect(observar).not.toHaveBeenCalledWith(motoAna);
    expect(observar).toHaveBeenLastCalledWith(motoBia);

    observar.mockClear();
    rerender(sessao(null, observar));
    expect(observar).not.toHaveBeenCalledWith(motoBia);
    expect(observar).toHaveBeenLastCalledWith(null);
    expect(screen.getByText('Sem moto ativa')).toBeInTheDocument();
    expect(localStorage.getItem(chave(bia))).toBe(JSON.stringify(motoBia));

    rerender(sessao(bia, observar));
    expect(screen.getByText('Fazer')).toBeInTheDocument();
  });
});
