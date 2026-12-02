import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ThemeSelector } from './ThemeSelector';

let systemPreference: EventTarget & { matches: boolean };

beforeEach(() => {
  systemPreference = Object.assign(new EventTarget(), { matches: false });
  vi.stubGlobal('matchMedia', () => systemPreference);
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  localStorage.clear();
  delete document.documentElement.dataset.themePreference;
  delete document.documentElement.dataset.theme;
});

function updateSystemPreference(dark: boolean) {
  act(() => {
    systemPreference.matches = dark;
    systemPreference.dispatchEvent(new Event('change'));
  });
}

describe('ThemeSelector', () => {
  it('tracks system changes and persists explicit choices', () => {
    render(<ThemeSelector />);
    const trigger = screen.getByRole('button', { name: /Tema:/i });

    expect(trigger).toHaveAttribute('aria-label', 'Tema: Sistema');
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
    updateSystemPreference(true);
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');

    fireEvent.click(trigger);
    expect(screen.getByRole('listbox', { name: 'Opções de tema' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('option', { name: /Modo claro/i }));

    expect(localStorage.getItem('radarpecas:theme')).toBe('light');
    expect(trigger).toHaveAttribute('aria-label', 'Tema: Claro');
    updateSystemPreference(false);
    updateSystemPreference(true);
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');

    fireEvent.click(trigger);
    fireEvent.click(screen.getByRole('option', { name: /Modo escuro/i }));
    expect(localStorage.getItem('radarpecas:theme')).toBe('dark');
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');

    fireEvent.click(trigger);
    fireEvent.click(screen.getByRole('option', { name: /Automático \(Sistema\)/i }));
    expect(localStorage.getItem('radarpecas:theme')).toBe('system');
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
  });

  it('initializes from the preference applied before React loads and closes on Escape', () => {
    document.documentElement.dataset.themePreference = 'dark';

    render(<ThemeSelector />);

    const trigger = screen.getByRole('button', { name: 'Tema: Escuro' });
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');

    fireEvent.click(trigger);
    expect(screen.getByRole('option', { name: /Modo escuro/i })).toHaveAttribute(
      'aria-selected',
      'true',
    );

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('listbox', { name: 'Opções de tema' })).not.toBeInTheDocument();
  });

  it('updates when the saved preference changes in another tab', () => {
    render(<ThemeSelector />);

    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'radarpecas:theme',
          newValue: 'dark',
          storageArea: localStorage,
        }),
      );
    });

    expect(screen.getByRole('button', { name: 'Tema: Escuro' })).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
  });
});
