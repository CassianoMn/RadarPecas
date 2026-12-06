import { useEffect, useRef } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { escapeHtml } from '../lib/formatters';

interface MiniMapaLojaProps {
  latitude: number;
  longitude: number;
  nomeLoja: string;
  distanciaKm?: number | null;
}

export default function MiniMapaLoja({
  latitude,
  longitude,
  nomeLoja,
  distanciaKm,
}: MiniMapaLojaProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const markerRef = useRef<L.Marker | null>(null);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current, {
      center: [latitude, longitude],
      zoom: 15,
      zoomControl: true,
      scrollWheelZoom: false,
      preferCanvas: true,
    });

    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap',
    }).addTo(map);

    const icon = L.divIcon({
      className: 'mini-map-pin-wrap',
      html: `
        <div style="width: 30px; height: 42px; display: flex; align-items: flex-end; justify-content: center;">
          <svg width="30" height="42" viewBox="0 0 30 42" fill="none" xmlns="http://www.w3.org/2000/svg" style="filter: drop-shadow(0 3px 6px rgba(15,23,42,0.35));">
            <path d="M15 0C6.716 0 0 6.716 0 15C0 26.25 15 42 15 42C15 42 30 26.25 30 15C30 6.716 23.284 0 15 0Z" fill="var(--primary)" stroke="var(--primary-contrast)" stroke-width="2"/>
            <circle cx="15" cy="15" r="7" fill="var(--primary-contrast)"/>
          </svg>
        </div>
      `,
      iconSize: [30, 42],
      iconAnchor: [15, 42],
      popupAnchor: [0, -42],
    });

    markerRef.current = L.marker([latitude, longitude], { icon }).addTo(map);
    mapRef.current = map;

    return () => {
      markerRef.current = null;
      map.remove();
      mapRef.current = null;
    };
  }, [latitude, longitude]);

  useEffect(() => {
    const marker = markerRef.current;
    if (!marker) return;
    const labelDist =
      distanciaKm != null ? `<br/><small>A ${distanciaKm.toFixed(1)} km de você</small>` : '';
    marker.bindPopup(`<strong>${escapeHtml(nomeLoja)}</strong>${labelDist}`);
  }, [nomeLoja, distanciaKm]);

  return (
    <div style={{ position: 'relative', width: '100%', height: 170, borderRadius: 'var(--radius)', overflow: 'hidden', border: '1px solid var(--border)', marginBottom: 14 }}>
      <div
        ref={containerRef}
        aria-label={`Mapa interativo com a localização de ${nomeLoja}`}
        style={{ width: '100%', height: '100%' }}
      />
      {distanciaKm != null && (
        <span
          style={{
            position: 'absolute',
            bottom: 8,
            left: 8,
            zIndex: 500,
            background: 'var(--surface)',
            padding: '3px 10px',
            borderRadius: 'var(--radius-pill)',
            fontSize: '0.72rem',
            fontWeight: 700,
            color: 'var(--text)',
            boxShadow: 'var(--shadow-sm)',
            border: '1px solid var(--border)',
            pointerEvents: 'none',
          }}
        >
          A {distanciaKm.toFixed(1)} km de você
        </span>
      )}
    </div>
  );
}
