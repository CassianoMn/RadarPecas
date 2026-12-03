import { Suspense, lazy, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, CheckCircle2, Loader2, Power, Store } from 'lucide-react';
import '../styles/lojista.css';
import { useAuth } from '../auth/useAuth';
import { Button, ErrorState, Field, Loading, TextInput } from '../components/ui';
import { api, ApiError } from '../lib/api';
import {
  DEFAULT_HORARIOS_LOJA,
  formatLocalDateIso,
  type HorarioDia,
  isOfertaExpirandoEmBreve,
  parseHorariosEditor,
} from '../lib/formatters';
import { processarImagemUpload, validarUrlImagemInput } from '../lib/imageUpload';
import type { Loja, ModeloMoto, Peca } from '../types';
import { LojistaEditarFotoModal } from './lojista/LojistaEditarFotoModal';
import type { FiltroStatusEstoque } from './lojista/LojistaEstoqueTab';
import type { FiltroProcuradosTab, ProcuradoNormalizado } from './lojista/LojistaMaisProcuradosTab';
import type { FiltroOfertasTab } from './lojista/LojistaOfertasTab';
import { LojistaResumoTab } from './lojista/LojistaResumoTab';
import { LojistaSidebar } from './lojista/LojistaSidebar';
import {
  CATEGORIAS_PADRAO,
  type DashboardLojistaResponse,
  type EstoqueItemExtended,
  GALERIA_LOJA_MAX_FOTOS,
  type LojistaTab,
  getCategoriaEstoque,
} from './lojista/lojistaTypes';

const LojistaNovoProdutoTab = lazy(() =>
  import('./lojista/LojistaNovoProdutoTab').then((m) => ({ default: m.LojistaNovoProdutoTab })),
);
const LojistaEstoqueTab = lazy(() =>
  import('./lojista/LojistaEstoqueTab').then((m) => ({ default: m.LojistaEstoqueTab })),
);
const LojistaOfertasTab = lazy(() =>
  import('./lojista/LojistaOfertasTab').then((m) => ({ default: m.LojistaOfertasTab })),
);
const LojistaCriarOfertaTab = lazy(() =>
  import('./lojista/LojistaCriarOfertaTab').then((m) => ({ default: m.LojistaCriarOfertaTab })),
);
const LojistaMaisProcuradosTab = lazy(() =>
  import('./lojista/LojistaMaisProcuradosTab').then((m) => ({ default: m.LojistaMaisProcuradosTab })),
);
const LojistaPerfilTab = lazy(() =>
  import('./lojista/LojistaPerfilTab').then((m) => ({ default: m.LojistaPerfilTab })),
);

function escapeCsvCell(value: string | number | boolean | null | undefined): string {
  const raw = value == null ? '' : String(value);
  const safe = /^[=+\-@\t\r]/.test(raw) ? `'${raw}` : raw;
  return `"${safe.replace(/"/g, '""')}"`;
}

export type {
  DashboardLojistaResponse,
  EstoqueItemExtended,
  ItemMaisProcuradoRegiao,
} from './lojista/lojistaTypes';

export function LojistaPage() {
  const { user, refreshUser } = useAuth();
  const userEmailRef = useRef(user?.email);
  useEffect(() => {
    userEmailRef.current = user?.email;
  }, [user?.email]);
  const [activeTab, setActiveTab] = useState<LojistaTab>('resumo');

  const [loja, setLoja] = useState<Loja | null>(null);
  const [lojaNaoEncontrada, setLojaNaoEncontrada] = useState(false);
  const [lojaActionLoading, setLojaActionLoading] = useState(false);
  const [estoque, setEstoque] = useState<EstoqueItemExtended[]>([]);
  const [dashboard, setDashboard] = useState<DashboardLojistaResponse | null>(null);
  const [pecasCatalogo, setPecasCatalogo] = useState<Peca[]>([]);
  const [modelosMoto, setModelosMoto] = useState<ModeloMoto[]>([]);

  const [novaLojaNome, setNovaLojaNome] = useState('');
  const [novaLojaEndereco, setNovaLojaEndereco] = useState('');
  const [novaLojaCnpj, setNovaLojaCnpj] = useState('');
  const [novaLojaTelefone, setNovaLojaTelefone] = useState('');
  const [novaLojaEmail, setNovaLojaEmail] = useState('');
  const [novaLojaSaving, setNovaLojaSaving] = useState(false);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [buscaEstoque, setBuscaEstoque] = useState('');
  const [filtroCategoriaEstoque, setFiltroCategoriaEstoque] = useState('');
  const [filtroStatusEstoque, setFiltroStatusEstoque] = useState<FiltroStatusEstoque>('todos');
  const [paginaEstoque, setPaginaEstoque] = useState(1);

  const [filtroOfertasTab, setFiltroOfertasTab] = useState<FiltroOfertasTab>('todas');
  const [buscaOfertas, setBuscaOfertas] = useState('');

  const [filtroProcuradosTab, setFiltroProcuradosTab] = useState<FiltroProcuradosTab>('tudo');
  const [buscaProcurados, setBuscaProcurados] = useState('');
  const [raioProcurados, setRaioProcurados] = useState('15');
  const [periodoProcurados, setPeriodoProcurados] = useState('7');

  const [npNomePeca, setNpNomePeca] = useState('');
  const [npCategoria, setNpCategoria] = useState('Freios');
  const [npNovaCategoria, setNpNovaCategoria] = useState('');
  const [npMarca, setNpMarca] = useState('Cobreq');
  const [npCodigoSku, setNpCodigoSku] = useState('');
  const [npDescricao, setNpDescricao] = useState('');
  const [npFotoPecaUrl, setNpFotoPecaUrl] = useState('');
  const [npModelosSelecionados, setNpModelosSelecionados] = useState<string[]>([
    'Honda CB 500F (2014-2019)',
    'Honda CB 500X (2014-2019)',
  ]);
  const [npTagMotoInput, setNpTagMotoInput] = useState('');
  const [npQuantidade, setNpQuantidade] = useState('15');
  const [npAlertaMinimo, setNpAlertaMinimo] = useState('3');
  const [npPreco, setNpPreco] = useState('150.00');
  const [npEmPromocao, setNpEmPromocao] = useState(false);
  const [npPrecoPromo, setNpPrecoPromo] = useState('');
  const [npSaving, setNpSaving] = useState(false);

  const [editandoFotoItem, setEditandoFotoItem] = useState<EstoqueItemExtended | null>(null);
  const [salvandoFoto, setSalvandoFoto] = useState(false);

  const [ofertaEstoqueId, setOfertaEstoqueId] = useState<string>('');
  const [ofertaBuscaProduto, setOfertaBuscaProduto] = useState('');
  const [ofertaDescontoPct, setOfertaDescontoPct] = useState('20');
  const [ofertaPrecoPromo, setOfertaPrecoPromo] = useState('');
  const [ofertaDataInicio, setOfertaDataInicio] = useState(() => formatLocalDateIso(new Date()));
  const [ofertaDataFim, setOfertaDataFim] = useState(() => {
    const d = new Date();
    d.setDate(d.getDate() + 7);
    return formatLocalDateIso(d);
  });
  const [ofertaDestaqueMapa, setOfertaDestaqueMapa] = useState(true);
  const [ofertaSaving, setOfertaSaving] = useState(false);

  const [editandoPerfil, setEditandoPerfil] = useState(false);
  const [pfNomeFantasia, setPfNomeFantasia] = useState('');
  const [pfFotoPerfilUrl, setPfFotoPerfilUrl] = useState('');
  const [pfTelefone, setPfTelefone] = useState('');
  const [pfEmailContato, setPfEmailContato] = useState('');
  const [pfEndereco, setPfEndereco] = useState('');
  const [pfHorarios, setPfHorarios] = useState<HorarioDia[]>(DEFAULT_HORARIOS_LOJA);
  const [pfFotos, setPfFotos] = useState<string[]>([]);
  const [pfSaving, setPfSaving] = useState(false);
  const [galeriaSaving, setGaleriaSaving] = useState(false);

  async function handleFotoPerfilFileChange(e: ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setError('');
    try {
      const dataUrl = await processarImagemUpload(file);
      setPfFotoPerfilUrl(dataUrl);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível processar a imagem.');
    } finally {
      e.target.value = '';
    }
  }

  const successTimerRef = useRef<number | null>(null);
  useEffect(() => {
    return () => {
      if (successTimerRef.current != null) window.clearTimeout(successTimerRef.current);
    };
  }, []);

  const notifySuccess = (msg: string) => {
    if (successTimerRef.current != null) window.clearTimeout(successTimerRef.current);
    setSuccessMsg(msg);
    successTimerRef.current = window.setTimeout(() => {
      setSuccessMsg('');
      successTimerRef.current = null;
    }, 4000);
  };

  const carregarTudo = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true);
      setError('');
      setLojaNaoEncontrada(false);
      try {
        const falhas: string[] = [];
        let lojaAusente = false;
        const [minhaLojaRes, pecasPaged, modelosData] = await Promise.all([
          api<Loja>('/lojas/minha-loja').catch((err) => {
            if (err instanceof ApiError && err.status === 404) {
              lojaAusente = true;
            } else {
              falhas.push(err instanceof ApiError ? err.message : 'loja');
            }
            return null;
          }),
          api<{ items?: Peca[] } | Peca[]>('/pecas?page=1&pageSize=100').catch(() => {
            falhas.push('catálogo de peças');
            return [] as Peca[];
          }),
          api<{ items?: ModeloMoto[] } | ModeloMoto[]>('/modelos-moto').catch(() => {
            falhas.push('modelos de moto');
            return [] as ModeloMoto[];
          }),
        ]);

        const listaPecas = Array.isArray(pecasPaged) ? pecasPaged : pecasPaged?.items || [];
        const listaModelos = Array.isArray(modelosData) ? modelosData : modelosData?.items || [];

        setPecasCatalogo(listaPecas);
        setModelosMoto(listaModelos);

        if (!minhaLojaRes) {
          setLoja(null);
          setEstoque([]);
          setDashboard(null);
          if (lojaAusente) {
            setLojaNaoEncontrada(true);
          } else {
            setError(
              'Não foi possível localizar o cadastro da sua loja. Verifique sua conta de lojista ou tente recarregar.',
            );
          }
          return;
        }

        setLojaNaoEncontrada(false);
        setLoja(minhaLojaRes);
        setPfNomeFantasia(minhaLojaRes.nomeFantasia || '');
        setPfFotoPerfilUrl(minhaLojaRes.fotoPerfilUrl || '');
        setPfTelefone(minhaLojaRes.telefoneContato || '');
        setPfEmailContato(minhaLojaRes.emailContato || userEmailRef.current || '');
        setPfEndereco(minhaLojaRes.enderecoCompleto || '');
        setPfHorarios(parseHorariosEditor(minhaLojaRes.horariosFuncionamento));
        setPfFotos(
          Array.isArray(minhaLojaRes.galeriaFotosUrls)
            ? minhaLojaRes.galeriaFotosUrls.filter((u) => Boolean(u && u.trim()))
            : [],
        );

        const [estPaged, dashRes] = await Promise.all([
          api<{ items: EstoqueItemExtended[] }>(
            `/lojas/${minhaLojaRes.id}/estoque?page=1&pageSize=100`,
          ).catch((err) => {
            falhas.push(err instanceof ApiError ? err.message : 'estoque');
            return { items: [] as EstoqueItemExtended[] };
          }),
          api<DashboardLojistaResponse>(`/lojas/${minhaLojaRes.id}/dashboard`).catch((err) => {
            falhas.push(err instanceof ApiError ? err.message : 'métricas do painel');
            return null;
          }),
        ]);

        const items = estPaged?.items || [];
        setEstoque(items);
        setDashboard(dashRes);

        if (items.length > 0) {
          setOfertaEstoqueId((prev) => prev || items[0].id);
          setOfertaPrecoPromo((prev) => prev || String(Number((items[0].precoVenda * 0.8).toFixed(2))));
        }

        if (falhas.length > 0) {
          setError(`Alguns dados não puderam ser carregados (${falhas.join(', ')}).`);
        }
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Erro ao carregar dados do painel do lojista.');
      } finally {
        if (!silent) setLoading(false);
      }
    },
    [],
  );

  useEffect(() => {
    void carregarTudo();
  }, [carregarTudo]);

  async function handleQuickUpdateItem(
    item: EstoqueItemExtended,
    novaQuantidade: number,
    novoPreco: number,
    emPromocao: boolean,
    precoPromocional: number | null,
  ) {
    if (!loja) return;
    try {
      const promoFinal = emPromocao
        ? precoPromocional && precoPromocional < novoPreco
          ? precoPromocional
          : Number((novoPreco * 0.85).toFixed(2))
        : null;

      const hoje = new Date();
      const todayStr = formatLocalDateIso(hoje);
      hoje.setDate(hoje.getDate() + 7);
      const nextWeekStr = formatLocalDateIso(hoje);

      await api(`/estoque/${item.id}`, {
        method: 'PUT',
        body: JSON.stringify({
          quantidadeEstoque: Math.max(0, novaQuantidade),
          alertaEstoqueMinimo: item.alertaEstoqueMinimo ?? 3,
          precoVenda: Math.max(0.01, novoPreco),
        }),
      });

      await api(`/estoque/${item.id}/promocao`, {
        method: 'PUT',
        body: JSON.stringify({
          emPromocao,
          precoPromocional: promoFinal,
          dataInicioPromocao: emPromocao ? todayStr : null,
          dataFimPromocao: emPromocao ? nextWeekStr : null,
        }),
      });

      const [estPaged, dashRes] = await Promise.all([
        api<{ items: EstoqueItemExtended[] }>(`/lojas/${loja.id}/estoque?page=1&pageSize=100`),
        api<DashboardLojistaResponse>(`/lojas/${loja.id}/dashboard`),
      ]);
      setEstoque(estPaged?.items || []);
      setDashboard(dashRes);
      notifySuccess(`Item "${item.nomePeca}" atualizado com sucesso.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível atualizar o item.');
    }
  }

  async function handleSalvarNovoProduto(e: FormEvent) {
    e.preventDefault();
    if (!loja) return;
    setError('');

    const erroFoto = npFotoPecaUrl.trim() ? validarUrlImagemInput(npFotoPecaUrl) : null;
    if (erroFoto) {
      setError(erroFoto);
      return;
    }

    setNpSaving(true);

    try {
      const categoriaFinal = npNovaCategoria.trim() || npCategoria || 'Freios';
      const skuFinal = npCodigoSku.trim() || `BRK-${Date.now().toString().slice(-4)}`;
      const fotoPecaFinal = npFotoPecaUrl.trim() || null;
      const compatText =
        npModelosSelecionados.length > 0 ? npModelosSelecionados.join(', ') : 'Universal';

      const idsModelosCompativeis = modelosMoto
        .filter((m) =>
          npModelosSelecionados.some(
            (tag) =>
              tag.toLowerCase().includes(m.modelo.toLowerCase()) ||
              m.nomeExibicao.toLowerCase().includes(tag.toLowerCase()),
          ),
        )
        .map((m) => m.id);

      let pecaExistente = pecasCatalogo.find(
        (p) =>
          p.nome.toLowerCase() === npNomePeca.trim().toLowerCase() ||
          (p.sku && p.sku.toLowerCase() === skuFinal.toLowerCase()),
      );

      if (!pecaExistente) {
        const specsJson = JSON.stringify({ compativel: compatText, marca: npMarca });
        const descricao = [npDescricao.trim(), `Marca: ${npMarca}`, `Compatível: ${compatText}`]
          .filter(Boolean)
          .join(' • ');
        try {
          pecaExistente = await api<Peca>('/pecas', {
            method: 'POST',
            body: JSON.stringify({
              sku: skuFinal,
              nome: npNomePeca.trim(),
              descricao,
              categoria: categoriaFinal,
              fotoPecaUrl: fotoPecaFinal,
              especificacoes: specsJson,
              modelosMotoIds:
                idsModelosCompativeis.length > 0
                  ? idsModelosCompativeis
                  : modelosMoto.slice(0, 2).map((m) => m.id),
            }),
          });
        } catch {
          pecaExistente = await api<Peca>('/pecas', {
            method: 'POST',
            body: JSON.stringify({
              sku: `${skuFinal}-${Date.now().toString().slice(-4)}`,
              nome: npNomePeca.trim(),
              descricao,
              categoria: categoriaFinal,
              fotoPecaUrl: fotoPecaFinal,
              especificacoes: specsJson,
              modelosMotoIds: modelosMoto.slice(0, 2).map((m) => m.id),
            }),
          });
        }
      } else if (fotoPecaFinal) {
        await api<Peca>(`/pecas/${pecaExistente.id}/foto`, {
          method: 'PATCH',
          body: JSON.stringify({ fotoPecaUrl: fotoPecaFinal }),
        });
      }

      const precoNum = Number(npPreco) || 150;
      const promoNum = npEmPromocao
        ? Number(npPrecoPromo) || Number((precoNum * 0.85).toFixed(2))
        : null;
      const hoje = new Date();
      const todayStr = formatLocalDateIso(hoje);
      hoje.setDate(hoje.getDate() + 7);
      const nextWeekStr = formatLocalDateIso(hoje);

      await api('/estoque', {
        method: 'POST',
        body: JSON.stringify({
          lojaId: loja.id,
          pecaId: pecaExistente.id,
          quantidadeEstoque: Math.max(0, Number(npQuantidade) || 0),
          alertaEstoqueMinimo: Math.max(1, Number(npAlertaMinimo) || 3),
          precoVenda: precoNum,
          emPromocao: npEmPromocao,
          precoPromocional: promoNum,
          dataInicioPromocao: npEmPromocao ? todayStr : null,
          dataFimPromocao: npEmPromocao ? nextWeekStr : null,
        }),
      });

      setNpNomePeca('');
      setNpCodigoSku('');
      setNpDescricao('');
      setNpFotoPecaUrl('');
      setNpQuantidade('15');
      setNpPreco('150.00');
      setNpEmPromocao(false);
      setNpPrecoPromo('');

      await carregarTudo(true);
      notifySuccess('Produto cadastrado e publicado no Radar com sucesso.');
      setActiveTab('estoque');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Erro ao cadastrar novo produto.');
    } finally {
      setNpSaving(false);
    }
  }

  async function handleSalvarFotoPeca(pecaId: number, fotoPecaUrl: string | null): Promise<string | null> {
    setSalvandoFoto(true);
    setError('');
    try {
      await api<Peca>(`/pecas/${pecaId}/foto`, {
        method: 'PATCH',
        body: JSON.stringify({ fotoPecaUrl }),
      });
      await carregarTudo(true);
      setEditandoFotoItem(null);
      notifySuccess('Foto da peça atualizada com sucesso.');
      return null;
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Erro ao atualizar foto da peça.';
      setError(msg);
      return msg;
    } finally {
      setSalvandoFoto(false);
    }
  }

  function handleCriarOfertaFromProcurado(item: ProcuradoNormalizado) {
    const matched =
      (item.estoqueIdLoja ? estoque.find((e) => e.id === item.estoqueIdLoja) : undefined) ||
      estoque.find((e) => e.pecaId === item.pecaId);
    if (matched) {
      setOfertaEstoqueId(matched.id);
      setOfertaPrecoPromo(
        String(matched.precoPromocional ?? Number((matched.precoVenda * 0.8).toFixed(2))),
      );
    }
    setActiveTab('criar-oferta');
  }

  const itemSelecionadoOferta = useMemo(
    () => estoque.find((i) => i.id === ofertaEstoqueId) || estoque[0] || null,
    [estoque, ofertaEstoqueId],
  );

  function handleOfertaDescontoChange(pctStr: string) {
    setOfertaDescontoPct(pctStr);
    const pct = Number(pctStr);
    if (itemSelecionadoOferta && !Number.isNaN(pct) && pct > 0 && pct < 95) {
      const novoPreco = Number((itemSelecionadoOferta.precoVenda * (1 - pct / 100)).toFixed(2));
      setOfertaPrecoPromo(String(novoPreco));
    }
  }

  function handleOfertaPrecoChange(precoStr: string) {
    setOfertaPrecoPromo(precoStr);
    const novoPreco = Number(precoStr);
    if (
      itemSelecionadoOferta &&
      !Number.isNaN(novoPreco) &&
      novoPreco > 0 &&
      novoPreco < itemSelecionadoOferta.precoVenda
    ) {
      const pct = Math.round((1 - novoPreco / itemSelecionadoOferta.precoVenda) * 100);
      setOfertaDescontoPct(String(pct));
    }
  }

  async function handlePublicarOferta(e: FormEvent) {
    e.preventDefault();
    if (!itemSelecionadoOferta || !loja) return;
    setOfertaSaving(true);
    setError('');

    try {
      const precoPromoFinal = Number(ofertaPrecoPromo);
      if (!precoPromoFinal || precoPromoFinal >= itemSelecionadoOferta.precoVenda) {
        setError('O preço promocional deve ser menor que o preço original.');
        setOfertaSaving(false);
        return;
      }

      await api(`/estoque/${itemSelecionadoOferta.id}/promocao`, {
        method: 'PUT',
        body: JSON.stringify({
          emPromocao: true,
          precoPromocional: precoPromoFinal,
          dataInicioPromocao: ofertaDataInicio,
          dataFimPromocao: ofertaDataFim,
        }),
      });

      await carregarTudo(true);
      notifySuccess(`Oferta publicada para "${itemSelecionadoOferta.nomePeca}".`);
      setActiveTab('ofertas');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Erro ao publicar oferta.');
    } finally {
      setOfertaSaving(false);
    }
  }

  async function handleSalvarGaleria(novasFotos: string[], mensagemSucesso: string): Promise<string | null> {
    if (!loja) return 'Loja não carregada.';
    if (pfSaving || galeriaSaving) return 'Aguarde o salvamento em andamento.';

    if (novasFotos.length > GALERIA_LOJA_MAX_FOTOS) {
      const msg = `A galeria da loja suporta no máximo ${GALERIA_LOJA_MAX_FOTOS} fotos.`;
      setError(msg);
      return msg;
    }

    for (const url of novasFotos) {
      const erroFoto = validarUrlImagemInput(url);
      if (erroFoto) {
        setError(erroFoto);
        return erroFoto;
      }
    }

    setGaleriaSaving(true);
    setError('');
    try {
      const updated = await api<Loja>(`/lojas/${loja.id}`, {
        method: 'PUT',
        body: JSON.stringify({
          nomeFantasia: loja.nomeFantasia,
          cnpj: loja.cnpj?.trim() || null,
          telefoneContato: loja.telefoneContato?.trim() || null,
          emailContato: loja.emailContato?.trim() || user?.email || null,
          enderecoCompleto: loja.enderecoCompleto,
          latitude: loja.latitude,
          longitude: loja.longitude,
          fotoPerfilUrl: loja.fotoPerfilUrl || null,
          horariosFuncionamento: loja.horariosFuncionamento || JSON.stringify(pfHorarios),
          galeriaFotosUrls: novasFotos,
        }),
      });
      setLoja(updated);
      setPfFotos(
        Array.isArray(updated.galeriaFotosUrls)
          ? updated.galeriaFotosUrls.filter((u) => Boolean(u && u.trim()))
          : [],
      );
      notifySuccess(mensagemSucesso);
      return null;
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Erro ao atualizar a galeria da loja.';
      setError(msg);
      return msg;
    } finally {
      setGaleriaSaving(false);
    }
  }

  async function handleAdicionarFotoGaleria(fotoUrl: string): Promise<string | null> {
    if (pfFotos.length >= GALERIA_LOJA_MAX_FOTOS) {
      const msg = `A galeria da loja suporta no máximo ${GALERIA_LOJA_MAX_FOTOS} fotos.`;
      setError(msg);
      return msg;
    }
    return handleSalvarGaleria([...pfFotos, fotoUrl.trim()], 'Foto adicionada à galeria da loja.');
  }

  async function handleRemoverFotoGaleria(index: number): Promise<void> {
    const proximas = pfFotos.filter((_, idx) => idx !== index);
    await handleSalvarGaleria(proximas, 'Foto removida da galeria da loja.');
  }

  async function handleSalvarPerfil(e: FormEvent) {
    e.preventDefault();
    if (!loja || pfSaving || galeriaSaving) return;

    const erroFotoPerfil = pfFotoPerfilUrl.trim() ? validarUrlImagemInput(pfFotoPerfilUrl) : null;
    if (erroFotoPerfil) {
      setError(erroFotoPerfil);
      return;
    }

    setPfSaving(true);
    setError('');
    try {
      const updated = await api<Loja>(`/lojas/${loja.id}`, {
        method: 'PUT',
        body: JSON.stringify({
          nomeFantasia: pfNomeFantasia.trim() || loja.nomeFantasia,
          cnpj: loja.cnpj?.trim() || null,
          telefoneContato: pfTelefone.trim() || null,
          emailContato: pfEmailContato.trim() || user?.email || null,
          enderecoCompleto: pfEndereco.trim(),
          latitude: loja.latitude,
          longitude: loja.longitude,
          fotoPerfilUrl: pfFotoPerfilUrl.trim() || null,
          horariosFuncionamento: JSON.stringify(pfHorarios),
          galeriaFotosUrls: pfFotos,
        }),
      });
      setLoja(updated);
      setPfFotoPerfilUrl(updated.fotoPerfilUrl || '');
      setPfFotos(
        Array.isArray(updated.galeriaFotosUrls)
          ? updated.galeriaFotosUrls.filter((u) => Boolean(u && u.trim()))
          : [],
      );
      setEditandoPerfil(false);
      notifySuccess('Perfil da loja atualizado com sucesso.');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Erro ao atualizar perfil da loja.');
    } finally {
      setPfSaving(false);
    }
  }

  async function handleAlterarStatusLoja(ativar: boolean): Promise<string | null> {
    if (!loja || lojaActionLoading) return null;
    setLojaActionLoading(true);
    setError('');
    try {
      const acao = ativar ? 'reativar' : 'desativar';
      const updated = await api<Loja>(`/lojas/${loja.id}/${acao}`, { method: 'PATCH' });
      setLoja(updated);
      void refreshUser();
      notifySuccess(
        ativar
          ? 'Loja reativada com sucesso e visível novamente no Radar.'
          : 'Loja desativada com sucesso. Ela está oculta das buscas públicas.',
      );
      return null;
    } catch (err) {
      const msg =
        err instanceof ApiError
          ? err.message
          : ativar
            ? 'Não foi possível reativar a loja.'
            : 'Não foi possível desativar a loja.';
      setError(msg);
      return msg;
    } finally {
      setLojaActionLoading(false);
    }
  }

  const handleDesativarLoja = () => handleAlterarStatusLoja(false);
  const handleReativarLoja = () => handleAlterarStatusLoja(true);

  async function handleExcluirLoja(): Promise<string | null> {
    if (!loja || lojaActionLoading) return null;
    setLojaActionLoading(true);
    setError('');
    try {
      await api<boolean>(`/lojas/${loja.id}`, { method: 'DELETE' });
      setLoja(null);
      setEstoque([]);
      setDashboard(null);
      setLojaNaoEncontrada(true);
      void refreshUser();
      notifySuccess('Loja excluída permanentemente com sucesso.');
      return null;
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Não foi possível excluir a loja.';
      setError(msg);
      return msg;
    } finally {
      setLojaActionLoading(false);
    }
  }

  async function handleCriarNovaLoja(e: FormEvent) {
    e.preventDefault();
    if (novaLojaSaving) return;
    setError('');

    if (!novaLojaNome.trim() || !novaLojaEndereco.trim()) {
      setError('Informe o nome fantasia e o endereço completo da loja.');
      return;
    }

    setNovaLojaSaving(true);
    try {
      await api<Loja>('/lojas', {
        method: 'POST',
        body: JSON.stringify({
          nomeFantasia: novaLojaNome.trim(),
          enderecoCompleto: novaLojaEndereco.trim(),
          cnpj: novaLojaCnpj.trim() || null,
          telefoneContato: novaLojaTelefone.trim() || null,
          emailContato: novaLojaEmail.trim() || userEmailRef.current || null,
        }),
      });
      setNovaLojaNome('');
      setNovaLojaEndereco('');
      setNovaLojaCnpj('');
      setNovaLojaTelefone('');
      setNovaLojaEmail('');
      setLojaNaoEncontrada(false);
      await carregarTudo();
      void refreshUser();
      notifySuccess('Nova loja cadastrada com sucesso!');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível cadastrar a loja.');
    } finally {
      setNovaLojaSaving(false);
    }
  }

  function exportarInventarioCsv() {
    const headers = ['ID,Produto,Categoria,SKU,Estoque,Preco,EmPromocao,PrecoPromocional'];
    const rows = estoque.map((i) =>
      [
        escapeCsvCell(i.id),
        escapeCsvCell(i.nomePeca),
        escapeCsvCell(getCategoriaEstoque(i)),
        escapeCsvCell(i.sku || ''),
        i.quantidadeEstoque,
        i.precoVenda,
        i.emPromocao,
        i.precoPromocional ?? '',
      ].join(','),
    );
    const blob = new Blob([headers.concat(rows).join('\n')], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `inventario-${(loja?.nomeFantasia || 'loja').replace(/[^a-zA-Z0-9_-]+/g, '-')}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  }

  const categoriasDisponiveis = useMemo(() => {
    const fromItems = estoque.map((i) => getCategoriaEstoque(i)).filter(Boolean);
    return Array.from(new Set([...CATEGORIAS_PADRAO, ...fromItems]));
  }, [estoque]);

  const estoqueFiltrado = useMemo(() => {
    return estoque.filter((item) => {
      const matchTermo =
        !buscaEstoque.trim() ||
        item.nomePeca.toLowerCase().includes(buscaEstoque.toLowerCase()) ||
        (item.sku || '').toLowerCase().includes(buscaEstoque.toLowerCase()) ||
        (item.descricaoCompatibilidade || '').toLowerCase().includes(buscaEstoque.toLowerCase());

      const matchCat =
        !filtroCategoriaEstoque ||
        getCategoriaEstoque(item).toLowerCase() === filtroCategoriaEstoque.toLowerCase();

      let matchStatus = true;
      if (filtroStatusEstoque === 'alto') matchStatus = item.quantidadeEstoque > 10;
      if (filtroStatusEstoque === 'baixo')
        matchStatus = item.quantidadeEstoque > 0 && item.quantidadeEstoque <= 3;
      if (filtroStatusEstoque === 'zerado') matchStatus = item.quantidadeEstoque === 0;
      if (filtroStatusEstoque === 'promo') matchStatus = item.emPromocao;

      return matchTermo && matchCat && matchStatus;
    });
  }, [estoque, buscaEstoque, filtroCategoriaEstoque, filtroStatusEstoque]);

  const ESTOQUE_PAGE_SIZE = 10;
  const totalPaginasEstoque = Math.max(1, Math.ceil(estoqueFiltrado.length / ESTOQUE_PAGE_SIZE));
  const paginaEstoqueSegura = Math.min(paginaEstoque, totalPaginasEstoque);
  const estoquePaginado = useMemo(() => {
    const start = (paginaEstoqueSegura - 1) * ESTOQUE_PAGE_SIZE;
    return estoqueFiltrado.slice(start, start + ESTOQUE_PAGE_SIZE);
  }, [estoqueFiltrado, paginaEstoqueSegura]);

  useEffect(() => {
    setPaginaEstoque(1);
  }, [buscaEstoque, filtroCategoriaEstoque, filtroStatusEstoque]);

  const ofertasAtivasList = useMemo(() => {
    const base = estoque.filter((i) => i.emPromocao);
    const filtered = base.filter(
      (i) =>
        !buscaOfertas.trim() ||
        i.nomePeca.toLowerCase().includes(buscaOfertas.toLowerCase()) ||
        getCategoriaEstoque(i).toLowerCase().includes(buscaOfertas.toLowerCase()),
    );
    if (filtroOfertasTab === 'populares') {
      return [...filtered].sort((a, b) => (b.visualizacoes || 0) - (a.visualizacoes || 0));
    }
    return filtered;
  }, [estoque, buscaOfertas, filtroOfertasTab]);

  const maisProcuradosNormalizados = useMemo(() => {
    const lista = dashboard?.maisProcuradosRegiao || [];
    return lista.map((item, idx) => ({
      ...item,
      posicao: item.posicao ?? idx + 1,
      compatibilidade: item.compatibilidadeResumo || item.compatibilidade || 'Universal',
      buscasUltimos7Dias: item.totalBuscas7d ?? item.buscasUltimos7Dias ?? 0,
      quantidadeMeuEstoque: item.quantidadeEstoqueLoja ?? item.quantidadeMeuEstoque ?? 0,
    }));
  }, [dashboard]);

  const maisProcuradosFiltrados = useMemo(() => {
    return maisProcuradosNormalizados.filter((item) => {
      const matchBusca =
        !buscaProcurados.trim() ||
        item.nomePeca.toLowerCase().includes(buscaProcurados.toLowerCase()) ||
        item.compatibilidade.toLowerCase().includes(buscaProcurados.toLowerCase());
      if (!matchBusca) return false;
      if (filtroProcuradosTab === 'sem-estoque') return item.quantidadeMeuEstoque === 0;
      if (filtroProcuradosTab === 'tendencias') return item.crescimentoPercentual >= 20;
      return true;
    });
  }, [maisProcuradosNormalizados, buscaProcurados, filtroProcuradosTab]);

  const ofertasExpirandoEmBreve = useMemo(
    () => ofertasAtivasList.filter((item) => isOfertaExpirandoEmBreve(item.dataFimPromocao)).length,
    [ofertasAtivasList],
  );

  const totalBuscasRegiao = useMemo(
    () => maisProcuradosNormalizados.reduce((acc, i) => acc + (i.buscasUltimos7Dias || 0), 0),
    [maisProcuradosNormalizados],
  );

  const crescimentoMedioRegiao = useMemo(() => {
    if (maisProcuradosNormalizados.length === 0) return 0;
    const soma = maisProcuradosNormalizados.reduce((acc, i) => acc + (i.crescimentoPercentual || 0), 0);
    return Math.round(soma / maisProcuradosNormalizados.length);
  }, [maisProcuradosNormalizados]);

  const motoMaisProcurada = useMemo(() => {
    if (maisProcuradosNormalizados.length === 0) return { nome: 'Diversos Modelos', percentual: 0 };
    const contagem: Record<string, number> = {};
    for (const item of maisProcuradosNormalizados) {
      const modelos = (item.compatibilidade || '')
        .split(',')
        .map((c) => c.trim())
        .filter(Boolean);
      for (const m of modelos) {
        const nomeSimplificado = m.replace(/\s*\([^)]*\)/g, '').trim();
        if (nomeSimplificado && nomeSimplificado.toLowerCase() !== 'universal') {
          contagem[nomeSimplificado] = (contagem[nomeSimplificado] || 0) + 1;
        }
      }
    }
    const entries = Object.entries(contagem);
    if (entries.length === 0) return { nome: 'Universal / Multimarcas', percentual: 100 };
    entries.sort((a, b) => b[1] - a[1]);
    const [topNome, topQtd] = entries[0];
    return {
      nome: topNome,
      percentual: Math.round((topQtd / maisProcuradosNormalizados.length) * 100),
    };
  }, [maisProcuradosNormalizados]);

  const horarioPicoCalculado = useMemo(() => {
    const diaSegSex =
      pfHorarios.find((h) => !h.fechado && h.dia.toLowerCase().includes('seg')) ||
      pfHorarios.find((h) => !h.fechado);
    if (diaSegSex) {
      return {
        faixa: `${diaSegSex.abre.slice(0, 2)}h - ${diaSegSex.fecha.slice(0, 2)}h`,
        dias: 'Seg a Sex',
      };
    }
    return { faixa: '08h - 18h', dias: 'Comercial' };
  }, [pfHorarios]);

  const statusLojaAtual = useMemo(() => {
    const agora = new Date();
    const diasNomes = ['Domingo', 'Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado'];
    const diaHoje = diasNomes[agora.getDay()];
    const configHoje = pfHorarios.find(
      (h) => h.dia.toLowerCase().trim() === diaHoje.toLowerCase().trim(),
    );
    if (!configHoje || configHoje.fechado) return { aberto: false, label: 'Fechado Agora' };

    const [horaAbre, minAbre] = configHoje.abre.split(':').map(Number);
    const [horaFecha, minFecha] = configHoje.fecha.split(':').map(Number);
    const minutosAtual = agora.getHours() * 60 + agora.getMinutes();
    const minutosAbre = (horaAbre || 0) * 60 + (minAbre || 0);
    const minutosFecha = (horaFecha || 0) * 60 + (minFecha || 0);

    if (minutosAtual >= minutosAbre && minutosAtual < minutosFecha) {
      return { aberto: true, label: `Aberto Agora (fecha às ${configHoje.fecha})` };
    }
    return { aberto: false, label: `Fechado Agora (abre às ${configHoje.abre})` };
  }, [pfHorarios]);

  if (loading) {
    return (
      <div className="lojista-loading-wrap">
        <Loader2 size={20} color="var(--primary)" className="icon-spin" />
        <span style={{ fontWeight: 600 }}>Carregando Painel de Gestão Lojista...</span>
      </div>
    );
  }

  if (lojaNaoEncontrada && !loja) {
    return (
      <div className="content-wrap">
        <section className="card lojista-empty-store-card">
          {successMsg && (
            <div className="lojista-success-banner">
              <CheckCircle2 size={18} color="var(--success-text)" />
              <span>{successMsg}</span>
            </div>
          )}
          {error && (
            <div style={{ marginBottom: 16 }}>
              <ErrorState text={error} />
            </div>
          )}

          <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 12 }}>
            <div className="perfil-section-icon" aria-hidden="true">
              <Store size={20} />
            </div>
            <div>
              <h1 style={{ margin: 0, fontSize: '1.35rem' }}>Nenhuma loja vinculada à sua conta</h1>
              <p style={{ margin: '4px 0 0', fontSize: '0.88rem' }}>
                Sua conta de lojista não possui uma loja cadastrada no momento. Cadastre uma nova
                loja abaixo para voltar a publicar peças no Radar.
              </p>
            </div>
          </div>

          <form onSubmit={handleCriarNovaLoja} className="form" style={{ marginTop: 18 }}>
            <Field label="Nome Fantasia da Loja *">
              <TextInput
                required
                value={novaLojaNome}
                onChange={(e) => setNovaLojaNome(e.target.value)}
                placeholder="Ex: Moto Peças Itabaiana"
                disabled={novaLojaSaving}
              />
            </Field>
            <Field label="Endereço Completo *">
              <TextInput
                required
                value={novaLojaEndereco}
                onChange={(e) => setNovaLojaEndereco(e.target.value)}
                placeholder="Rua, número, bairro, cidade - UF"
                disabled={novaLojaSaving}
              />
            </Field>
            <div className="lojista-form-grid-2">
              <Field label="CNPJ (opcional)">
                <TextInput
                  value={novaLojaCnpj}
                  onChange={(e) => setNovaLojaCnpj(e.target.value)}
                  placeholder="00.000.000/0001-00"
                  disabled={novaLojaSaving}
                />
              </Field>
              <Field label="Telefone / WhatsApp (opcional)">
                <TextInput
                  value={novaLojaTelefone}
                  onChange={(e) => setNovaLojaTelefone(e.target.value)}
                  placeholder="(79) 99999-0000"
                  disabled={novaLojaSaving}
                />
              </Field>
            </div>
            <Field label="E-mail Comercial (opcional)">
              <TextInput
                type="email"
                value={novaLojaEmail}
                onChange={(e) => setNovaLojaEmail(e.target.value)}
                placeholder={user?.email || 'contato@suaoficina.com.br'}
                disabled={novaLojaSaving}
              />
            </Field>

            <div className="lojista-form-footer" style={{ justifyContent: 'space-between' }}>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <Link to="/perfil" className="btn btn-ghost">
                  Gerenciar Conta
                </Link>
                <Link to="/" className="btn btn-outline">
                  Voltar ao Radar
                </Link>
              </div>
              <Button type="submit" disabled={novaLojaSaving}>
                {novaLojaSaving ? 'Cadastrando loja...' : 'Cadastrar nova loja'}
              </Button>
            </div>
          </form>
        </section>
      </div>
    );
  }

  return (
    <div className="lojista-shell">
      <LojistaSidebar
        activeTab={activeTab}
        onSelectTab={setActiveTab}
        loja={loja}
        fotoPerfilUrl={pfFotoPerfilUrl}
      />

      <div className="lojista-main">
        {loja && !loja.ativa && (
          <div className="lojista-inactive-banner" role="status">
            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              <AlertTriangle size={18} aria-hidden="true" />
              <span>
                <strong>Loja desativada:</strong> ela está oculta das buscas públicas e do mapa.
              </span>
            </div>
            <Button
              type="button"
              variant="primary"
              disabled={lojaActionLoading}
              onClick={() => void handleReativarLoja()}
            >
              <Power size={15} aria-hidden="true" />
              {lojaActionLoading ? 'Reativando...' : 'Reativar Loja'}
            </Button>
          </div>
        )}
        {error && (
          <div style={{ marginBottom: 16 }}>
            <ErrorState text={error} onRetry={() => void carregarTudo()} />
          </div>
        )}
        {successMsg && (
          <div className="lojista-success-banner">
            <CheckCircle2 size={18} color="var(--success-text)" />
            <span>{successMsg}</span>
          </div>
        )}

        <div key={activeTab} className="tab-transition-enter">
        <Suspense fallback={<Loading text="Carregando aba..." />}>
        {activeTab === 'resumo' && (
          <LojistaResumoTab
            dashboard={dashboard}
            estoque={estoque}
            ofertasAtivasCount={ofertasAtivasList.length}
            maisProcuradosNormalizados={maisProcuradosNormalizados}
            onChangeTab={setActiveTab}
            onExportCsv={exportarInventarioCsv}
            onQuickUpdateItem={handleQuickUpdateItem}
            onEditFoto={setEditandoFotoItem}
          />
        )}

        {activeTab === 'novo-produto' && (
          <LojistaNovoProdutoTab
            categoriasDisponiveis={categoriasDisponiveis}
            modelosMoto={modelosMoto}
            npNomePeca={npNomePeca}
            setNpNomePeca={setNpNomePeca}
            npCategoria={npCategoria}
            setNpCategoria={setNpCategoria}
            npNovaCategoria={npNovaCategoria}
            setNpNovaCategoria={setNpNovaCategoria}
            npMarca={npMarca}
            setNpMarca={setNpMarca}
            npCodigoSku={npCodigoSku}
            setNpCodigoSku={setNpCodigoSku}
            npDescricao={npDescricao}
            setNpDescricao={setNpDescricao}
            npFotoPecaUrl={npFotoPecaUrl}
            setNpFotoPecaUrl={setNpFotoPecaUrl}
            npModelosSelecionados={npModelosSelecionados}
            setNpModelosSelecionados={setNpModelosSelecionados}
            npTagMotoInput={npTagMotoInput}
            setNpTagMotoInput={setNpTagMotoInput}
            npQuantidade={npQuantidade}
            setNpQuantidade={setNpQuantidade}
            npAlertaMinimo={npAlertaMinimo}
            setNpAlertaMinimo={setNpAlertaMinimo}
            npPreco={npPreco}
            setNpPreco={setNpPreco}
            npEmPromocao={npEmPromocao}
            setNpEmPromocao={setNpEmPromocao}
            npPrecoPromo={npPrecoPromo}
            setNpPrecoPromo={setNpPrecoPromo}
            npSaving={npSaving}
            onSubmit={handleSalvarNovoProduto}
            onChangeTab={setActiveTab}
          />
        )}

        {activeTab === 'estoque' && (
          <LojistaEstoqueTab
            buscaEstoque={buscaEstoque}
            setBuscaEstoque={setBuscaEstoque}
            filtroCategoriaEstoque={filtroCategoriaEstoque}
            setFiltroCategoriaEstoque={setFiltroCategoriaEstoque}
            filtroStatusEstoque={filtroStatusEstoque}
            setFiltroStatusEstoque={setFiltroStatusEstoque}
            categoriasDisponiveis={categoriasDisponiveis}
            estoqueFiltrado={estoqueFiltrado}
            estoquePaginado={estoquePaginado}
            paginaEstoqueSegura={paginaEstoqueSegura}
            totalPaginasEstoque={totalPaginasEstoque}
            pageSize={ESTOQUE_PAGE_SIZE}
            setPaginaEstoque={setPaginaEstoque}
            onExportCsv={exportarInventarioCsv}
            onChangeTab={setActiveTab}
            onQuickUpdateItem={handleQuickUpdateItem}
            onConfigurarOferta={(item) => {
              setOfertaEstoqueId(item.id);
              setOfertaPrecoPromo(
                String(item.precoPromocional ?? Number((item.precoVenda * 0.8).toFixed(2))),
              );
              setActiveTab('criar-oferta');
            }}
            onEditFoto={setEditandoFotoItem}
          />
        )}

        {activeTab === 'ofertas' && (
          <LojistaOfertasTab
            dashboard={dashboard}
            ofertasAtivasList={ofertasAtivasList}
            ofertasExpirandoEmBreve={ofertasExpirandoEmBreve}
            filtroOfertasTab={filtroOfertasTab}
            setFiltroOfertasTab={setFiltroOfertasTab}
            buscaOfertas={buscaOfertas}
            setBuscaOfertas={setBuscaOfertas}
            onChangeTab={setActiveTab}
            onEditOferta={(oferta, precoPromo) => {
              setOfertaEstoqueId(oferta.id);
              setOfertaPrecoPromo(String(precoPromo));
              setActiveTab('criar-oferta');
            }}
            onEncerrarOferta={(oferta) =>
              handleQuickUpdateItem(oferta, oferta.quantidadeEstoque, oferta.precoVenda, false, null)
            }
            onEditFoto={setEditandoFotoItem}
          />
        )}

        {activeTab === 'criar-oferta' && (
          <LojistaCriarOfertaTab
            loja={loja}
            estoque={estoque}
            itemSelecionadoOferta={itemSelecionadoOferta}
            ofertaEstoqueId={ofertaEstoqueId}
            setOfertaEstoqueId={setOfertaEstoqueId}
            ofertaBuscaProduto={ofertaBuscaProduto}
            setOfertaBuscaProduto={setOfertaBuscaProduto}
            ofertaDescontoPct={ofertaDescontoPct}
            onDescontoChange={handleOfertaDescontoChange}
            ofertaPrecoPromo={ofertaPrecoPromo}
            setOfertaPrecoPromo={setOfertaPrecoPromo}
            onPrecoChange={handleOfertaPrecoChange}
            ofertaDataInicio={ofertaDataInicio}
            setOfertaDataInicio={setOfertaDataInicio}
            ofertaDataFim={ofertaDataFim}
            setOfertaDataFim={setOfertaDataFim}
            ofertaDestaqueMapa={ofertaDestaqueMapa}
            setOfertaDestaqueMapa={setOfertaDestaqueMapa}
            ofertaSaving={ofertaSaving}
            onSubmit={handlePublicarOferta}
            onChangeTab={setActiveTab}
            onEditFoto={setEditandoFotoItem}
          />
        )}

        {activeTab === 'mais-procurados' && (
          <LojistaMaisProcuradosTab
            raioProcurados={raioProcurados}
            setRaioProcurados={setRaioProcurados}
            periodoProcurados={periodoProcurados}
            setPeriodoProcurados={setPeriodoProcurados}
            totalBuscasRegiao={totalBuscasRegiao}
            crescimentoMedioRegiao={crescimentoMedioRegiao}
            motoMaisProcurada={motoMaisProcurada}
            horarioPicoCalculado={horarioPicoCalculado}
            maisProcuradosNormalizados={maisProcuradosNormalizados}
            maisProcuradosFiltrados={maisProcuradosFiltrados}
            filtroProcuradosTab={filtroProcuradosTab}
            setFiltroProcuradosTab={setFiltroProcuradosTab}
            buscaProcurados={buscaProcurados}
            setBuscaProcurados={setBuscaProcurados}
            onChangeTab={setActiveTab}
            onPrefillNovoProduto={(nomePeca) => {
              setNpNomePeca(nomePeca);
              setActiveTab('novo-produto');
            }}
            onCriarOfertaItem={handleCriarOfertaFromProcurado}
          />
        )}

        {activeTab === 'perfil' && (
          <LojistaPerfilTab
            loja={loja}
            user={user}
            editandoPerfil={editandoPerfil}
            setEditandoPerfil={setEditandoPerfil}
            pfNomeFantasia={pfNomeFantasia}
            setPfNomeFantasia={setPfNomeFantasia}
            pfFotoPerfilUrl={pfFotoPerfilUrl}
            setPfFotoPerfilUrl={setPfFotoPerfilUrl}
            pfTelefone={pfTelefone}
            setPfTelefone={setPfTelefone}
            pfEmailContato={pfEmailContato}
            setPfEmailContato={setPfEmailContato}
            pfEndereco={pfEndereco}
            setPfEndereco={setPfEndereco}
            pfHorarios={pfHorarios}
            setPfHorarios={setPfHorarios}
            pfFotos={pfFotos}
            galeriaSaving={galeriaSaving || pfSaving}
            pfSaving={pfSaving || galeriaSaving}
            lojaActionLoading={lojaActionLoading}
            statusLojaAtual={statusLojaAtual}
            onFotoFileChange={handleFotoPerfilFileChange}
            onAdicionarFotoGaleria={handleAdicionarFotoGaleria}
            onRemoverFotoGaleria={handleRemoverFotoGaleria}
            onDesativarLoja={handleDesativarLoja}
            onReativarLoja={handleReativarLoja}
            onExcluirLoja={handleExcluirLoja}
            onSubmit={handleSalvarPerfil}
          />
        )}
        </Suspense>
        </div>
      </div>

      <LojistaEditarFotoModal
        item={editandoFotoItem}
        saving={salvandoFoto}
        onClose={() => setEditandoFotoItem(null)}
        onSave={handleSalvarFotoPeca}
      />
    </div>
  );
}
