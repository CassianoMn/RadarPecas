import type { ModeloMoto } from '../types';

export function limitesAnoMoto(modelo?: Pick<ModeloMoto, 'anoInicio' | 'anoFim'>) {
  const anoMinimoGlobal = 1950;
  const anoMaximoGlobal = new Date().getUTCFullYear() + 2;
  const minYear =
    modelo?.anoInicio == null ? anoMinimoGlobal : Math.max(anoMinimoGlobal, modelo.anoInicio - 15);
  const maxYear =
    modelo?.anoFim == null ? anoMaximoGlobal : Math.min(anoMaximoGlobal, modelo.anoFim + 5);

  return { minYear: minYear <= maxYear ? minYear : anoMinimoGlobal, maxYear };
}
