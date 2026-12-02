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
    const select = screen.getByRole('combobox', { name: 'Tema' });

    expect(select).toHaveValue('system');
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
    updateSystemPreference(true);
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');

    fireEvent.change(select, { target: { value: 'light' } });
    expect(localStorage.getItem('radarpecas:theme')).toBe('light');
    updateSystemPreference(false);
    updateSystemPreference(true);
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');

    fireEvent.change(select, { target: { value: 'system' } });
    expect(localStorage.getItem('radarpecas:theme')).toBe('system');
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
  });

  it('initializes from the preference applied before React loads', () => {
    document.documentElement.dataset.themePreference = 'dark';

    render(<ThemeSelector />);

    expect(screen.getByRole('combobox', { name: 'Tema' })).toHaveValue('dark');
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
  });

  it('updates when the saved preference changes in another tab', () => {
    render(<ThemeSelector />);

    act(() => {
      window.dispatchEvent(new StorageEvent('storage', {
        key: 'radarpecas:theme',
        newValue: 'dark',
        storageArea: localStorage,
      }));
    });

    expect(screen.getByRole('combobox', { name: 'Tema' })).toHaveValue('dark');
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
  });
});
