import { useEffect, useRef, useState } from 'react';
import { Check, ChevronDown, Moon, Sun, SunMoon } from 'lucide-react';

type ThemePreference = 'system' | 'light' | 'dark';

interface ThemeOption {
  value: ThemePreference;
  shortLabel: string;
  title: string;
  description: string;
  Icon: typeof SunMoon;
}

const THEME_OPTIONS: ThemeOption[] = [
  {
    value: 'system',
    shortLabel: 'Sistema',
    title: 'Automático (Sistema)',
    description: 'Segue o padrão do dispositivo',
    Icon: SunMoon,
  },
  {
    value: 'light',
    shortLabel: 'Claro',
    title: 'Modo claro',
    description: 'Fundo claro e alto brilho',
    Icon: Sun,
  },
  {
    value: 'dark',
    shortLabel: 'Escuro',
    title: 'Modo escuro',
    description: 'Conforto em ambientes escuros',
    Icon: Moon,
  },
];

const STORAGE_KEY = 'radarpecas:theme';
const DARK_SCHEME = '(prefers-color-scheme: dark)';

function parsePreference(value: string | null | undefined): ThemePreference {
  return value === 'light' || value === 'dark' ? value : 'system';
}

export function ThemeSelector() {
  const [preference, setPreference] = useState(() =>
    parsePreference(document.documentElement.dataset.themePreference),
  );
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);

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

  useEffect(() => {
    if (!open) return;

    function handleClickOutside(event: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setOpen(false);
        triggerRef.current?.focus();
      }
    }

    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [open]);

  function selectPreference(next: ThemePreference) {
    setPreference(next);
    setOpen(false);
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {
      // The current tab can still change themes without storage.
    }
  }

  const currentOption = THEME_OPTIONS.find((opt) => opt.value === preference) ?? THEME_OPTIONS[0];
  const ActiveIcon = currentOption.Icon;

  return (
    <div ref={containerRef} className="theme-selector">
      <button
        ref={triggerRef}
        type="button"
        className="theme-selector-trigger"
        aria-label={`Tema: ${currentOption.shortLabel}`}
        aria-expanded={open}
        aria-haspopup="listbox"
        title={`Tema atual: ${currentOption.title}`}
        onClick={() => setOpen((prev) => !prev)}
      >
        <ActiveIcon size={16} className="theme-selector-icon" aria-hidden="true" />
        <span className="theme-selector-prefix">Tema:</span>
        <span className="theme-selector-value">{currentOption.shortLabel}</span>
        <ChevronDown
          size={14}
          className={`theme-selector-chevron${open ? ' open' : ''}`}
          aria-hidden="true"
        />
      </button>

      {open && (
        <div className="theme-selector-menu" role="listbox" aria-label="Opções de tema">
          <div className="theme-selector-menu-header">Aparência</div>
          {THEME_OPTIONS.map((option) => {
            const selected = option.value === preference;
            const OptionIcon = option.Icon;
            return (
              <button
                key={option.value}
                type="button"
                role="option"
                aria-selected={selected}
                className={`theme-selector-option${selected ? ' is-selected' : ''}`}
                onClick={() => selectPreference(option.value)}
              >
                <span className="theme-selector-option-icon" aria-hidden="true">
                  <OptionIcon size={16} />
                </span>
                <span className="theme-selector-option-text">
                  <span className="theme-selector-option-title">{option.title}</span>
                  <span className="theme-selector-option-desc">{option.description}</span>
                </span>
                {selected && (
                  <Check size={15} className="theme-selector-option-check" aria-hidden="true" />
                )}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}
