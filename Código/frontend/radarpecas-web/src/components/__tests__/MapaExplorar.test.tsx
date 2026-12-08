import { fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import MapaExplorar from '../MapaExplorar';
import type { LocalizacaoSugestao } from '../../types';
import { api } from '../../lib/api';

vi.mock('leaflet', () => {
  const grupo = { clearLayers: vi.fn(), addLayer: vi.fn(), addTo: vi.fn() };
  grupo.addTo.mockReturnValue(grupo);
  const mapa = { setView: vi.fn(), on: vi.fn(), remove: vi.fn(), flyTo: vi.fn() };
  mapa.setView.mockReturnValue(mapa);
  const marcador = { addTo: vi.fn(), setLatLng: vi.fn(), setIcon: vi.fn(), remove: vi.fn(), on: vi.fn() };
  marcador.addTo.mockReturnValue(marcador);
  return {
    default: {
      map: vi.fn(() => mapa),
      tileLayer: vi.fn(() => ({ addTo: vi.fn() })),
      layerGroup: vi.fn(() => grupo),
      marker: vi.fn(() => marcador),
      divIcon: vi.fn(() => ({})),
    },
  };
});

vi.mock('../../lib/api', () => ({ api: vi.fn() }));

const apiMock = vi.mocked(api);

const sugestaoItabaiana: LocalizacaoSugestao = {
  displayName: 'Itabaiana, Sergipe, Brasil',
  titulo: 'Itabaiana',
  subtitulo: 'Sergipe, Brasil',
  cidade: 'Itabaiana',
  estado: 'Sergipe',
  latitude: -10.6856,
  longitude: -37.427,
  nomeFormatadoPadrao: 'Itabaiana, SE',
};

function renderMapa(onLocationChange = vi.fn()) {
  render(
    <MapaExplorar
      lojas={[]}
      selectedLojaId={null}
      onSelectLoja={vi.fn()}
      onLocationChange={onLocationChange}
      focusTarget={null}
    />,
  );
  return onLocationChange;
}

describe('MapaExplorar — busca de localização (cidade)', () => {
  beforeEach(() => {
    apiMock.mockReset();
    window.localStorage.clear();
    Object.defineProperty(window.navigator, 'geolocation', {
      configurable: true,
      value: undefined,
    });
  });

  it('exibe mensagem quando a cidade não tem resultados', async () => {
    apiMock.mockResolvedValue([]);
    renderMapa();

    fireEvent.change(screen.getByLabelText('Buscar localização'), {
      target: { value: 'Cidade Inexistente' },
    });

    expect(await screen.findByText(/Nenhum local encontrado para/)).toBeInTheDocument();
  });

  it('exibe erro e permite tentar novamente até obter sugestões', async () => {
    apiMock.mockRejectedValueOnce(new Error('HTTP 500')).mockResolvedValue([sugestaoItabaiana]);
    renderMapa();

    fireEvent.change(screen.getByLabelText('Buscar localização'), {
      target: { value: 'Itabaiana' },
    });

    expect(await screen.findByRole('alert')).toHaveTextContent(/Não foi possível buscar o local/);

    fireEvent.click(screen.getByRole('button', { name: 'Tentar novamente' }));

    expect(await screen.findByRole('option')).toHaveTextContent('Itabaiana');
    expect(apiMock).toHaveBeenCalledTimes(2);
  });

  it('selecionar uma sugestão recentraliza o mapa nas coordenadas dela', async () => {
    apiMock.mockResolvedValue([sugestaoItabaiana]);
    const onLocationChange = renderMapa();

    fireEvent.change(screen.getByLabelText('Buscar localização'), {
      target: { value: 'Itabaiana' },
    });

    fireEvent.click(await screen.findByRole('option'));

    expect(onLocationChange).toHaveBeenCalledWith(-10.6856, -37.427);
  });
});
