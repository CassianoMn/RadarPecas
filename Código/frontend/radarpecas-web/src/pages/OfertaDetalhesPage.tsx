import { Suspense, lazy, useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { BadgeCheck, Check, MapPin, Navigation } from 'lucide-react';
import { api } from '../lib/api';
import { formatMoneyBR } from '../lib/formatters';
import { getStoredUserCoords } from '../lib/location';
import { buildGoogleMapsRouteLink, buildWhatsAppLink } from '../lib/externalLinks';
import { useActiveMoto } from '../context/useActiveMoto';
import type { OfertaDetalhe } from '../types';
import { Card, CheckIcon, ErrorState, StarIcon } from '../components/ui';
import { SmartImage } from '../components/SmartImage';
import { Skeleton } from '../components/Skeleton';

const MiniMapaLoja = lazy(() => import('../components/MiniMapaLoja'));

export function OfertaDetalhesPage() {
  const { id } = useParams<{ id: string }>();
  const { activeMoto } = useActiveMoto();

  const [oferta, setOferta] = useState<OfertaDetalhe | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reservado, setReservado] = useState(false);

  const carregarOferta = useCallback((signal?: AbortSignal) => {
    if (!id) return;
    setLoading(true);
    setError('');

    const stored = getStoredUserCoords();
    const qs = stored
      ? `?userLat=${encodeURIComponent(stored.lat)}&userLon=${encodeURIComponent(stored.lng)}`
      : '';

    api<OfertaDetalhe>(`/ofertas/${id}${qs}`, { signal })
      .then((data) => setOferta(data))
      .catch((err) => {
        if ((err as Error)?.name === 'AbortError') return;
        setError('Oferta não encontrada.');
        setOferta(null);
      })
      .finally(() => {
        if (!signal?.aborted) setLoading(false);
      });
  }, [id]);

  useEffect(() => {
    const controller = new AbortController();
    carregarOferta(controller.signal);
    return () => controller.abort();
  }, [carregarOferta]);

  function registrarClique() {
    if (!oferta) return;
    void api(`/ofertas/${oferta.estoqueId}/clique`, { method: 'POST' }).catch(() => {});
  }

  // As ações são links (<a target="_blank">) de verdade: window.open() era
  // bloqueado pela CSP (default-src 'self' sem child-src) no navegador do PC.
  // O clique aqui só registra a métrica/estado; a navegação é do próprio link.
  function handleReservarClick() {
    setReservado(true);
    registrarClique();
  }

  function handleRotaClick() {
    registrarClique();
  }

  if (loading) {
    return (
      <div className="details-layout" aria-busy="true" aria-label="Carregando detalhes do produto">
        <Skeleton height={340} borderRadius="var(--radius-lg)" />
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <Skeleton height={220} borderRadius="var(--radius-lg)" />
          <Skeleton height={260} borderRadius="var(--radius-lg)" />
        </div>
      </div>
    );
  }
  if (error || !oferta) {
    return <ErrorState text={error || 'Oferta não encontrada.'} onRetry={() => carregarOferta()} />;
  }

  const precoParcelado = oferta.precoEfetivo / 10;

  const mensagemReserva = `Olá! Gostaria de reservar o "${oferta.peca.nome}" (Cód: ${oferta.peca.sku || 'N/A'}) que vi no RadarPeças.`;
  const whatsappLink = buildWhatsAppLink(oferta.loja.telefoneContato, mensagemReserva);
  const rotaLink = buildGoogleMapsRouteLink({
    origem: getStoredUserCoords(),
    destinoCoordenadas:
      oferta.loja.latitude != null && oferta.loja.longitude != null
        ? { lat: oferta.loja.latitude, lng: oferta.loja.longitude }
        : null,
    destinoEndereco: oferta.loja.enderecoCompleto,
  });

  const MARGEM_ANO_COMPATIBILIDADE = 5;
  const isCompativel = Boolean(
    activeMoto &&
    oferta.compatibilidades?.some(
      (c) =>
        c.marca.toLowerCase() === activeMoto.marca.toLowerCase() &&
        c.modelo.toLowerCase() === activeMoto.modelo.toLowerCase() &&
        (c.anoInicio == null || activeMoto.anoFabricacao >= c.anoInicio - MARGEM_ANO_COMPATIBILIDADE) &&
        (c.anoFim == null || activeMoto.anoFabricacao <= c.anoFim + MARGEM_ANO_COMPATIBILIDADE)
    )
  );

  return (
    <section className="oferta-detalhe-page">
      <div className="details-layout">
        <div>
          <div className="product-main-photo-wrap">
            {isCompativel && activeMoto && (
              <div className="badge-photo-topleft">
                <span className="badge-compativel" style={{ padding: '6px 14px', fontSize: '0.78rem' }}>
                  <CheckIcon size={14} /> Compatível com {activeMoto.marca} {activeMoto.modelo} ({activeMoto.anoFabricacao})
                </span>
              </div>
            )}

            <SmartImage
              src={oferta.peca.fotoPecaUrl}
              alt={oferta.peca.nome}
              width={540}
              height={360}
              priority
            />
          </div>

          {oferta.peca.especificacoes && (() => {
            let parsed: unknown;
            try {
              parsed = JSON.parse(oferta.peca.especificacoes);
            } catch {
              parsed = null;
            }

            const isPlainObject =
              parsed !== null && typeof parsed === 'object' && !Array.isArray(parsed);
            if (!isPlainObject) {
              const fallbackText =
                parsed === null ? oferta.peca.especificacoes : String(parsed);
              if (!fallbackText.trim()) return null;
              return (
                <div style={{ marginTop: 24 }}>
                  <Card title="Especificações Técnicas">
                    <p style={{ margin: 0, fontSize: '0.92rem', lineHeight: 1.6, color: 'var(--text-secondary)' }}>
                      {fallbackText}
                    </p>
                  </Card>
                </div>
              );
            }

            const entries = Object.entries(parsed as Record<string, unknown>);
            if (entries.length === 0) return null;

            const formatLabel = (key: string) =>
              key
                .replace(/_/g, ' ')
                .replace(/\b\w/g, (c) => c.toUpperCase());

            const formatValue = (value: unknown) => {
              if (value == null) return '—';
              if (typeof value === 'object') return JSON.stringify(value);
              return String(value);
            };

            return (
              <div style={{ marginTop: 24 }}>
                <Card title="Especificações Técnicas">
                  <div className="oferta-specs-grid">
                    {entries.map(([key, value], idx) => (
                      <div
                        key={key}
                        style={{
                          display: 'contents',
                        }}
                      >
                        <div
                          style={{
                            padding: '10px 14px',
                            fontSize: '0.82rem',
                            fontWeight: 700,
                            fontFamily: 'var(--mono)',
                            color: 'var(--text-secondary)',
                            textTransform: 'uppercase',
                            letterSpacing: '0.02em',
                            background: idx % 2 === 0 ? 'var(--bg)' : 'var(--surface)',
                            borderBottom: '1px solid var(--border)',
                          }}
                        >
                          {formatLabel(key)}
                        </div>
                        <div
                          style={{
                            padding: '10px 14px',
                            fontSize: '0.9rem',
                            color: 'var(--text)',
                            fontWeight: 600,
                            background: idx % 2 === 0 ? 'var(--bg)' : 'var(--surface)',
                            borderBottom: '1px solid var(--border)',
                          }}
                        >
                          {formatValue(value)}
                        </div>
                      </div>
                    ))}
                  </div>
                </Card>
              </div>
            );
          })()}
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
          <Card>
            {oferta.peca.sku && (
              <span style={{ fontFamily: 'var(--mono)', fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                Cód: {oferta.peca.sku}
              </span>
            )}

            <h1 style={{ fontSize: '1.5rem', margin: '6px 0 10px', lineHeight: 1.3 }}>
              {oferta.peca.nome}
            </h1>

            {oferta.loja.totalAvaliacoes > 0 && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 16 }}>
                <div style={{ display: 'flex', color: 'var(--accent-gold)' }}>
                  <StarIcon size={16} />
                </div>
                <span style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>
                  {oferta.loja.mediaAvaliacao.toFixed(1)} ({oferta.loja.totalAvaliacoes} {oferta.loja.totalAvaliacoes === 1 ? 'avaliação' : 'avaliações'})
                </span>
              </div>
            )}

            <div style={{ margin: '14px 0 20px' }}>
              <div style={{ fontSize: '2.1rem', fontWeight: 800, color: 'var(--primary)' }}>
                {formatMoneyBR(oferta.precoEfetivo)}
              </div>
              <p style={{ margin: '2px 0 0', fontSize: '0.88rem', color: 'var(--text-muted)' }}>
                em até 10x de {formatMoneyBR(precoParcelado)} sem juros
              </p>
            </div>

            <div className="desktop-only-reserve">
              {whatsappLink ? (
                <a
                  href={whatsappLink}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn btn-outline btn-block"
                  onClick={handleReservarClick}
                  style={{ padding: '12px', fontSize: '0.88rem' }}
                >
                  Reservar na Loja Física
                </a>
              ) : (
                <button
                  type="button"
                  className="btn btn-outline btn-block"
                  disabled
                  title="Telefone/WhatsApp da loja não informado"
                  style={{ padding: '12px', fontSize: '0.88rem' }}
                >
                  Reservar na Loja Física
                </button>
              )}
            </div>

            {reservado && (
              <p style={{ color: 'var(--primary)', fontSize: '0.82rem', textAlign: 'center', marginTop: 8, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 5 }}>
                <Check size={14} aria-hidden="true" />
                Abrindo contato direto com o lojista via WhatsApp...
              </p>
            )}
          </Card>

          <Card title="Informações da Loja">
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 14 }}>
              <div
                style={{
                  width: 44,
                  height: 44,
                  borderRadius: 'var(--radius-sm)',
                  background: 'var(--primary-light)',
                  color: 'var(--primary)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontWeight: 800,
                  fontSize: '1rem',
                  fontFamily: 'var(--mono)',
                }}
              >
                {oferta.loja.nomeFantasia.slice(0, 2).toUpperCase()}
              </div>
              <div>
                <strong style={{ fontSize: '1rem', display: 'block' }}>{oferta.loja.nomeFantasia}</strong>
                <span
                  style={{
                    fontSize: '0.78rem',
                    color: 'var(--text-muted)',
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 4,
                  }}
                >
                  <BadgeCheck size={14} color="var(--primary)" aria-hidden="true" />
                  Vendedor Verificado
                </span>
              </div>
            </div>

            <Suspense
              fallback={
                <div
                  style={{
                    width: '100%',
                    height: 170,
                    borderRadius: 'var(--radius)',
                    background: 'var(--border)',
                    marginBottom: 14,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: 'var(--text-secondary)',
                    fontSize: '0.82rem',
                  }}
                >
                  Carregando mapa da loja...
                </div>
              }
            >
              <MiniMapaLoja
                latitude={oferta.loja.latitude}
                longitude={oferta.loja.longitude}
                nomeLoja={oferta.loja.nomeFantasia}
                distanciaKm={oferta.distanciaKm}
              />
            </Suspense>

            <p style={{ fontSize: '0.85rem', color: 'var(--text-secondary)', margin: '0 0 16px', display: 'flex', alignItems: 'flex-start', gap: 6 }}>
              <MapPin size={16} color="var(--primary)" style={{ flexShrink: 0, marginTop: 2 }} aria-hidden="true" />
              <span>{oferta.loja.enderecoCompleto}</span>
            </p>

            <a
              href={rotaLink}
              target="_blank"
              rel="noopener noreferrer"
              onClick={handleRotaClick}
              style={{
                width: '100%',
                padding: '10px 14px',
                borderRadius: 'var(--radius)',
                border: '1px solid var(--border-strong)',
                background: 'var(--bg)',
                color: 'var(--text-secondary)',
                fontFamily: 'var(--mono)',
                fontSize: '0.82rem',
                fontWeight: 700,
                cursor: 'pointer',
                display: 'inline-flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: 8,
                textDecoration: 'none',
              }}
            >
              <Navigation size={15} aria-hidden="true" /> Ir até a Loja
            </a>
          </Card>
        </div>
      </div>

      <div className="mobile-offer-action-bar" role="region" aria-label="Ações rápidas da oferta">
        <div className="mobile-offer-price-col">
          <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)', display: 'block' }}>
            Preço à vista
          </span>
          <strong style={{ fontSize: '1.25rem', fontWeight: 800, color: 'var(--primary)', lineHeight: 1.1 }}>
            {formatMoneyBR(oferta.precoEfetivo)}
          </strong>
        </div>

        {whatsappLink ? (
          <a
            href={whatsappLink}
            target="_blank"
            rel="noopener noreferrer"
            className="btn btn-primary mobile-offer-reserve-btn"
            onClick={handleReservarClick}
          >
            Reservar
          </a>
        ) : (
          <button
            type="button"
            className="btn btn-primary mobile-offer-reserve-btn"
            disabled
            title="Telefone/WhatsApp da loja não informado"
          >
            Reservar
          </button>
        )}

        <a
          href={rotaLink}
          target="_blank"
          rel="noopener noreferrer"
          className="btn btn-outline mobile-offer-route-btn"
          onClick={handleRotaClick}
          aria-label="Ir até a loja no mapa"
          title="Ir até a loja"
        >
          <Navigation size={18} aria-hidden="true" />
        </a>
      </div>
    </section>
  );
}
