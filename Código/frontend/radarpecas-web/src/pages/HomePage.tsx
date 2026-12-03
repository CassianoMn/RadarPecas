import { Suspense, lazy, useCallback, useEffect, useRef, useState } from 'react';
import type { CSSProperties, FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { Clock, MapPin } from 'lucide-react';
import { api } from '../lib/api';
import { formatHorariosFuncionamento } from '../lib/formatters';
import type { Loja } from '../types';
import { EmptyState, FilterIcon, SearchIcon, StarIcon } from '../components/ui';
import { VoiceSearchButton, VoiceSearchFeedback } from '../components/VoiceSearchButton';
import { useVoiceSearch } from '../hooks/useVoiceSearch';
import { Skeleton } from '../components/Skeleton';
import { getStoredUserCoords, setStoredUserCoords } from '../lib/location';
import { buildLojasApiPath, consumeWarmLojas } from '../lib/buscaWarmup';

const MapaExplorar = lazy(() => import('../components/MapaExplorar'));

const CATEGORIAS_FALLBACK = ['Freios', 'Lubrificantes', 'Transmissão', 'Filtros', 'Pneus', 'Elétrica'];

export function HomePage() {
  const navigate = useNavigate();

  const [searchTerm, setSearchTerm] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<string | null>(null);
  const [categories, setCategories] = useState<string[]>(CATEGORIAS_FALLBACK);
  const [lojas, setLojas] = useState<Loja[]>([]);
  const [selectedLojaId, setSelectedLojaId] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [focusTarget, setFocusTarget] = useState<{ lat: number; lon: number; seq: number } | null>(null);

  const lojasAbortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    api<string[]>('/pecas/categorias', { signal: controller.signal })
      .then((cats) => {
        if (!controller.signal.aborted && cats && cats.length > 0) {
          setCategories(cats);
        }
      })
      .catch(() => {});
    return () => controller.abort();
  }, []);

  const carregarLojasPorCoordenadas = useCallback(async (lat?: number, lon?: number) => {
    lojasAbortRef.current?.abort();
    const controller = new AbortController();
    lojasAbortRef.current = controller;

    setLoading(true);
    try {
      const endpoint = buildLojasApiPath(lat, lon);
      const warm = consumeWarmLojas(endpoint);
      const lojasData = warm
        ? await warm
        : await api<Loja[]>(endpoint, {
            signal: controller.signal,
          });
      if (!controller.signal.aborted) {
        setLojas(lojasData ?? []);
      }
    } catch (err) {
      if ((err as Error)?.name === 'AbortError') return;
      setLojas([]);
    } finally {
      if (lojasAbortRef.current === controller) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const storedCoords = getStoredUserCoords();
    if (storedCoords) {
      void carregarLojasPorCoordenadas(storedCoords.lat, storedCoords.lng);
    } else {
      void carregarLojasPorCoordenadas();
    }

    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => {
          setStoredUserCoords({ lat: pos.coords.latitude, lng: pos.coords.longitude });
          void carregarLojasPorCoordenadas(pos.coords.latitude, pos.coords.longitude);
        },
        () => {},
        { timeout: 5000 }
      );
    }

    return () => lojasAbortRef.current?.abort();
  }, [carregarLojasPorCoordenadas]);

  function handleSearchSubmit(e: FormEvent) {
    e.preventDefault();
    if (searchTerm.trim()) {
      navigate(`/busca?termo=${encodeURIComponent(searchTerm.trim())}`);
    } else {
      navigate('/busca');
    }
  }

  const handleVoiceResult = useCallback(
    (spokenTerm: string) => {
      const clean = spokenTerm.trim();
      setSearchTerm(clean);
      if (clean) {
        navigate(`/busca?termo=${encodeURIComponent(clean)}`);
      }
    },
    [navigate]
  );

  const voice = useVoiceSearch({ onResult: handleVoiceResult });

  function handleCategoryClick(cat: string) {
    if (selectedCategory === cat) {
      setSelectedCategory(null);
      navigate('/busca');
    } else {
      setSelectedCategory(cat);
      navigate(`/busca?categoria=${encodeURIComponent(cat)}`);
    }
  }

  function handleCardClick(loja: Loja) {
    setSelectedLojaId(loja.id);
    if (loja.latitude != null && loja.longitude != null) {
      setFocusTarget((prev) => ({
        lat: loja.latitude,
        lon: loja.longitude,
        seq: (prev?.seq ?? 0) + 1,
      }));
    }
  }

  const handleMapLocationChange = useCallback(
    (lat: number, lon: number) => {
      void carregarLojasPorCoordenadas(lat, lon);
    },
    [carregarLojasPorCoordenadas]
  );

  return (
    <div className="explore-container">
      {/* PAINEL LATERAL ESQUERDO */}
      <aside className="explore-sidebar">
        {/* Barra de busca */}
        <div>
          <form onSubmit={handleSearchSubmit} style={{ position: 'relative' }}>
            <span style={{ position: 'absolute', left: 14, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }}>
              <SearchIcon size={18} />
            </span>
            <input
              type="search"
              aria-label="Buscar peças, marcas ou lojas"
              placeholder="Buscar peças, marcas ou lojas..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              style={{
                width: '100%',
                padding: '11px 44px 11px 40px',
                borderRadius: 'var(--radius-pill)',
                border: '1px solid var(--border-strong)',
                fontSize: '1rem',
                outline: 'none',
                background: 'var(--surface)',
              }}
            />
            <VoiceSearchButton
              isSupported={voice.isSupported}
              isListening={voice.isListening}
              onClick={voice.toggle}
              iconSize={18}
            />
          </form>
          <VoiceSearchFeedback
            isListening={voice.isListening}
            transcript={voice.transcript}
            error={voice.error}
            onDismissError={voice.clearError}
          />
        </div>

        {/* Linha de Chips / Categorias */}
        <div style={{ display: 'flex', gap: 8, overflowX: 'auto', paddingBottom: 4, scrollbarWidth: 'none' }}>
          <button
            type="button"
            className="chip"
            style={{
              cursor: 'pointer',
              border: 'none',
              background: 'var(--primary-light)',
              color: 'var(--primary)',
              padding: '6px 12px',
              flexShrink: 0,
            }}
            onClick={() => navigate('/busca')}
          >
            <FilterIcon size={14} /> Filtros
          </button>
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              className="chip chip-muted"
              style={{
                cursor: 'pointer',
                border: '1px solid var(--border)',
                background: selectedCategory === cat ? 'var(--primary)' : 'var(--surface)',
                color: selectedCategory === cat ? 'var(--primary-contrast)' : 'var(--text-secondary)',
                padding: '6px 12px',
                flexShrink: 0,
              }}
              onClick={() => handleCategoryClick(cat)}
            >
              {cat}
            </button>
          ))}
        </div>

        {/* Título de Seção */}
        <div>
          <span
            style={{
              fontFamily: 'var(--mono)',
              fontSize: '0.75rem',
              fontWeight: 700,
              textTransform: 'uppercase',
              letterSpacing: '0.06em',
              color: 'var(--text-muted)',
            }}
          >
            LOJAS PRÓXIMAS EM DESTAQUE
          </span>
        </div>

        {loading && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }} aria-busy="true">
            {[1, 2, 3].map((i) => (
              <div
                key={i}
                style={{
                  background: 'var(--surface)',
                  border: '1px solid var(--border)',
                  borderRadius: 'var(--radius-lg)',
                  padding: 14,
                }}
              >
                <Skeleton width="65%" height={18} style={{ marginBottom: 8 }} />
                <Skeleton width="90%" height={14} style={{ marginBottom: 6 }} />
                <Skeleton width="55%" height={12} />
              </div>
            ))}
          </div>
        )}

        {!loading && lojas.length === 0 && (
          <EmptyState text="Nenhuma loja parceira cadastrada na região no momento." />
        )}

        {/* Lista de Cards de Lojas Reais */}
        {!loading && lojas.length > 0 && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            {lojas.slice(0, 8).map((loja, index) => {
              const isSelected = selectedLojaId === loja.id;

              return (
                <div
                  key={loja.id}
                  onClick={() => handleCardClick(loja)}
                  className="home-store-card stagger-item"
                  style={
                    {
                      '--stagger-index': Math.min(index, 8),
                      background: 'var(--surface)',
                      border: isSelected ? '2px solid var(--primary)' : '1px solid var(--border)',
                      borderRadius: 'var(--radius-lg)',
                      padding: 14,
                      boxShadow: isSelected ? 'var(--shadow)' : 'var(--shadow-sm)',
                      cursor: 'pointer',
                      position: 'relative',
                    } as CSSProperties
                  }
                >
                  <div style={{ position: 'absolute', top: 12, right: 12 }}>
                    <div
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: 2,
                        background: 'var(--bg)',
                        padding: '2px 6px',
                        borderRadius: 4,
                        fontSize: '0.78rem',
                        fontWeight: 700,
                      }}
                    >
                      <StarIcon size={13} />
                      <span>{loja.mediaAvaliacao.toFixed(1)}</span>
                    </div>
                  </div>

                  <h3 style={{ fontSize: '1rem', margin: '0 0 4px', paddingRight: 60 }}>{loja.nomeFantasia}</h3>

                  <p style={{ margin: '0 0 8px', fontSize: '0.82rem', color: 'var(--text-muted)', display: 'flex', alignItems: 'flex-start', gap: 5 }}>
                    <MapPin size={14} color="var(--primary)" style={{ flexShrink: 0, marginTop: 2 }} aria-hidden="true" />
                    <span>
                      {loja.distanciaKm != null
                        ? `${loja.distanciaKm.toFixed(1)} km • ${loja.enderecoCompleto}`
                        : loja.enderecoCompleto}
                    </span>
                  </p>

                  {loja.horariosFuncionamento && (
                    <small style={{ color: 'var(--text-muted)', display: 'flex', alignItems: 'center', gap: 5, fontSize: '0.75rem' }}>
                      <Clock size={13} style={{ flexShrink: 0 }} aria-hidden="true" />
                      <span>{formatHorariosFuncionamento(loja.horariosFuncionamento)}</span>
                    </small>
                  )}
                </div>
              );
            })}

            {lojas.length > 8 && (
              <button
                type="button"
                onClick={() => navigate('/lojas')}
                style={{
                  background: 'var(--surface)',
                  border: '1px solid var(--primary)',
                  color: 'var(--primary)',
                  borderRadius: 'var(--radius-lg)',
                  padding: '10px 14px',
                  fontWeight: 700,
                  fontSize: '0.85rem',
                  cursor: 'pointer',
                  fontFamily: 'inherit',
                }}
              >
                Ver todas as lojas ({lojas.length})
              </button>
            )}
          </div>
        )}
      </aside>

      {/* PAINEL DIREITO: MAPA INTERATIVO CARREGADO SOB DEMANDA */}
      <div className="explore-map-wrapper">
        <Suspense fallback={<div className="explore-map-skeleton" aria-label="Carregando mapa interativo..." />}>
          <MapaExplorar
            lojas={lojas}
            selectedLojaId={selectedLojaId}
            onSelectLoja={setSelectedLojaId}
            onLocationChange={handleMapLocationChange}
            focusTarget={focusTarget}
          />
        </Suspense>
      </div>
    </div>
  );
}
