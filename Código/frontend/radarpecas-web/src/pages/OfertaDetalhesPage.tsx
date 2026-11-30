import { Suspense, lazy, useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { BadgeCheck, Check, MapPin, Navigation } from 'lucide-react';
import { api } from '../lib/api';
import { formatMoneyBR } from '../lib/formatters';
import { useActiveMoto } from '../context/useActiveMoto';
import type { OfertaDetalhe } from '../types';
import { Button, Card, CheckIcon, ErrorState, StarIcon } from '../components/ui';
import { SmartImage } from '../components/SmartImage';
import { Skeleton } from '../components/Skeleton';

const MiniMapaLoja = lazy(() => import('../components/MiniMapaLoja'));

export function OfertaDetalhesPage() {
  const { id } = useParams<{ id: string }>();
  const { activeMoto } = useActiveMoto();

  const [oferta, setOferta] = useState<OfertaDetalhe | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [activeThumbIndex, setActiveThumbIndex] = useState(0);
  const [reservado, setReservado] = useState(false);

  const carregarOferta = useCallback((signal?: AbortSignal) => {
    if (!id) return;
    setLoading(true);
    setError('');

    api<OfertaDetalhe>(`/ofertas/${id}`, { signal })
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

  function handleReservar() {
    setReservado(true);
    registrarClique();
    if (oferta?.loja.telefoneContato) {
      const cleanPhone = oferta.loja.telefoneContato.replace(/\D/g, '');
      const msg = encodeURIComponent(
        `Olá! Gostaria de reservar o "${oferta.peca.nome}" (Cód: ${oferta.peca.sku || 'N/A'}) que vi no RadarPeças.`
      );
      window.open(`https://wa.me/55${cleanPhone}?text=${msg}`, '_blank', 'noopener,noreferrer');
    }
  }

  function handleIrAteALoja() {
    if (!oferta) return;
    registrarClique();
    const endereco = encodeURIComponent(oferta.loja.enderecoCompleto);
    window.open(`https://www.google.com/maps/search/?api=1&query=${endereco}`, '_blank', 'noopener,noreferrer');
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

  // Fotos disponíveis
  const galleryPhotos = [
    oferta.peca.fotoPecaUrl,
    ...(oferta.loja.galeriaFotosUrls || []),
  ].filter(Boolean) as string[];

  const precoParcelado = oferta.precoEfetivo / 10;

  // Verificação real de compatibilidade com a moto ativa do motociclista
  const isCompativel = Boolean(
    activeMoto &&
    oferta.compatibilidades?.some(
      (c) =>
        c.marca.toLowerCase() === activeMoto.marca.toLowerCase() &&
        c.modelo.toLowerCase() === activeMoto.modelo.toLowerCase() &&
        (c.anoInicio == null || activeMoto.anoFabricacao >= c.anoInicio) &&
        (c.anoFim == null || activeMoto.anoFabricacao <= c.anoFim)
    )
  );

  return (
    <section className="oferta-detalhe-page">
      {/* Layout em Duas Colunas */}
      <div className="details-layout">
        {/* COLUNA ESQUERDA: FOTO GRANDE + MINIATURAS + ESPECIFICAÇÕES */}
        <div>
          {/* Caixa Principal da Foto */}
          <div className="product-main-photo-wrap">
            {/* Badge de compatibilidade apenas se a moto ativa for realmente compatível */}
            {isCompativel && activeMoto && (
              <div className="badge-photo-topleft">
                <span className="badge-compativel" style={{ padding: '6px 14px', fontSize: '0.78rem' }}>
                  <CheckIcon size={14} /> Compatível com {activeMoto.marca} {activeMoto.modelo} ({activeMoto.anoFabricacao})
                </span>
              </div>
            )}

            <SmartImage
              src={galleryPhotos[activeThumbIndex] || galleryPhotos[0]}
              alt={oferta.peca.nome}
              width={540}
              height={360}
              priority
            />
          </div>

          {/* Miniaturas da Galeria (apenas se houver mais de 1 imagem) */}
          {galleryPhotos.length > 1 && (
            <div className="gallery-thumbs-row">
              {galleryPhotos.map((url, idx) => (
                <button
                  key={idx}
                  type="button"
                  className={`gallery-thumb ${activeThumbIndex === idx ? 'active' : ''}`}
                  onClick={() => setActiveThumbIndex(idx)}
                >
                  <SmartImage src={url} alt={`Foto miniatura ${idx + 1}`} width={72} height={72} />
                </button>
              ))}
            </div>
          )}

          {/* Card de Especificações Técnicas */}
          {oferta.peca.especificacoes && (() => {
            let specs: Record<string, string> = {};
            try {
              specs = JSON.parse(oferta.peca.especificacoes);
            } catch {
              // Fallback: se não for JSON válido, mostra como texto
              return (
                <div style={{ marginTop: 24 }}>
                  <Card title="Especificações Técnicas">
                    <p style={{ margin: 0, fontSize: '0.92rem', lineHeight: 1.6, color: '#334155' }}>
                      {oferta.peca.especificacoes}
                    </p>
                  </Card>
                </div>
              );
            }

            const formatLabel = (key: string) =>
              key
                .replace(/_/g, ' ')
                .replace(/\b\w/g, (c) => c.toUpperCase());

            return (
              <div style={{ marginTop: 24 }}>
                <Card title="Especificações Técnicas">
                  <div className="oferta-specs-grid">
                    {Object.entries(specs).map(([key, value], idx) => (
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
                            color: '#475569',
                            textTransform: 'uppercase',
                            letterSpacing: '0.02em',
                            background: idx % 2 === 0 ? '#f8fafc' : '#ffffff',
                            borderBottom: '1px solid var(--border)',
                          }}
                        >
                          {formatLabel(key)}
                        </div>
                        <div
                          style={{
                            padding: '10px 14px',
                            fontSize: '0.9rem',
                            color: '#0f172a',
                            fontWeight: 600,
                            background: idx % 2 === 0 ? '#f8fafc' : '#ffffff',
                            borderBottom: '1px solid var(--border)',
                          }}
                        >
                          {value}
                        </div>
                      </div>
                    ))}
                  </div>
                </Card>
              </div>
            );
          })()}
        </div>

        {/* COLUNA DIREITA: PREÇO, RESERVA & INFORMAÇÕES DA LOJA */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
          {/* Card de Dados do Produto e Compra */}
          <Card>
            {oferta.peca.sku && (
              <span style={{ fontFamily: 'var(--mono)', fontSize: '0.8rem', color: '#64748b' }}>
                Cód: {oferta.peca.sku}
              </span>
            )}

            <h1 style={{ fontSize: '1.5rem', margin: '6px 0 10px', lineHeight: 1.3 }}>
              {oferta.peca.nome}
            </h1>

            {/* Avaliação em estrelas se houver */}
            {oferta.loja.totalAvaliacoes > 0 && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 16 }}>
                <div style={{ display: 'flex', color: '#f59e0b' }}>
                  <StarIcon size={16} />
                </div>
                <span style={{ fontSize: '0.85rem', color: '#64748b' }}>
                  {oferta.loja.mediaAvaliacao.toFixed(1)} ({oferta.loja.totalAvaliacoes} {oferta.loja.totalAvaliacoes === 1 ? 'avaliação' : 'avaliações'})
                </span>
              </div>
            )}

            {/* Preço e Parcelamento */}
            <div style={{ margin: '14px 0 20px' }}>
              <div style={{ fontSize: '2.1rem', fontWeight: 800, color: '#006375' }}>
                {formatMoneyBR(oferta.precoEfetivo)}
              </div>
              <p style={{ margin: '2px 0 0', fontSize: '0.88rem', color: '#64748b' }}>
                em até 10x de {formatMoneyBR(precoParcelado)} sem juros
              </p>
            </div>

            {/* Botão Reservar na Loja Física (Desktop; no mobile fica fixo na barra inferior) */}
            <div className="desktop-only-reserve">
              <Button
                type="button"
                variant="outline"
                block
                onClick={handleReservar}
                style={{ padding: '12px', fontSize: '0.88rem' }}
              >
                Reservar na Loja Física
              </Button>
            </div>

            {reservado && (
              <p style={{ color: '#006375', fontSize: '0.82rem', textAlign: 'center', marginTop: 8, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 5 }}>
                <Check size={14} aria-hidden="true" />
                Abrindo contato direto com o lojista via WhatsApp...
              </p>
            )}
          </Card>

          {/* Card de Informações da Loja */}
          <Card title="Informações da Loja">
            {/* Cabeçalho da Loja */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 14 }}>
              <div
                style={{
                  width: 44,
                  height: 44,
                  borderRadius: 'var(--radius-sm)',
                  background: '#ddf0f5',
                  color: '#006375',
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
                    color: '#64748b',
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 4,
                  }}
                >
                  <BadgeCheck size={14} color="#006375" aria-hidden="true" />
                  Vendedor Verificado
                </span>
              </div>
            </div>

            {/* Mini Mapa Leaflet interativo da Loja */}
            <Suspense
              fallback={
                <div
                  style={{
                    width: '100%',
                    height: 170,
                    borderRadius: 'var(--radius)',
                    background: '#e2e8f0',
                    marginBottom: 14,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: '#475569',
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

            {/* Endereço */}
            <p style={{ fontSize: '0.85rem', color: '#475569', margin: '0 0 16px', display: 'flex', alignItems: 'flex-start', gap: 6 }}>
              <MapPin size={16} color="#006375" style={{ flexShrink: 0, marginTop: 2 }} aria-hidden="true" />
              <span>{oferta.loja.enderecoCompleto}</span>
            </p>

            {/* Botão Ir até a Loja */}
            <button
              type="button"
              onClick={handleIrAteALoja}
              style={{
                width: '100%',
                padding: '10px 14px',
                borderRadius: 'var(--radius)',
                border: '1px solid var(--border-strong)',
                background: '#f8fafc',
                color: '#334155',
                fontFamily: 'var(--mono)',
                fontSize: '0.82rem',
                fontWeight: 700,
                cursor: 'pointer',
                display: 'inline-flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: 8,
              }}
            >
              <Navigation size={15} aria-hidden="true" /> Ir até a Loja
            </button>
          </Card>
        </div>
      </div>

      {/* Barra fixa inferior de ação mobile */}
      <div className="mobile-offer-action-bar" role="region" aria-label="Ações rápidas da oferta">
        <div className="mobile-offer-price-col">
          <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)', display: 'block' }}>
            Preço à vista
          </span>
          <strong style={{ fontSize: '1.25rem', fontWeight: 800, color: '#006375', lineHeight: 1.1 }}>
            {formatMoneyBR(oferta.precoEfetivo)}
          </strong>
        </div>

        <button
          type="button"
          className="btn btn-primary mobile-offer-reserve-btn"
          onClick={handleReservar}
        >
          Reservar
        </button>

        <button
          type="button"
          className="btn btn-outline mobile-offer-route-btn"
          onClick={handleIrAteALoja}
          aria-label="Ir até a loja no mapa"
          title="Ir até a loja"
        >
          <Navigation size={18} aria-hidden="true" />
        </button>
      </div>
    </section>
  );
}
