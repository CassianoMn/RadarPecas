export interface StoredUserCoords {
  lat: number;
  lng: number;
  nome?: string;
}

const LOCATION_STORAGE_KEY = 'radarpecas:user_coords';

export function isValidCoords(lat: unknown, lng: unknown): boolean {
  return (
    typeof lat === 'number' &&
    typeof lng === 'number' &&
    Number.isFinite(lat) &&
    Number.isFinite(lng) &&
    lat >= -90 &&
    lat <= 90 &&
    lng >= -180 &&
    lng <= 180 &&
    !(lat === 0 && lng === 0)
  );
}

export function coordsRoughlyEqual(
  a: { lat: number; lng: number } | null | undefined,
  b: { lat: number; lng: number } | null | undefined,
  epsilon = 0.0005,
): boolean {
  if (!a || !b) return false;
  return Math.abs(a.lat - b.lat) < epsilon && Math.abs(a.lng - b.lng) < epsilon;
}

export function getStoredUserCoords(): StoredUserCoords | null {
  try {
    const raw = localStorage.getItem(LOCATION_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<StoredUserCoords> | null;
    if (parsed && isValidCoords(parsed.lat, parsed.lng)) {
      return {
        lat: parsed.lat as number,
        lng: parsed.lng as number,
        nome: typeof parsed.nome === 'string' ? parsed.nome : undefined,
      };
    }
  } catch {
    // Falha silenciosa em caso de json corrompido ou storage bloqueado
  }
  return null;
}

export function setStoredUserCoords(coords: StoredUserCoords): void {
  if (!isValidCoords(coords.lat, coords.lng)) return;
  try {
    localStorage.setItem(LOCATION_STORAGE_KEY, JSON.stringify(coords));
  } catch {
    // Falha silenciosa em caso de restrições de localStorage
  }
}
