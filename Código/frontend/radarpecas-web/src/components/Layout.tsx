import { useCallback, useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import {
  Link,
  NavLink,
  Outlet,
  useLocation,
  useNavigate,
} from 'react-router-dom';
import { UserCircle, WifiOff } from 'lucide-react';
import { useAuth } from '../auth/useAuth';
import { useOnlineStatus } from '../hooks/useOnlineStatus';
import { useVoiceSearch } from '../hooks/useVoiceSearch';
import { prefetchRoute } from '../lib/routePrefetch';
import { MobileTabBar } from './MobileTabBar';
import { ThemeSelector } from './ThemeSelector';
import { VoiceSearchButton, VoiceSearchFeedback } from './VoiceSearchButton';
import { ArrowLeftIcon, RadarLogo, SearchIcon } from './ui';

export function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const isOnline = useOnlineStatus();

  const [needRefresh, setNeedRefresh] = useState(false);
  const updateSwRef = useRef<((reloadPage?: boolean) => Promise<void>) | null>(null);

  useEffect(() => {
    let active = true;
    let timerId: number | undefined;

    const scheduleRegister = () => {
      timerId = window.setTimeout(() => {
        if (!active) return;
        void import('virtual:pwa-register')
          .then(({ registerSW }) => {
            if (!active) return;
            const update = registerSW({
              onNeedRefresh() {
                if (active) setNeedRefresh(true);
              },
            });
            updateSwRef.current = update;
          })
          .catch(() => {});
      }, 300);
    };

    if (document.readyState === 'complete') {
      scheduleRegister();
    } else {
      window.addEventListener('load', scheduleRegister, { once: true });
    }

    return () => {
      active = false;
      window.removeEventListener('load', scheduleRegister);
      if (timerId !== undefined) window.clearTimeout(timerId);
    };
  }, []);

  const [topSearch, setTopSearch] = useState('');
  const [showUserDropdown, setShowUserDropdown] = useState(false);
  const userDropdownRef = useRef<HTMLDivElement>(null);
  const triggerButtonRef = useRef<HTMLButtonElement>(null);

  const isHome = location.pathname === '/';
  const isLojistaPanel =
    location.pathname === '/lojista' || location.pathname.startsWith('/lojista/');
  const isFullWidth = isHome || isLojistaPanel;
  const isAuthPage =
    location.pathname === '/login' || location.pathname === '/cadastro';
  const isOfertaDetalhe = location.pathname.startsWith('/ofertas/');
  const isLojistaUser = user?.tipoUsuario === 'LOJISTA';
  const showMobileTabBar = !isAuthPage && !isLojistaPanel && !isOfertaDetalhe;

  useEffect(() => {
    setShowUserDropdown(false);
  }, [location.pathname]);

  useEffect(() => {
    function handleClickOutside(event: MouseEvent | TouchEvent) {
      if (
        userDropdownRef.current &&
        !userDropdownRef.current.contains(event.target as Node)
      ) {
        setShowUserDropdown(false);
      }
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setShowUserDropdown(false);
        triggerButtonRef.current?.focus();
      }
    }

    if (showUserDropdown) {
      document.addEventListener('mousedown', handleClickOutside);
      document.addEventListener('touchstart', handleClickOutside);
      document.addEventListener('keydown', handleKeyDown);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('touchstart', handleClickOutside);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [showUserDropdown]);

  function handleLogout() {
    logout();
    setShowUserDropdown(false);
    navigate('/login');
  }

  function handleTopSearchSubmit(e: FormEvent) {
    e.preventDefault();
    if (topSearch.trim()) {
      navigate(`/busca?termo=${encodeURIComponent(topSearch.trim())}`);
    }
  }

  const handleTopVoiceResult = useCallback(
    (spokenTerm: string) => {
      const clean = spokenTerm.trim();
      setTopSearch(clean);
      if (clean) {
        navigate(`/busca?termo=${encodeURIComponent(clean)}`);
      }
    },
    [navigate]
  );

  const voice = useVoiceSearch({ onResult: handleTopVoiceResult });
  const { stop: stopVoice, clearError: clearVoiceError } = voice;

  useEffect(() => {
    stopVoice();
    clearVoiceError();
  }, [location.pathname, stopVoice, clearVoiceError]);

  function handleGoBack() {
    if (window.history.length > 1) {
      navigate(-1);
    } else {
      navigate('/');
    }
  }

  return (
    <div className="shell">
      <a className="skip-link" href="#conteudo">
        Pular para o conteúdo
      </a>

      <header className="topbar">
        {!isHome && !isAuthPage && !isLojistaPanel && (
          <button
            type="button"
            className="topbar-back-btn"
            onClick={handleGoBack}
            aria-label="Voltar para a tela anterior"
            title="Voltar"
          >
            <ArrowLeftIcon size={18} />
          </button>
        )}

        <Link
          className="brand-wrapper"
          to={isLojistaUser ? '/lojista' : '/'}
          onMouseEnter={() => prefetchRoute(isLojistaUser ? '/lojista' : '/')}
        >
          <div className="brand-logo-icon">
            <RadarLogo size={32} />
          </div>
          <span className="brand-text">RadarPeças</span>
        </Link>

        {!isAuthPage && (
          <nav className="nav" aria-label="Navegação Principal">
            <NavLink
              to="/"
              end
              onMouseEnter={() => prefetchRoute('/')}
              onFocus={() => prefetchRoute('/')}
              className={({ isActive }) => (isActive ? 'active' : '')}
            >
              Explorar
            </NavLink>
            <NavLink
              to="/lojas"
              onMouseEnter={() => prefetchRoute('/lojas')}
              onFocus={() => prefetchRoute('/lojas')}
              className={({ isActive }) => (isActive ? 'active' : '')}
            >
              Lojas
            </NavLink>
            <NavLink
              to="/busca?apenasPromocoes=true"
              onMouseEnter={() => prefetchRoute('/busca')}
              onFocus={() => prefetchRoute('/busca')}
              className={
                location.pathname === '/busca' ? 'active' : ''
              }
            >
              Explorar Produtos
            </NavLink>
            {isLojistaUser && (
              <NavLink
                to="/lojista"
                onMouseEnter={() => prefetchRoute('/lojista')}
                onFocus={() => prefetchRoute('/lojista')}
                className={({ isActive }) => (isActive ? 'active' : '')}
              >
                Dashboard
              </NavLink>
            )}
          </nav>
        )}

        {!isHome && !isAuthPage && (
          <form
            onSubmit={handleTopSearchSubmit}
            className={`topbar-search-form ${!isLojistaPanel ? 'topbar-search-form--with-voice' : ''}`}
            role="search"
          >
            <span className="topbar-search-icon" aria-hidden="true">
              <SearchIcon size={16} />
            </span>
            <input
              type="search"
              className="topbar-search-input"
              placeholder={
                isLojistaPanel ? 'Buscar no inventário...' : 'Buscar peças...'
              }
              value={topSearch}
              onChange={(e) => setTopSearch(e.target.value)}
              aria-label="Buscar peças rapidamente"
            />
            {!isLojistaPanel && (
              <>
                <VoiceSearchButton
                  isSupported={voice.isSupported}
                  isListening={voice.isListening}
                  onClick={voice.toggle}
                  iconSize={16}
                />
                <VoiceSearchFeedback
                  isListening={voice.isListening}
                  transcript={voice.transcript}
                  error={voice.error}
                  onDismissError={voice.clearError}
                  compact
                />
              </>
            )}
          </form>
        )}

        <div className="userbox">
          {!isAuthPage && !isLojistaUser && (
            <Link
              className="btn-garage-top"
              to="/garagem"
              onMouseEnter={() => prefetchRoute('/garagem')}
              onFocus={() => prefetchRoute('/garagem')}
            >
              Garagem Virtual
            </Link>
          )}

          {isLojistaPanel && (
            <Link className="btn-garage-top" to="/">
              Ver site
            </Link>
          )}

          <ThemeSelector />

          {user ? (
            <div ref={userDropdownRef} style={{ position: 'relative' }}>
              <button
                ref={triggerButtonRef}
                type="button"
                className={
                  isLojistaUser
                    ? `lojista-badge-btn${showUserDropdown ? ' open' : ''}`
                    : `avatar-badge${showUserDropdown ? ' open' : ''}`
                }
                onClick={() => setShowUserDropdown((v) => !v)}
                title={user.nome}
                aria-label="Menu do Usuário"
                aria-expanded={showUserDropdown}
                aria-haspopup="true"
              >
                {isLojistaUser ? (
                  <>
                    <UserCircle size={18} />
                    <span>{user.nome}</span>
                  </>
                ) : (
                  (user.nome || 'U').slice(0, 2).toUpperCase()
                )}
              </button>

              {showUserDropdown && (
                <div
                  className="user-dropdown-menu"
                  role="menu"
                  aria-label="Opções do usuário"
                >
                  <div className="user-dropdown-header">
                    <strong>{user.nome}</strong>
                    <small>{user.email}</small>
                  </div>
                  <div className="user-dropdown-body">
                    {isLojistaUser && (
                      <>
                        <NavLink
                          to="/lojista"
                          role="menuitem"
                          className={({ isActive }) =>
                            `user-dropdown-item${isActive ? ' active' : ''}`
                          }
                          onClick={() => setShowUserDropdown(false)}
                        >
                          Painel Lojista
                        </NavLink>
                        <NavLink
                          to="/"
                          role="menuitem"
                          className="user-dropdown-item"
                          onClick={() => setShowUserDropdown(false)}
                        >
                          Ver site público
                        </NavLink>
                      </>
                    )}
                    <NavLink
                      to="/garagem"
                      role="menuitem"
                      className={({ isActive }) =>
                        `user-dropdown-item${isActive ? ' active' : ''}`
                      }
                      onClick={() => setShowUserDropdown(false)}
                    >
                      Minha Garagem
                    </NavLink>
                    <NavLink
                      to="/perfil"
                      role="menuitem"
                      className={({ isActive }) =>
                        `user-dropdown-item${isActive ? ' active' : ''}`
                      }
                      onClick={() => setShowUserDropdown(false)}
                    >
                      Gerenciar Conta
                    </NavLink>
                  </div>
                  <button
                    type="button"
                    role="menuitem"
                    onClick={handleLogout}
                    className="user-dropdown-logout"
                  >
                    Sair da Conta
                  </button>
                </div>
              )}
            </div>
          ) : (
            !isAuthPage && (
              <Link
                className="btn btn-outline topbar-login-btn"
                to="/login"
                onMouseEnter={() => prefetchRoute('/login')}
              >
                Entrar
              </Link>
            )
          )}
        </div>
      </header>

      {!isOnline && (
        <div className="offline-banner" role="status">
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
            <WifiOff size={16} aria-hidden="true" />
            Você está offline — mostrando dados salvos.
          </span>
          <button
            type="button"
            className="offline-retry-btn"
            onClick={() => window.location.reload()}
          >
            Tentar de novo
          </button>
        </div>
      )}

      {needRefresh && (
        <div className="sw-update-banner" role="status">
          <span>Nova versão disponível</span>
          <button
            type="button"
            className="sw-update-btn"
            onClick={() => void updateSwRef.current?.(true)}
          >
            Atualizar
          </button>
        </div>
      )}

      <main
        id="conteudo"
        tabIndex={-1}
        className={showMobileTabBar ? 'has-mobile-tab-bar' : undefined}
        style={{ flex: 1, display: 'flex', flexDirection: 'column', minWidth: 0, width: '100%', outline: 'none' }}
      >
        {isFullWidth ? (
          <div key={location.pathname} className="page-transition-enter page-transition-enter--full">
            <Outlet />
          </div>
        ) : (
          <div key={location.pathname} className="content-wrap page-transition-enter">
            <Outlet />
          </div>
        )}
      </main>

      {showMobileTabBar && <MobileTabBar />}
    </div>
  );
}
