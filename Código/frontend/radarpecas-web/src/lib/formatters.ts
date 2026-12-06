const DAY_LABELS: Record<string, string> = {
  seg_sex: 'Seg a Sex',
  'seg-sex': 'Seg a Sex',
  seg_a_sex: 'Seg a Sex',
  seg_sab: 'Seg a Sáb',
  'seg-sab': 'Seg a Sáb',
  seg_a_sab: 'Seg a Sáb',
  sab: 'Sáb',
  sabado: 'Sábado',
  sábado: 'Sábado',
  dom: 'Dom',
  domingo: 'Domingo',
  seg: 'Segunda',
  ter: 'Terça',
  qua: 'Quarta',
  qui: 'Quinta',
  sex: 'Sexta',
  feriados: 'Feriados',
};

const NON_DAY_KEYS = new Set(['resumo', 'descricao', 'texto', 'geral', 'horario', 'horarios']);

const BRL_FORMATTER = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
});

const INTERVALO_HORARIO_SPLIT = /\s*(?:-|–|\bàs\b|\bas\b)\s*/i;
const HORA_REGEX = /([01]\d|2[0-3]):[0-5]\d/;
const LABEL_VALOR_REGEX = /^([^:]*\p{L}[^:]*):\s*(.+)$/u;
const UNICODE_WORD_START = /(^|[\s_-])(\p{L})/gu;

export interface HorarioItem {
  label: string;
  valor: string;
}

function splitLinhasHorario(texto: string): HorarioItem[] {
  return texto
    .split(/[|\n]/)
    .map((p) => p.trim())
    .filter(Boolean)
    .map((p) => {
      const m = LABEL_VALOR_REGEX.exec(p);
      return m ? { label: m[1].trim(), valor: m[2].trim() } : { label: '', valor: p };
    });
}

function parseBoolFechado(val: unknown): boolean {
  if (typeof val === 'boolean') return val;
  if (typeof val === 'string') return val.trim().toLowerCase() === 'true';
  return false;
}

export function parseHorariosFuncionamento(horarios?: string | null): HorarioItem[] {
  if (!horarios || typeof horarios !== 'string' || !horarios.trim()) return [];

  let trimmed = horarios.trim();

  // Desembrulha string JSON serializada pelo backend (ex.: "\"Segunda a Sexta: 08:00 às 18:00\"")
  if (trimmed.startsWith('"')) {
    try {
      const unwrapped = JSON.parse(trimmed);
      if (typeof unwrapped === 'string') trimmed = unwrapped.trim();
    } catch {
      // segue como texto
    }
  }

  if (trimmed.startsWith('[')) {
    try {
      const parsedArray = JSON.parse(trimmed);
      if (Array.isArray(parsedArray)) {
        return parsedArray
          .filter((it): it is Record<string, unknown> => Boolean(it && typeof it === 'object'))
          .map((it) => {
            const dia = String(it.dia || it.label || it.day || '');
            const fechado = parseBoolFechado(it.fechado) || parseBoolFechado(it.closed);
            const valor = fechado
              ? 'Fechado'
              : it.abre && it.fecha
                ? `${it.abre} - ${it.fecha}`
                : String(it.valor || it.horario || 'Fechado');
            return { label: dia, valor };
          });
      }
    } catch {
      // fallback
    }
  }

  if (trimmed.startsWith('{')) {
    try {
      const parsed = JSON.parse(trimmed);
      if (typeof parsed === 'object' && parsed !== null && !Array.isArray(parsed)) {
        const result: HorarioItem[] = [];
        for (const [key, val] of Object.entries(parsed)) {
          if (val === undefined || val === null || String(val).trim() === '') continue;
          const normalizedKey = key.toLowerCase().trim();
          const cleanVal = String(val).trim().replace(/^resumo\s*:\s*/i, '');

          if (NON_DAY_KEYS.has(normalizedKey)) {
            if (cleanVal.includes('|') || cleanVal.includes('\n')) {
              result.push(...splitLinhasHorario(cleanVal));
            } else {
              result.push({ label: '', valor: cleanVal });
            }
          } else {
            const label =
              DAY_LABELS[normalizedKey] ||
              key
                .replace(/[_-]/g, ' ')
                .replace(UNICODE_WORD_START, (_, sep: string, ch: string) => `${sep}${ch.toUpperCase()}`);
            result.push({ label, valor: cleanVal });
          }
        }
        if (result.length > 0) return result;
      }
    } catch {
      // fallback
    }
  }

  const cleanedText = trimmed.replace(/^resumo\s*:\s*/i, '');
  if (cleanedText.includes('|') || cleanedText.includes('\n')) {
    return splitLinhasHorario(cleanedText);
  }
  return [{ label: '', valor: cleanedText }];
}

export function formatMoneyBR(valor: number): string {
  return BRL_FORMATTER.format(valor);
}

export function escapeHtml(str: string): string {
  return str
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function formatLocalDateIso(date: Date = new Date()): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export interface HorarioDia {
  dia: string;
  abre: string;
  fecha: string;
  fechado: boolean;
}

export const DEFAULT_HORARIOS_LOJA: HorarioDia[] = [
  { dia: 'Segunda', abre: '08:00', fecha: '18:00', fechado: false },
  { dia: 'Terça', abre: '08:00', fecha: '18:00', fechado: false },
  { dia: 'Quarta', abre: '08:00', fecha: '18:00', fechado: false },
  { dia: 'Quinta', abre: '08:00', fecha: '18:00', fechado: false },
  { dia: 'Sexta', abre: '08:00', fecha: '18:00', fechado: false },
  { dia: 'Sábado', abre: '08:00', fecha: '13:00', fechado: false },
  { dia: 'Domingo', abre: '00:00', fecha: '00:00', fechado: true },
];

function cloneDefaultHorarios(): HorarioDia[] {
  return DEFAULT_HORARIOS_LOJA.map((d) => ({ ...d }));
}

function extractIntervaloHorario(
  valor: unknown,
  fallbackAbre: string,
  fallbackFecha: string,
  defaultFechado = false,
): { abre: string; fecha: string; fechado: boolean } {
  if (!valor || typeof valor !== 'string') {
    return { abre: fallbackAbre, fecha: fallbackFecha, fechado: defaultFechado };
  }
  if (valor.toLowerCase().includes('fechado')) {
    return { abre: fallbackAbre, fecha: fallbackFecha, fechado: true };
  }
  const parts = valor.split(INTERVALO_HORARIO_SPLIT).map((p) => p.trim()).filter(Boolean);
  const horarios = parts.map((p) => HORA_REGEX.exec(p)?.[0]).filter((h): h is string => Boolean(h));
  if (horarios.length >= 2) {
    return { abre: horarios[0], fecha: horarios[1], fechado: false };
  }
  if (parts.length >= 2 && parts[0].length >= 4 && parts[1].length >= 4) {
    return { abre: parts[0].slice(0, 5), fecha: parts[1].slice(0, 5), fechado: false };
  }
  return { abre: fallbackAbre, fecha: fallbackFecha, fechado: defaultFechado };
}

export function parseHorariosEditor(raw?: string | null): HorarioDia[] {
  if (!raw) return cloneDefaultHorarios();
  try {
    const parsed = JSON.parse(raw);
    if (Array.isArray(parsed) && parsed.length > 0) {
      return DEFAULT_HORARIOS_LOJA.map((def) => {
        const found = parsed.find(
          (p: Record<string, unknown> | null) =>
            p &&
            typeof p === 'object' &&
            p.dia &&
            String(p.dia).toLowerCase().trim() === def.dia.toLowerCase().trim(),
        );
        if (found) {
          return {
            dia: def.dia,
            abre: typeof found.abre === 'string' && found.abre ? found.abre : def.abre,
            fecha: typeof found.fecha === 'string' && found.fecha ? found.fecha : def.fecha,
            fechado: parseBoolFechado(found.fechado),
          };
        }
        return { ...def };
      });
    }

    if (typeof parsed === 'object' && parsed !== null) {
      const obj = parsed as Record<string, unknown>;
      const segSab = obj.seg_sab ?? obj['seg-sab'] ?? obj.seg_a_sab;
      const segSexRaw = obj.seg_sex ?? obj['seg-sex'] ?? obj.seg_a_sex ?? segSab;
      const segSex = extractIntervaloHorario(segSexRaw, '08:00', '18:00');
      const sab = extractIntervaloHorario(obj.sab ?? obj.sabado ?? obj['sábado'] ?? segSab, '08:00', '13:00');
      const domVal = obj.dom ?? obj.domingo;
      const dom = extractIntervaloHorario(domVal, '00:00', '00:00', true);

      const diaSemana = (dia: string, chaves: string[]) => {
        const especifico = chaves.map((k) => obj[k]).find((v) => v != null);
        return especifico != null
          ? { dia, ...extractIntervaloHorario(especifico, segSex.abre, segSex.fecha) }
          : { dia, ...segSex };
      };

      return [
        diaSemana('Segunda', ['seg', 'segunda']),
        diaSemana('Terça', ['ter', 'terca', 'terça']),
        diaSemana('Quarta', ['qua', 'quarta']),
        diaSemana('Quinta', ['qui', 'quinta']),
        diaSemana('Sexta', ['sex', 'sexta']),
        { dia: 'Sábado', ...sab },
        { dia: 'Domingo', ...dom },
      ];
    }
  } catch {
    // fallback padrão
  }
  return cloneDefaultHorarios();
}

export function formatHorariosFuncionamento(horarios?: string | null): string {
  const items = parseHorariosFuncionamento(horarios);
  if (items.length === 0) return '';
  return items.map((item) => (item.label ? `${item.label}: ${item.valor}` : item.valor)).join(' • ');
}

export function parseIsoDateLocalEndOfDay(raw?: string | null): Date | null {
  const trimmed = raw?.trim();
  if (!trimmed) return null;

  const isoDateMatch = /^(\d{4})-(\d{2})-(\d{2})(?:T00:00:00(?:\.0+)?(?:Z|[+-]00:00)?)?$/.exec(trimmed);
  if (isoDateMatch) {
    const year = Number(isoDateMatch[1]);
    const month = Number(isoDateMatch[2]);
    const day = Number(isoDateMatch[3]);
    const date = new Date(year, month - 1, day, 23, 59, 59, 999);
    if (date.getFullYear() === year && date.getMonth() === month - 1 && date.getDate() === day) {
      return date;
    }
    return null;
  }

  const parsed = new Date(trimmed);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

export interface VigenciaOfertaFormatada {
  texto: string;
  expirando: boolean;
  expirada: boolean;
}

export function formatarVigenciaOferta(
  dataFimPromocao?: string | null,
  nowMs: number = Date.now(),
): VigenciaOfertaFormatada {
  const fimDia = parseIsoDateLocalEndOfDay(dataFimPromocao);
  if (!fimDia) {
    return { texto: 'Oferta ativa', expirando: false, expirada: false };
  }

  const diffMs = fimDia.getTime() - nowMs;
  if (diffMs < 0) {
    return { texto: 'Expirada', expirando: true, expirada: true };
  }

  const diffHoras = Math.ceil(diffMs / (1000 * 60 * 60));
  const nowDate = new Date(nowMs);
  const mesmoDiaLocal =
    fimDia.getFullYear() === nowDate.getFullYear() &&
    fimDia.getMonth() === nowDate.getMonth() &&
    fimDia.getDate() === nowDate.getDate();

  if (mesmoDiaLocal) {
    return { texto: 'Expira hoje', expirando: true, expirada: false };
  }
  if (diffHoras <= 48) {
    return {
      texto: `Expira em ${diffHoras} ${diffHoras === 1 ? 'hora' : 'horas'}`,
      expirando: true,
      expirada: false,
    };
  }

  const diffDias = Math.ceil(diffHoras / 24);
  return {
    texto: `Expira em ${diffDias} ${diffDias === 1 ? 'dia' : 'dias'}`,
    expirando: false,
    expirada: false,
  };
}

export function isOfertaExpirandoEmBreve(
  dataFimPromocao?: string | null,
  nowMs: number = Date.now(),
): boolean {
  const fimDia = parseIsoDateLocalEndOfDay(dataFimPromocao);
  if (!fimDia) return false;
  const diffMs = fimDia.getTime() - nowMs;
  if (diffMs < 0) return false;
  return diffMs / (1000 * 60 * 60) <= 48;
}
