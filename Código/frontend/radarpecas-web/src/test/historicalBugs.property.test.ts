import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { renderHook, act } from '@testing-library/react';
import { forAll, forAllAsync } from './propCheck';
import {
  DEFAULT_HORARIOS_LOJA,
  escapeHtml,
  formatarVigenciaOferta,
  isOfertaExpirandoEmBreve,
  parseHorariosEditor,
  parseHorariosFuncionamento,
  parseIsoDateLocalEndOfDay,
} from '../lib/formatters';
import { limitesAnoMoto } from '../lib/modelosMoto';
import { validarUrlImagemInput, MAX_DATA_URL_LENGTH } from '../lib/imageUpload';
import {
  buildBuscaApiPath,
  parseDistancia,
  parseMarcas,
  parsePage,
  parsePreco,
} from '../lib/buscaWarmup';
import {
  coordsRoughlyEqual,
  getStoredUserCoords,
  isValidCoords,
  setStoredUserCoords,
} from '../lib/location';
import { api, setToken } from '../lib/api';
import { useVoiceSearch } from '../hooks/useVoiceSearch';

describe('Property-Based Tests — Regressões históricas (Web)', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
    delete (window as unknown as Record<string, unknown>).SpeechRecognition;
    delete (window as unknown as Record<string, unknown>).webkitSpeechRecognition;
  });

  it('parseHorariosFuncionamento e parseHorariosEditor nunca lançam exceção nem mutam DEFAULT_HORARIOS_LOJA', () => {
    const snapshotDefault = JSON.stringify(DEFAULT_HORARIOS_LOJA);

    forAll(
      'formatters.horarios (a791fe0 / 91a3f42)',
      (gen) => {
        const mode = gen.int(0, 4);
        if (mode === 0) return gen.text(60);
        if (mode === 1) return JSON.stringify(gen.text(40));
        if (mode === 2) {
          return JSON.stringify({
            seg_sab: `${gen.pick(['07:30', '08:00'])} às ${gen.pick(['17:00', '18:30'])}`,
            dom: gen.pick(['Fechado', '09:00 - 12:00']),
          });
        }
        if (mode === 3) {
          return JSON.stringify([
            { dia: 'Segunda', abre: '08:00', fecha: '18:00', fechado: gen.bool() },
            { dia: 'Domingo', fechado: true },
          ]);
        }
        return `Resumo: ${gen.text(30)}`;
      },
      (raw) => {
        const display = parseHorariosFuncionamento(raw);
        expect(Array.isArray(display)).toBe(true);
        for (const item of display) {
          expect(typeof item.label).toBe('string');
          expect(typeof item.valor).toBe('string');
          expect(item.valor).not.toMatch(/^resumo\s*:/i);
        }

        const editor = parseHorariosEditor(raw);
        expect(editor).toHaveLength(7);
        for (const dia of editor) {
          expect(typeof dia.dia).toBe('string');
          expect(typeof dia.abre).toBe('string');
          expect(typeof dia.fecha).toBe('string');
          expect(typeof dia.fechado).toBe('boolean');
        }
        expect(JSON.stringify(DEFAULT_HORARIOS_LOJA)).toBe(snapshotDefault);
      },
      {
        iterations: 200,
        edgeCases: ['', '   ', '{quebrado', '[1,2,', '"Resumo: Seg: 08:00 - 18:00"', '{"resumo":"Resumo: Aberto"}'],
      },
    );
  });

  it('escapeHtml neutraliza todos os metacaracteres HTML/XSS (issue #26)', () => {
    forAll(
      'formatters.escapeHtml (bb6c92d)',
      (gen) => gen.stringFrom('abc123<>&"\'`/script=onerror ', 0, 50),
      (raw) => {
        const safe = escapeHtml(raw);
        expect(safe).not.toContain('<');
        expect(safe).not.toContain('>');
        expect(safe).not.toContain('"');
        expect(safe).not.toContain("'");
      },
      { iterations: 200, edgeCases: ['<img src=x onerror="alert(1)">', "' OR '1'='1", 'A & B < C > D'] },
    );
  });

  it('vigencia de oferta preserva dia local sem deslocamento UTC e ordenação temporal (91a3f42 / 89a1801)', () => {
    forAll(
      'formatters.vigenciaOferta',
      (gen) => {
        const year = gen.int(2024, 2030);
        const month = gen.int(1, 12);
        const maxDay = new Date(year, month, 0).getDate();
        const day = gen.int(1, maxDay);
        const offsetHours = gen.int(-72, 120);
        return { year, month, day, offsetHours };
      },
      ({ year, month, day, offsetHours }) => {
        const iso = `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
        const end = parseIsoDateLocalEndOfDay(iso);
        expect(end).not.toBeNull();
        expect(end!.getFullYear()).toBe(year);
        expect(end!.getMonth()).toBe(month - 1);
        expect(end!.getDate()).toBe(day);

        const nowMs = end!.getTime() - offsetHours * 3600_000;
        const vig = formatarVigenciaOferta(iso, nowMs);
        const exp = isOfertaExpirandoEmBreve(iso, nowMs);

        if (offsetHours < 0) {
          expect(vig.expirada).toBe(true);
          expect(exp).toBe(false);
        } else if (offsetHours <= 48) {
          expect(vig.expirada).toBe(false);
          expect(exp).toBe(true);
        } else {
          expect(vig.expirada).toBe(false);
          expect(exp).toBe(false);
        }
      },
      { iterations: 200 },
    );
  });

  it('limitesAnoMoto sempre satisfaz 1950 <= minYear <= maxYear <= utcYear + 2 (3ccd35c)', () => {
    forAll(
      'modelosMoto.limitesAnoMoto',
      (gen) => ({
        anoInicio: gen.bool() ? gen.int(1800, 2150) : undefined,
        anoFim: gen.bool() ? gen.int(1800, 2150) : undefined,
        utcYear: gen.int(2020, 2035),
      }),
      ({ anoInicio, anoFim, utcYear }) => {
        const { minYear, maxYear } = limitesAnoMoto({ anoInicio, anoFim }, utcYear);
        expect(minYear).toBeGreaterThanOrEqual(1950);
        expect(maxYear).toBeLessThanOrEqual(utcYear + 2);
        expect(minYear).toBeLessThanOrEqual(maxYear);
      },
      {
        iterations: 250,
        edgeCases: [
          { anoInicio: NaN, anoFim: Infinity, utcYear: 2026 },
          { anoInicio: 2050, anoFim: 1940, utcYear: 2026 },
          { anoInicio: undefined, anoFim: 1900, utcYear: 2026 },
        ],
      },
    );
  });

  it('validarUrlImagemInput mantém paridade com o backend contra XSS, traversal e oversize (91a3f42 / #26)', () => {
    const blocked = [
      'javascript:alert(1)',
      'vbscript:x',
      'file:///etc/passwd',
      'blob:https://example.com/id',
      'data:image/svg+xml;base64,PHN2Zz48L3N2Zz4=',
      'data:image/png;base64,',
      'data:image/png;base64,abc',
      '/seed/.',
      '/seed/..',
      '/seed/../secret.png',
      '/seed/sub/a.webp',
      `data:image/png;base64,${'A'.repeat(MAX_DATA_URL_LENGTH + 4)}`,
    ];
    for (const bad of blocked) {
      expect(validarUrlImagemInput(bad)).not.toBeNull();
    }

    forAll(
      'imageUpload.validarUrlImagemInput',
      (gen) => {
        const kind = gen.int(0, 3);
        if (kind === 0) return `/seed/${gen.stringFrom('abcxyz0123_-', 1, 14)}.webp`;
        if (kind === 1) return `https://cdn.example.test/${gen.stringFrom('abc0123', 3, 10)}.png`;
        if (kind === 2) return `data:image/${gen.pick(['png', 'jpeg', 'jpg', 'webp'])};base64,iVBORw0K`;
        return '   ';
      },
      (valid) => {
        expect(validarUrlImagemInput(valid)).toBeNull();
      },
      { iterations: 150 },
    );
  });

  it('parsers de URL da busca nunca produzem NaN/Infinity/negativos (09532ef / afe0842)', () => {
    forAll(
      'buscaWarmup parsers + buildBuscaApiPath',
      (gen) => ({
        pageRaw: gen.pick([null, '', '0', '-3', 'NaN', 'Infinity', '2.9', String(gen.int(-10, 50))]),
        precoRaw: gen.pick([null, '', '0', '49', '1501', 'NaN', 'Infinity', String(gen.int(50, 1500))]),
        distRaw: gen.pick([null, '5km', '15km', '+15km', '999km', gen.text(6)]),
        marcasRaw: gen.pick([null, '', 'Honda, , Yamaha', gen.text(20)]),
      }),
      ({ pageRaw, precoRaw, distRaw, marcasRaw }) => {
        const page = parsePage(pageRaw);
        const preco = parsePreco(precoRaw);
        const dist = parseDistancia(distRaw);
        const marcas = parseMarcas(marcasRaw);

        expect(Number.isInteger(page) && page >= 1).toBe(true);
        expect(Number.isFinite(preco) && preco >= 50 && preco <= 1500).toBe(true);
        expect(['5km', '15km', '+15km']).toContain(dist);
        expect(marcas.every((m) => m.length > 0)).toBe(true);

        const url = buildBuscaApiPath({
          termo: '  pastilha ',
          categoria: '',
          apenasPromocoes: false,
          userCoords: null,
          distanciaPill: dist,
          selectedMarcas: marcas,
          precoMaximo: preco,
          ordenacao: 'recomendados',
          page,
          pageSize: 12,
        });
        expect(url.startsWith('/busca?')).toBe(true);
        expect(url).not.toContain('NaN');
        expect(url).not.toContain('Infinity');
      },
      { iterations: 200 },
    );
  });

  it('location rejeita (0,0)/NaN/fora-de-faixa e preserva simetria de coordsRoughlyEqual (89e0e56 / d846e6a)', () => {
    expect(isValidCoords(0, 0)).toBe(false);
    expect(isValidCoords(NaN, -37)).toBe(false);
    expect(isValidCoords(91, 0)).toBe(false);
    expect(isValidCoords(-10, -181)).toBe(false);

    forAll(
      'location.coords',
      (gen) => ({
        lat: gen.float(-89.9, 89.9),
        lng: gen.float(-179.9, 179.9),
        dLat: gen.float(-0.002, 0.002),
        dLng: gen.float(-0.002, 0.002),
      }),
      ({ lat, lng, dLat, dLng }) => {
        if (lat === 0 && lng === 0) return;
        const a = { lat, lng };
        const b = { lat: lat + dLat, lng: lng + dLng };
        expect(isValidCoords(a.lat, a.lng)).toBe(true);
        expect(coordsRoughlyEqual(a, a)).toBe(true);
        expect(coordsRoughlyEqual(a, b)).toBe(coordsRoughlyEqual(b, a));

        setStoredUserCoords(a);
        // Coordenada inválida não pode sobrescrever coordenada válida já salva
        setStoredUserCoords({ lat: 0, lng: 0 });
        const loaded = getStoredUserCoords();
        expect(loaded).not.toBeNull();
        expect(coordsRoughlyEqual(loaded, a)).toBe(true);
      },
      { iterations: 150 },
    );
  });

  it('api() autenticada sempre envia Bearer e cache: no-store (94f0f91 / 3f64102)', async () => {
    await forAllAsync(
      'api.authenticatedNoStore',
      (gen) => ({
        token: gen.stringFrom('abcdef0123456789._-', 12, 32),
        path: `/garagem/${gen.stringFrom('abcdef0123456789', 4, 12)}`,
      }),
      async ({ token, path }) => {
        setToken(token);
        const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(
          new Response(JSON.stringify({ success: true, data: [] }), {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );

        await api(path);

        expect(fetchMock).toHaveBeenCalledTimes(1);
        const [, init] = fetchMock.mock.calls[0];
        expect(init?.cache).toBe('no-store');
        const headers = new Headers(init?.headers);
        expect(headers.get('Authorization')).toBe(`Bearer ${token}`);
        fetchMock.mockRestore();
      },
      { iterations: 25 },
    );
    setToken(null);
  });

  it('useVoiceSearch emite no máximo 1 resultado por sessão e nunca emite após erro ou stop manual (b7f428b / #69)', () => {
    type VoiceEvent = 'interim' | 'final' | 'error' | 'manual_stop';

    forAll(
      'useVoiceSearch lifecycle state machine',
      (gen) => {
        const len = gen.int(1, 5);
        const seq: VoiceEvent[] = [];
        for (let i = 0; i < len; i += 1) {
          seq.push(gen.pick<VoiceEvent>(['interim', 'final', 'error', 'manual_stop']));
        }
        return seq;
      },
      (events) => {
        const instances: FakeRecognition[] = [];

        class FakeRecognition {
          lang = '';
          interimResults = false;
          maxAlternatives = 1;
          continuous = false;
          onstart?: () => void;
          onresult?: (e: unknown) => void;
          onerror?: (e: { error: string }) => void;
          onend?: () => void;
          start = () => {
            this.onstart?.();
          };
          stop = () => {
            this.onend?.();
          };
          abort = () => {
            this.onend?.();
          };
          constructor() {
            instances.push(this);
          }
        }

        (window as unknown as Record<string, unknown>).SpeechRecognition = FakeRecognition;
        const onResult = vi.fn();
        const { result, unmount } = renderHook(() => useVoiceSearch({ onResult }));

        act(() => {
          result.current.start();
        });

        const activeInstance = instances[instances.length - 1] ?? null;

        let abortedOrErrored = false;
        let ended = false;

        for (const ev of events) {
          if (ended || !activeInstance) break;
          if (ev === 'interim') {
            act(() => {
              activeInstance?.onresult?.({
                results: [{ isFinal: false, 0: { transcript: 'filtro oleo' } }],
              });
            });
          } else if (ev === 'final') {
            act(() => {
              activeInstance?.onresult?.({
                results: [{ isFinal: true, 0: { transcript: 'pastilha freio' } }],
              });
            });
          } else if (ev === 'error') {
            abortedOrErrored = true;
            act(() => {
              activeInstance?.onerror?.({ error: 'network' });
              activeInstance?.onend?.();
            });
            ended = true;
          } else if (ev === 'manual_stop') {
            abortedOrErrored = true;
            act(() => {
              result.current.stop();
            });
            ended = true;
          }
        }

        if (!ended && activeInstance) {
          act(() => {
            activeInstance?.onend?.();
          });
        }

        expect(result.current.isListening).toBe(false);
        expect(onResult.mock.calls.length).toBeLessThanOrEqual(1);
        if (abortedOrErrored && !events.slice(0, events.findIndex((e) => e === 'error' || e === 'manual_stop')).includes('final')) {
          expect(onResult).not.toHaveBeenCalled();
        }
        unmount();
      },
      {
        iterations: 50,
        edgeCases: [
          ['interim', 'manual_stop'],
          ['interim', 'error'],
          ['interim', 'final', 'final'],
          ['interim'],
        ],
      },
    );
  });
});
