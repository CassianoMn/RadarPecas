import { describe, expect, it } from 'vitest';
import indexHtml from '../../index.html?raw';

const publicModulos = import.meta.glob<string>(
  ['../../public/favicon.png', '../../public/favicon.svg'],
  { query: '?url', import: 'default', eager: true },
);
const arquivosPublicos = Object.keys(publicModulos);

describe('favicon do RadarPeças', () => {
  it('index.html referencia o logo do RadarPeças (favicon.png) em vez do raio padrão', () => {
    expect(indexHtml).toContain('rel="icon" type="image/png"');
    expect(indexHtml).toContain('href="/favicon.png"');
    expect(indexHtml).not.toContain('href="/favicon.svg"');
  });

  it('public/favicon.png existe e o favicon.svg padrão não está mais no projeto', () => {
    expect(arquivosPublicos.some((caminho) => caminho.endsWith('favicon.png'))).toBe(true);
    expect(arquivosPublicos.some((caminho) => caminho.endsWith('favicon.svg'))).toBe(false);
  });
});
