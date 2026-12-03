import { useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Save, X } from 'lucide-react';
import { api, ApiError } from '../lib/api';
import { processarImagemUpload, validarUrlImagemInput } from '../lib/imageUpload';
import { limitesAnoMoto } from '../lib/modelosMoto';
import { useActiveMoto } from '../context/useActiveMoto';
import type { GaragemItem, ModeloMoto } from '../types';
import { Button, CameraPlusIcon, ErrorState } from '../components/ui';
import { SmartImage } from '../components/SmartImage';

const OUTRA_MARCA = '__OUTRA__';
const OUTRO_MODELO = '__OUTRO__';
const MARCAS_FALLBACK = ['Honda', 'Yamaha', 'Suzuki', 'Kawasaki', 'Shineray', 'Haojue', 'Dafra', 'Royal Enfield', 'BMW', 'Triumph', 'Bajaj', 'Ducati'];

export function AdicionarMotoPage() {
  const navigate = useNavigate();
  const { setActiveMoto } = useActiveMoto();

  const [marcas, setMarcas] = useState<string[]>([]);
  const [selectedMarca, setSelectedMarca] = useState('');
  const [novaMarca, setNovaMarca] = useState('');
  const [modelos, setModelos] = useState<ModeloMoto[]>([]);
  const [selectedModeloId, setSelectedModeloId] = useState<number | typeof OUTRO_MODELO | ''>('');
  const [novoModelo, setNovoModelo] = useState('');
  const [anoFabricacao, setAnoFabricacao] = useState<number | ''>('');
  const [apelido, setApelido] = useState('');
  const [fotoUrl, setFotoUrl] = useState('');
  const [previewUrl, setPreviewUrl] = useState('');
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    api<string[]>('/modelos-moto/marcas', { signal: controller.signal })
      .then((res) => {
        if (controller.signal.aborted) return;
        if (res && res.length > 0) setMarcas(res);
        else setMarcas(MARCAS_FALLBACK);
      })
      .catch(() => {
        if (!controller.signal.aborted) setMarcas(MARCAS_FALLBACK);
      });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!selectedMarca || selectedMarca === OUTRA_MARCA) return;

    const controller = new AbortController();
    api<ModeloMoto[]>(`/modelos-moto?marca=${encodeURIComponent(selectedMarca)}`, {
      signal: controller.signal,
    })
      .then((res) => {
        if (!controller.signal.aborted) setModelos(res ?? []);
      })
      .catch(() => {
        if (!controller.signal.aborted) setModelos([]);
      });
    return () => controller.abort();
  }, [selectedMarca]);

  const selectedModeloObj = modelos.find((m) => m.id === selectedModeloId);
  const { minYear, maxYear } = limitesAnoMoto(selectedModeloObj);
  const anosDisponiveis = Array.from({ length: maxYear - minYear + 1 }, (_, i) => maxYear - i);

  function handleMarcaChange(marca: string) {
    setSelectedMarca(marca);
    setModelos([]);
    setSelectedModeloId(marca === OUTRA_MARCA ? OUTRO_MODELO : '');
    setNovaMarca('');
    setNovoModelo('');
    setAnoFabricacao('');
  }

  async function handleFileChange(e: ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setFormError('');
    try {
      const dataUrl = await processarImagemUpload(file);
      setPreviewUrl(dataUrl);
      setFotoUrl(dataUrl);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Não foi possível processar a imagem.');
    } finally {
      e.target.value = '';
    }
  }

  async function handleAddMoto(e: FormEvent) {
    e.preventDefault();
    setFormError('');

    const isCustomMarca = selectedMarca === OUTRA_MARCA;
    const isCustomModelo = isCustomMarca || selectedModeloId === OUTRO_MODELO;
    const marcaFinal = isCustomMarca ? novaMarca.trim() : selectedMarca.trim();
    const modeloFinal = novoModelo.trim();

    if (!marcaFinal) {
      setFormError('Informe a marca da motocicleta.');
      return;
    }

    if (isCustomModelo && !modeloFinal) {
      setFormError('Informe o nome do modelo da motocicleta.');
      return;
    }

    if (!isCustomModelo && !selectedModeloObj) {
      setFormError('Selecione o modelo da motocicleta.');
      return;
    }

    const ano = Number(anoFabricacao);
    if (!ano) {
      setFormError('Selecione o ano de fabricação.');
      return;
    }
    if (ano < minYear || ano > maxYear) {
      setFormError(`O ano de fabricação deve estar entre ${minYear} e ${maxYear}.`);
      return;
    }

    const erroFoto = fotoUrl.trim() ? validarUrlImagemInput(fotoUrl) : null;
    if (erroFoto) {
      setFormError(erroFoto);
      return;
    }

    setSaving(true);
    try {
      let modeloIdParaSalvar = typeof selectedModeloId === 'number' ? selectedModeloId : 0;

      if (isCustomModelo) {
        const modeloCriado = await api<ModeloMoto>('/modelos-moto', {
          method: 'POST',
          body: JSON.stringify({
            marca: marcaFinal,
            modelo: modeloFinal,
            anoInicio: null,
            anoFim: null,
          }),
        });
        modeloIdParaSalvar = modeloCriado.id;
      }

      const novaMoto = await api<GaragemItem>('/garagem', {
        method: 'POST',
        body: JSON.stringify({
          modeloMotoId: modeloIdParaSalvar,
          anoFabricacao: ano,
          apelido: apelido.trim() || null,
          fotoMotoUrl: fotoUrl.trim() || null,
        }),
      });

      setActiveMoto({
        id: novaMoto.id,
        modeloMotoId: novaMoto.modeloMotoId,
        marca: novaMoto.marca,
        modelo: novaMoto.modelo,
        anoFabricacao: novaMoto.anoFabricacao,
        apelido: novaMoto.apelido,
        fotoMotoUrl: novaMoto.fotoMotoUrl,
      });

      navigate('/garagem');
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Erro ao cadastrar moto na garagem.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <section>
      <div style={{ fontFamily: 'var(--mono)', fontSize: '0.8rem', color: 'var(--text-muted)', marginBottom: 12 }}>
        <Link to="/garagem" style={{ color: 'var(--text-muted)', textDecoration: 'none' }}>
          Minha Garagem Virtual
        </Link>{' '}
        / <span style={{ color: 'var(--text)', fontWeight: 700 }}>Adicionar Nova Moto</span>
      </div>

      <h1 style={{ fontSize: '1.9rem', marginBottom: 4 }}>Adicionar Nova Moto</h1>
      <p style={{ fontSize: '0.95rem', marginBottom: 24 }}>
        Preencha os dados para cadastrar seu veículo e encontrar peças compatíveis mais rápido.
      </p>

      <div className="card" style={{ padding: 28 }}>
        <form onSubmit={handleAddMoto}>
          <div className="add-moto-grid">
            <div>
              <label className="field-label-mono" style={{ display: 'block', marginBottom: 8 }}>
                Foto da Moto
              </label>

              {previewUrl ? (
                <div className="photo-preview-box">
                  <SmartImage src={previewUrl} alt="Preview da moto" width={300} height={200} priority />
                  <button
                    type="button"
                    onClick={() => {
                      setPreviewUrl('');
                      setFotoUrl('');
                    }}
                    style={{
                      position: 'absolute',
                      top: 8,
                      right: 8,
                      background: 'rgba(0,0,0,0.6)',
                      color: '#ffffff',
                      border: 'none',
                      borderRadius: '50%',
                      width: 28,
                      height: 28,
                      cursor: 'pointer',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                    title="Remover foto"
                    aria-label="Remover foto"
                  >
                    <X size={16} aria-hidden="true" />
                  </button>
                </div>
              ) : (
                <label className="photo-dropzone">
                  <input
                    type="file"
                    accept="image/*"
                    onChange={handleFileChange}
                    style={{ display: 'none' }}
                  />
                  <div className="photo-dropzone-icon">
                    <CameraPlusIcon size={44} />
                  </div>
                  <span style={{ fontSize: '0.88rem', color: 'var(--text-secondary)', fontWeight: 600 }}>
                    Clique para fazer upload
                  </span>
                  <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)', marginTop: 4 }}>
                    ou arraste a imagem
                  </span>
                </label>
              )}

              <div style={{ marginTop: 12 }}>
                <input
                  type="text"
                  className="input"
                  style={{ fontSize: '0.8rem', padding: '6px 10px' }}
                  placeholder="Ou cole o link de uma foto online..."
                  value={fotoUrl.startsWith('data:') ? '' : fotoUrl}
                  onChange={(e) => {
                    setFotoUrl(e.target.value);
                    setPreviewUrl(e.target.value);
                  }}
                />
              </div>
            </div>

            <div className="form">
              <div className="add-moto-row">
                <div>
                  <label htmlFor="moto-marca" className="field-label-mono" style={{ display: 'block', marginBottom: 6 }}>
                    Marca *
                  </label>
                  <select
                    className="input"
                    id="moto-marca"
                    value={selectedMarca}
                    onChange={(e) => handleMarcaChange(e.target.value)}
                    required
                  >
                    <option value="">Selecione a marca</option>
                    {marcas.map((m) => (
                      <option key={m} value={m}>
                        {m}
                      </option>
                    ))}
                    <option value={OUTRA_MARCA}>Outra marca...</option>
                  </select>
                </div>

                <div>
                  <label htmlFor="moto-modelo" className="field-label-mono" style={{ display: 'block', marginBottom: 6 }}>
                    Modelo *
                  </label>
                  <select
                    className="input"
                    id="moto-modelo"
                    value={selectedModeloId}
                    onChange={(e) => {
                      const val = e.target.value;
                      setAnoFabricacao('');
                      if (val === OUTRO_MODELO) {
                        setSelectedModeloId(OUTRO_MODELO);
                      } else {
                        setSelectedModeloId(val ? Number(val) : '');
                        setNovoModelo('');
                      }
                    }}
                    disabled={!selectedMarca || selectedMarca === OUTRA_MARCA}
                    required={selectedMarca !== OUTRA_MARCA}
                  >
                    <option value="">
                      {selectedMarca === OUTRA_MARCA ? 'Informe o novo modelo abaixo' : 'Selecione o modelo'}
                    </option>
                    {modelos.map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.nomeExibicao}
                      </option>
                    ))}
                    {selectedMarca && selectedMarca !== OUTRA_MARCA && (
                      <option value={OUTRO_MODELO}>Outro modelo...</option>
                    )}
                  </select>
                  {!selectedMarca && (
                    <small className="helper-text" style={{ display: 'block', marginTop: 4 }}>
                      Selecione uma marca primeiro.
                    </small>
                  )}
                </div>
              </div>

              {(selectedMarca === OUTRA_MARCA || selectedModeloId === OUTRO_MODELO) && (
                <div className="add-moto-row">
                  {selectedMarca === OUTRA_MARCA && (
                    <div>
                      <label htmlFor="moto-nova-marca" className="field-label-mono" style={{ display: 'block', marginBottom: 6 }}>
                        Nova Marca *
                      </label>
                      <input
                        type="text"
                        className="input"
                        placeholder="Ex: Kasinski, Traxx, Zontes..."
                        id="moto-nova-marca"
                        value={novaMarca}
                        onChange={(e) => setNovaMarca(e.target.value)}
                        maxLength={50}
                        required
                      />
                    </div>
                  )}

                  <div>
                    <label htmlFor="moto-novo-modelo" className="field-label-mono" style={{ display: 'block', marginBottom: 6 }}>
                      Novo Modelo *
                    </label>
                    <input
                      type="text"
                      className="input"
                      placeholder="Ex: Comet 250, CG 125 Today..."
                      id="moto-novo-modelo"
                      value={novoModelo}
                      onChange={(e) => setNovoModelo(e.target.value)}
                      maxLength={100}
                      required
                    />
                  </div>
                </div>
              )}

              <div>
                <label htmlFor="moto-ano" className="field-label-mono" style={{ display: 'block', marginBottom: 6 }}>
                  Ano *
                </label>
                <select
                  className="input"
                  id="moto-ano"
                  value={anoFabricacao}
                  onChange={(e) => setAnoFabricacao(e.target.value ? Number(e.target.value) : '')}
                  required
                >
                  <option value="">Selecione o ano</option>
                  {anosDisponiveis.map((y) => (
                    <option key={y} value={y}>
                      {y}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 6 }}>
                  <label className="field-label-mono">Apelido da Moto</label>
                  <span className="chip chip-muted" style={{ padding: '2px 6px', fontSize: '0.65rem' }}>
                    Opcional
                  </span>
                </div>
                <input
                  type="text"
                  className="input"
                  placeholder="Ex: Branquela, Foguete, XJ6 do Grau..."
                  value={apelido}
                  onChange={(e) => setApelido(e.target.value)}
                />
                <small className="helper-text" style={{ display: 'block', marginTop: 4 }}>
                  Um nome amigável para identificar facilmente na sua garagem.
                </small>
              </div>

              {formError ? <ErrorState text={formError} /> : null}
            </div>
          </div>

          <div
            style={{
              borderTop: '1px solid var(--border)',
              marginTop: 24,
              paddingTop: 18,
              display: 'flex',
              justifyContent: 'flex-end',
              gap: 12,
            }}
          >
            <Button
              type="button"
              variant="ghost"
              onClick={() => navigate('/garagem')}
              style={{ padding: '10px 24px' }}
            >
              Cancelar
            </Button>
            <Button type="submit" disabled={saving} style={{ padding: '10px 24px' }}>
              {saving ? (
                'Salvando...'
              ) : (
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                  <Save size={16} aria-hidden="true" />
                  Salvar Moto
                </span>
              )}
            </Button>
          </div>
        </form>
      </div>
    </section>
  );
}
