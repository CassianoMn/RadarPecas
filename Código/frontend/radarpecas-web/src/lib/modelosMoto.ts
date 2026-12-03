import type { ModeloMoto } from '../types';

export function limitesAnoMoto(
  modelo?: Pick<ModeloMoto, 'anoInicio' | 'anoFim'>,
  currentUtcYear: number = new Date().getUTCFullYear(),
) {
  const anoMinimoGlobal = 1950;
  const anoMaximoGlobal = currentUtcYear + 2;

  const rawMax =
    modelo?.anoFim != null && Number.isFinite(modelo.anoFim)
      ? Math.min(anoMaximoGlobal, Math.max(anoMinimoGlobal, Math.trunc(modelo.anoFim) + 5))
      : anoMaximoGlobal;

  const rawMin =
    modelo?.anoInicio != null && Number.isFinite(modelo.anoInicio)
      ? Math.max(anoMinimoGlobal, Math.trunc(modelo.anoInicio) - 15)
      : anoMinimoGlobal;

  return { minYear: rawMin <= rawMax ? rawMin : anoMinimoGlobal, maxYear: rawMax };
}
