import { isValidCoords } from './location';

export interface LatLng {
  lat: number;
  lng: number;
}

/**
 * Monta o link do WhatsApp (wa.me) com a mensagem pré-preenchida.
 * Aceita telefone brasileiro formatado ou só dígitos, com ou sem o
 * código do país 55. Retorna null quando não há número válido, para
 * que a UI possa desabilitar a ação em vez de apontar para um destino morto.
 */
export function buildWhatsAppLink(
  telefone: string | null | undefined,
  mensagem: string,
): string | null {
  if (!telefone) return null;
  const digits = telefone.replace(/\D/g, '');

  let phone: string;
  if (digits.startsWith('55') && (digits.length === 12 || digits.length === 13)) {
    phone = digits;
  } else if (digits.length === 10 || digits.length === 11) {
    phone = `55${digits}`;
  } else {
    return null;
  }

  return `https://wa.me/${phone}?text=${encodeURIComponent(mensagem)}`;
}

export interface GoogleMapsRouteParams {
  /** Origem do usuário; quando omitida, o Google Maps usa a localização atual do aparelho. */
  origem?: LatLng | null;
  /** Destino pelas coordenadas da loja (preferido). */
  destinoCoordenadas?: LatLng | null;
  /** Destino pelo endereço completo quando as coordenadas não estão disponíveis. */
  destinoEndereco?: string | null;
}

/** Monta a URL do Google Maps Directions (origem → destino, dirigindo). */
export function buildGoogleMapsRouteLink({
  origem,
  destinoCoordenadas,
  destinoEndereco,
}: GoogleMapsRouteParams): string {
  const params = new URLSearchParams({ api: '1', travelmode: 'driving' });

  if (origem && isValidCoords(origem.lat, origem.lng)) {
    params.set('origin', `${origem.lat},${origem.lng}`);
  }

  if (destinoCoordenadas && isValidCoords(destinoCoordenadas.lat, destinoCoordenadas.lng)) {
    params.set('destination', `${destinoCoordenadas.lat},${destinoCoordenadas.lng}`);
  } else if (destinoEndereco?.trim()) {
    params.set('destination', destinoEndereco.trim());
  }

  return `https://www.google.com/maps/dir/?${params.toString()}`;
}
