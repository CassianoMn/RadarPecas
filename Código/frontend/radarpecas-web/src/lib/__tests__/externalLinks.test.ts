import { describe, expect, it } from 'vitest';
import { buildGoogleMapsRouteLink, buildWhatsAppLink } from '../externalLinks';

describe('buildWhatsAppLink', () => {
  const mensagem = 'Olá! Gostaria de reservar o "Óleo Mobil 4T" (Cód: OLEO-1) que vi no RadarPeças.';

  it('monta wa.me com DDI 55 a partir de telefone formatado e codifica a mensagem', () => {
    const link = buildWhatsAppLink('(79) 99999-1234', mensagem);

    expect(link).not.toBeNull();
    const url = new URL(link as string);
    expect(url.origin + url.pathname).toBe('https://wa.me/5579999991234');
    expect(url.searchParams.get('text')).toBe(mensagem);
  });

  it('não duplica o 55 quando o número já inclui o código do país', () => {
    expect(buildWhatsAppLink('+55 79 99999-1234', mensagem)).toContain('wa.me/5579999991234');
    expect(buildWhatsAppLink('5579999991234', mensagem)).toContain('wa.me/5579999991234');
  });

  it('aceita telefone fixo de 10 dígitos (DDD + 8 dígitos)', () => {
    expect(buildWhatsAppLink('(79) 3211-2222', mensagem)).toContain('wa.me/557932112222');
  });

  it.each([null, undefined, '', '   ', '123', '99999-1234'])(
    'retorna null para telefone inválido: %s',
    (telefone) => {
      expect(buildWhatsAppLink(telefone, mensagem)).toBeNull();
    },
  );
});

describe('buildGoogleMapsRouteLink', () => {
  it('usa origem do usuário e destino pelas coordenadas da loja (rota dirigida)', () => {
    const link = buildGoogleMapsRouteLink({
      origem: { lat: -10.9167, lng: -37.05 },
      destinoCoordenadas: { lat: -10.6856, lng: -37.427 },
      destinoEndereco: 'Itabaiana - SE',
    });

    const url = new URL(link);
    expect(url.origin + url.pathname).toBe('https://www.google.com/maps/dir/');
    expect(url.searchParams.get('api')).toBe('1');
    expect(url.searchParams.get('travelmode')).toBe('driving');
    expect(url.searchParams.get('origin')).toBe('-10.9167,-37.05');
    expect(url.searchParams.get('destination')).toBe('-10.6856,-37.427');
  });

  it('omite a origem quando o usuário não tem localização salva (Google usa a atual)', () => {
    const link = buildGoogleMapsRouteLink({
      destinoCoordenadas: { lat: -10.6856, lng: -37.427 },
    });

    expect(new URL(link).searchParams.has('origin')).toBe(false);
  });

  it('usa o endereço completo como destino quando não há coordenadas válidas', () => {
    const link = buildGoogleMapsRouteLink({
      destinoCoordenadas: { lat: 0, lng: 0 },
      destinoEndereco: 'Av. Barão de Maruim, 500 - Aracaju/SE',
    });

    expect(new URL(link).searchParams.get('destination')).toBe('Av. Barão de Maruim, 500 - Aracaju/SE');
  });
});
