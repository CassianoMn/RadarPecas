import { useEffect, useState } from 'react';
import { SunMoon } from 'lucide-react';

type ThemePreference = 'system' | 'light' | 'dark';

const STORAGE_KEY = 'radarpecas:theme';
const DARK_SCHEME = '(prefers-color-scheme: dark)';

function parsePreference(value: string | null | undefined): ThemePreference {
  return value === 'light' || value === 'dark' ? value : 'system';
}

export function ThemeSelector() {
  const [preference, setPreference] = useState(() =>
    parsePreference(document.documentElement.dataset.themePreference),
  );

  useEffect(() => {
    const system = window.matchMedia?.(DARK_SCHEME);
    const apply = () => {
      const dark = preference === 'dark' || (preference === 'system' && system?.matches);
      document.documentElement.dataset.theme = dark ? 'dark' : 'light';
      document.documentElement.dataset.themePreference = preference;
      document.querySelector('meta[name="theme-color"]')?.setAttribute(
        'content',
        dark ? '#09111D' : '#006375',
      );
    };

    apply();
    if (preference === 'system') {
      system?.addEventListener('change', apply);
      return () => system?.removeEventListener('change', apply);
    }
  }, [preference]);

  useEffect(() => {
    function onStorage(event: StorageEvent) {
      if (event.storageArea === localStorage && (event.key === STORAGE_KEY || event.key === null)) {
        setPreference(parsePreference(event.newValue));
      }
    }

    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, []);

  function changePreference(value: string) {
    const next = parsePreference(value);
    setPreference(next);
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {
      // The current tab can still change themes without storage.
    }
  }

  return (
    <label className="theme-selector">
      <SunMoon size={17} aria-hidden="true" />
      <span className="theme-selector-label" aria-hidden="true">
        Tema
      </span>
      <select
        aria-label="Tema"
        title="Tema"
        value={preference}
        onChange={(event) => changePreference(event.target.value)}
      >
        <option value="system">Sistema</option>
        <option value="light">Claro</option>
        <option value="dark">Escuro</option>
      </select>
    </label>
  );
}
