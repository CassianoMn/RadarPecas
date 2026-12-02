import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ProdutoFotoUpload } from '../../../components/ProdutoFotoUpload';
import type { EstoqueItemExtended } from '../lojistaTypes';
import { LojistaCriarOfertaTab } from '../LojistaCriarOfertaTab';
import { LojistaEditarFotoModal } from '../LojistaEditarFotoModal';
import { LojistaMaisProcuradosTab } from '../LojistaMaisProcuradosTab';
import { LojistaNovoProdutoTab } from '../LojistaNovoProdutoTab';
import { LojistaOfertasTab } from '../LojistaOfertasTab';
import { LojistaPerfilTab } from '../LojistaPerfilTab';
import { DEFAULT_HORARIOS_LOJA } from '../../../lib/formatters';

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

const itemOleo: EstoqueItemExtended = {
  id: 'est-1',
  lojaId: 'loja-1',
  pecaId: 7,
  nomePeca: 'Óleo de Motor Mobil Super Moto 4T 10W-30',
  categoria: 'Lubrificantes',
  categoriaPeca: 'Lubrificantes',
  sku: 'OLEO-MOBIL-10W30-4T',
  fotoPecaUrl: '/seed/oleo-mobil-4t.webp',
  quantidadeEstoque: 12,
  precoVenda: 38,
  emPromocao: true,
  precoPromocional: 32.68,
  precoEfetivo: 32.68,
  promocaoAtiva: true,
  dataInicioPromocao: '2026-12-01',
  dataFimPromocao: '2026-12-10',
  atualizadoEm: '2026-12-01T10:00:00Z',
  visualizacoes: 90,
  cliques: 18,
};

describe('Gestão de fotos no painel do lojista', () => {
  it('LojistaCriarOfertaTab exibe a foto real da peça na pré-visualização e aciona onEditFoto', () => {
    const onEditFoto = vi.fn();

    render(
      <LojistaCriarOfertaTab
        loja={{
          id: 'loja-1',
          usuarioId: 'u-1',
          nomeFantasia: 'Radar Motos & Peças Central',
          enderecoCompleto: 'Av. Central, 100',
          latitude: -10.9,
          longitude: -37.0,
          ativa: true,
          mediaAvaliacao: 5,
          totalAvaliacoes: 4,
        }}
        estoque={[itemOleo]}
        itemSelecionadoOferta={itemOleo}
        ofertaEstoqueId={itemOleo.id}
        setOfertaEstoqueId={vi.fn()}
        ofertaBuscaProduto=""
        setOfertaBuscaProduto={vi.fn()}
        ofertaDescontoPct="20"
        onDescontoChange={vi.fn()}
        ofertaPrecoPromo="32.68"
        setOfertaPrecoPromo={vi.fn()}
        onPrecoChange={vi.fn()}
        ofertaDataInicio="2026-12-01"
        setOfertaDataInicio={vi.fn()}
        ofertaDataFim="2026-12-10"
        setOfertaDataFim={vi.fn()}
        ofertaDestaqueMapa
        setOfertaDestaqueMapa={vi.fn()}
        ofertaSaving={false}
        onSubmit={vi.fn()}
        onChangeTab={vi.fn()}
        onEditFoto={onEditFoto}
      />,
    );

    const imgs = screen.getAllByRole('img', { name: itemOleo.nomePeca });
    expect(imgs.length).toBeGreaterThanOrEqual(2);
    for (const img of imgs) {
      expect(img).toHaveAttribute('src', '/seed/oleo-mobil-4t.webp');
    }

    const botoesAlterar = screen.getAllByRole('button', { name: /Alterar foto/i });
    fireEvent.click(botoesAlterar[0]);
    expect(onEditFoto).toHaveBeenCalledWith(itemOleo);
  });

  it('LojistaOfertasTab exibe a foto real da peça no card da oferta e aciona onEditFoto', () => {
    const onEditFoto = vi.fn();

    render(
      <LojistaOfertasTab
        dashboard={null}
        ofertasAtivasList={[{ ...itemOleo, fotoPecaUrl: '/seed/kit-relacao.webp' }]}
        ofertasExpirandoEmBreve={0}
        filtroOfertasTab="todas"
        setFiltroOfertasTab={vi.fn()}
        buscaOfertas=""
        setBuscaOfertas={vi.fn()}
        onChangeTab={vi.fn()}
        onEditOferta={vi.fn()}
        onEncerrarOferta={vi.fn()}
        onEditFoto={onEditFoto}
      />,
    );

    const img = screen.getByRole('img', { name: itemOleo.nomePeca });
    expect(img).toHaveAttribute('src', '/seed/kit-relacao.webp');

    fireEvent.click(
      screen.getByRole('button', { name: `Alterar foto de ${itemOleo.nomePeca}` }),
    );
    expect(onEditFoto).toHaveBeenCalledTimes(1);
  });

  it('LojistaMaisProcuradosTab exibe a foto real da peça no Top 3 e no ranking regional', () => {
    const procurados = [1, 2, 3, 4].map((pos) => ({
      posicao: pos,
      pecaId: pos,
      nomePeca: `Peça Ranking ${pos}`,
      categoria: 'Ignição',
      fotoPecaUrl: `/seed/vela-ignicao.webp`,
      compatibilidade: 'Honda CG 160 Titan',
      buscasUltimos7Dias: 100 - pos,
      crescimentoPercentual: 25,
      quantidadeMeuEstoque: 10,
      estoqueIdLoja: itemOleo.id,
    }));

    render(
      <LojistaMaisProcuradosTab
        raioProcurados="15"
        setRaioProcurados={vi.fn()}
        periodoProcurados="7"
        setPeriodoProcurados={vi.fn()}
        totalBuscasRegiao={390}
        crescimentoMedioRegiao={25}
        motoMaisProcurada={{ nome: 'Honda CG 160', percentual: 80 }}
        horarioPicoCalculado={{ faixa: '08h - 18h', dias: 'Seg a Sex' }}
        maisProcuradosNormalizados={procurados}
        maisProcuradosFiltrados={procurados}
        filtroProcuradosTab="tudo"
        setFiltroProcuradosTab={vi.fn()}
        buscaProcurados=""
        setBuscaProcurados={vi.fn()}
        onChangeTab={vi.fn()}
        onPrefillNovoProduto={vi.fn()}
      />,
    );

    for (const pos of [1, 2, 3, 4]) {
      const img = screen.getByRole('img', { name: `Peça Ranking ${pos}` });
      expect(img).toHaveAttribute('src', '/seed/vela-ignicao.webp');
    }
  });

  it('ProdutoFotoUpload valida formato/tamanho, aceita PNG válido, URL e remoção', async () => {
    const onChange = vi.fn();
    const { container, rerender } = render(
      <ProdutoFotoUpload value="" onChange={onChange} idPrefix="teste" />,
    );

    const fileInput = container.querySelector('input[type="file"]') as HTMLInputElement;

    const arquivoTexto = new File(['abc'], 'doc.txt', { type: 'text/plain' });
    fireEvent.change(fileInput, { target: { files: [arquivoTexto] } });
    expect(await screen.findByRole('alert')).toHaveTextContent('Formato não suportado');
    expect(onChange).not.toHaveBeenCalled();

    const arquivoGrande = new File([new Uint8Array(5 * 1024 * 1024 + 10)], 'grande.png', {
      type: 'image/png',
    });
    fireEvent.change(fileInput, { target: { files: [arquivoGrande] } });
    expect(await screen.findByRole('alert')).toHaveTextContent('no máximo 5MB');

    const arquivoValido = new File(['png-bytes'], 'peca.png', { type: 'image/png' });
    fireEvent.change(fileInput, { target: { files: [arquivoValido] } });
    await waitFor(() => {
      expect(onChange).toHaveBeenCalledWith(expect.stringMatching(/^data:image\/png;base64,/));
    });

    const urlInput = screen.getByPlaceholderText('https://... ou /seed/...');
    fireEvent.change(urlInput, { target: { value: 'https://cdn.example.com/foto.webp' } });
    expect(onChange).toHaveBeenCalledWith('https://cdn.example.com/foto.webp');

    rerender(
      <ProdutoFotoUpload
        value="https://cdn.example.com/foto.webp"
        onChange={onChange}
        idPrefix="teste"
      />,
    );
    fireEvent.click(screen.getByRole('button', { name: /Remover/i }));
    expect(onChange).toHaveBeenCalledWith('');
  });

  it('LojistaEditarFotoModal exibe peça e envia foto atualizada via onSave', async () => {
    const onSave = vi.fn().mockResolvedValue(null);
    const onClose = vi.fn();

    render(
      <LojistaEditarFotoModal
        item={{
          pecaId: 7,
          nomePeca: 'Óleo de Motor Mobil Super Moto 4T',
          sku: 'OLEO-MOBIL-10W30-4T',
          fotoPecaUrl: '/seed/oleo-mobil-4t.webp',
        }}
        saving={false}
        onClose={onClose}
        onSave={onSave}
      />,
    );

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('SKU: OLEO-MOBIL-10W30-4T')).toBeInTheDocument();

    const urlInput = screen.getByPlaceholderText('https://... ou /seed/...');
    fireEvent.change(urlInput, { target: { value: 'https://cdn.example.com/oleo-atualizado.webp' } });

    fireEvent.click(screen.getByRole('button', { name: 'Salvar Foto' }));

    await waitFor(() => {
      expect(onSave).toHaveBeenCalledWith(7, 'https://cdn.example.com/oleo-atualizado.webp');
    });
  });

  it('LojistaEditarFotoModal exibe erro retornado pela API dentro do modal', async () => {
    const onSave = vi.fn().mockResolvedValue('Erro ao salvar imagem no servidor.');

    render(
      <LojistaEditarFotoModal
        item={{
          pecaId: 7,
          nomePeca: 'Óleo de Motor Mobil Super Moto 4T',
          fotoPecaUrl: '/seed/oleo-mobil-4t.webp',
        }}
        saving={false}
        onClose={vi.fn()}
        onSave={onSave}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Salvar Foto' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Erro ao salvar imagem no servidor.');
  });

  it('LojistaPerfilTab exibe todas as fotos da galeria (>3) e aciona onRemoverFotoGaleria', async () => {
    const onRemoverFotoGaleria = vi.fn().mockResolvedValue(undefined);
    const fotos = [
      'https://cdn.example.com/fachada.jpg',
      '/seed/oleo-mobil-4t.webp',
      'https://cdn.example.com/balcao.jpg',
      'https://cdn.example.com/oficina.jpg',
    ];

    render(
      <LojistaPerfilTab
        loja={{
          id: 'loja-1',
          usuarioId: 'u-1',
          nomeFantasia: 'Radar Motos & Peças Central',
          enderecoCompleto: 'Av. Central, 100',
          latitude: -10.9,
          longitude: -37.0,
          ativa: true,
          mediaAvaliacao: 5,
          totalAvaliacoes: 4,
          galeriaFotosUrls: fotos,
        }}
        user={null}
        editandoPerfil={false}
        setEditandoPerfil={vi.fn()}
        pfNomeFantasia="Radar Motos & Peças Central"
        setPfNomeFantasia={vi.fn()}
        pfFotoPerfilUrl=""
        setPfFotoPerfilUrl={vi.fn()}
        pfTelefone="(79) 99999-0000"
        setPfTelefone={vi.fn()}
        pfEmailContato="loja@example.com"
        setPfEmailContato={vi.fn()}
        pfEndereco="Av. Central, 100"
        setPfEndereco={vi.fn()}
        pfHorarios={DEFAULT_HORARIOS_LOJA}
        setPfHorarios={vi.fn()}
        pfFotos={fotos}
        galeriaSaving={false}
        pfSaving={false}
        statusLojaAtual={{ aberto: true, label: 'Aberto Agora' }}
        onFotoFileChange={vi.fn()}
        onAdicionarFotoGaleria={vi.fn().mockResolvedValue(null)}
        onRemoverFotoGaleria={onRemoverFotoGaleria}
        onSubmit={vi.fn().mockResolvedValue(undefined)}
      />,
    );

    expect(screen.getByText('(4/12 fotos)')).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Foto 1 da galeria da loja' })).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Foto 4 da galeria da loja' })).toHaveAttribute(
      'src',
      'https://cdn.example.com/oficina.jpg',
    );

    fireEvent.click(screen.getByRole('button', { name: 'Remover foto 2 da galeria' }));
    await waitFor(() => {
      expect(onRemoverFotoGaleria).toHaveBeenCalledWith(1);
    });
  });

  it('LojistaPerfilTab abre modal da galeria no estado vazio, valida envio e aciona onAdicionarFotoGaleria', async () => {
    const onAdicionarFotoGaleria = vi.fn().mockResolvedValue(null);

    render(
      <LojistaPerfilTab
        loja={{
          id: 'loja-1',
          usuarioId: 'u-1',
          nomeFantasia: 'Radar Motos & Peças Central',
          enderecoCompleto: 'Av. Central, 100',
          latitude: -10.9,
          longitude: -37.0,
          ativa: true,
          mediaAvaliacao: 5,
          totalAvaliacoes: 4,
        }}
        user={null}
        editandoPerfil={false}
        setEditandoPerfil={vi.fn()}
        pfNomeFantasia="Radar Motos & Peças Central"
        setPfNomeFantasia={vi.fn()}
        pfFotoPerfilUrl=""
        setPfFotoPerfilUrl={vi.fn()}
        pfTelefone=""
        setPfTelefone={vi.fn()}
        pfEmailContato=""
        setPfEmailContato={vi.fn()}
        pfEndereco="Av. Central, 100"
        setPfEndereco={vi.fn()}
        pfHorarios={DEFAULT_HORARIOS_LOJA}
        setPfHorarios={vi.fn()}
        pfFotos={[]}
        galeriaSaving={false}
        pfSaving={false}
        statusLojaAtual={{ aberto: false, label: 'Fechado Agora' }}
        onFotoFileChange={vi.fn()}
        onAdicionarFotoGaleria={onAdicionarFotoGaleria}
        onRemoverFotoGaleria={vi.fn().mockResolvedValue(undefined)}
        onSubmit={vi.fn().mockResolvedValue(undefined)}
      />,
    );

    expect(screen.getByText('(0/12 fotos)')).toBeInTheDocument();
    expect(screen.getByText(/ainda não possui fotos na galeria/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /\+ Adicionar Foto/i }));
    expect(screen.getByRole('dialog')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Adicionar à Galeria' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Selecione uma imagem ou informe uma URL válida.',
    );
    expect(onAdicionarFotoGaleria).not.toHaveBeenCalled();

    const urlInput = screen.getByPlaceholderText('https://... ou /seed/...');
    fireEvent.change(urlInput, { target: { value: 'https://cdn.example.com/nova-fachada.webp' } });
    fireEvent.click(screen.getByRole('button', { name: 'Adicionar à Galeria' }));

    await waitFor(() => {
      expect(onAdicionarFotoGaleria).toHaveBeenCalledWith(
        'https://cdn.example.com/nova-fachada.webp',
      );
    });

    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
  });

  it('LojistaPerfilTab mantém modal da galeria aberto e exibe erro retornado pela API', async () => {
    const onAdicionarFotoGaleria = vi.fn().mockResolvedValue('Galeria cheia no servidor.');

    render(
      <LojistaPerfilTab
        loja={{
          id: 'loja-1',
          usuarioId: 'u-1',
          nomeFantasia: 'Radar Motos & Peças Central',
          enderecoCompleto: 'Av. Central, 100',
          latitude: -10.9,
          longitude: -37.0,
          ativa: true,
          mediaAvaliacao: 5,
          totalAvaliacoes: 4,
        }}
        user={null}
        editandoPerfil={false}
        setEditandoPerfil={vi.fn()}
        pfNomeFantasia="Radar Motos & Peças Central"
        setPfNomeFantasia={vi.fn()}
        pfFotoPerfilUrl=""
        setPfFotoPerfilUrl={vi.fn()}
        pfTelefone=""
        setPfTelefone={vi.fn()}
        pfEmailContato=""
        setPfEmailContato={vi.fn()}
        pfEndereco="Av. Central, 100"
        setPfEndereco={vi.fn()}
        pfHorarios={DEFAULT_HORARIOS_LOJA}
        setPfHorarios={vi.fn()}
        pfFotos={[]}
        galeriaSaving={false}
        pfSaving={false}
        statusLojaAtual={{ aberto: false, label: 'Fechado Agora' }}
        onFotoFileChange={vi.fn()}
        onAdicionarFotoGaleria={onAdicionarFotoGaleria}
        onRemoverFotoGaleria={vi.fn().mockResolvedValue(undefined)}
        onSubmit={vi.fn().mockResolvedValue(undefined)}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: /\+ Adicionar Foto/i }));
    const urlInput = screen.getByPlaceholderText('https://... ou /seed/...');
    fireEvent.change(urlInput, { target: { value: 'https://cdn.example.com/foto-erro.webp' } });
    fireEvent.click(screen.getByRole('button', { name: 'Adicionar à Galeria' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Galeria cheia no servidor.');
    expect(screen.getByRole('dialog')).toBeInTheDocument();
  });

  it('LojistaNovoProdutoTab mantém Quantidade em Estoque e Alerta Estoque Baixo no mesmo grid resp-grid-2', () => {
    const { container } = render(
      <LojistaNovoProdutoTab
        categoriasDisponiveis={['Freios']}
        modelosMoto={[]}
        npNomePeca=""
        setNpNomePeca={vi.fn()}
        npCategoria="Freios"
        setNpCategoria={vi.fn()}
        npNovaCategoria=""
        setNpNovaCategoria={vi.fn()}
        npMarca=""
        setNpMarca={vi.fn()}
        npCodigoSku=""
        setNpCodigoSku={vi.fn()}
        npDescricao=""
        setNpDescricao={vi.fn()}
        npFotoPecaUrl=""
        setNpFotoPecaUrl={vi.fn()}
        npModelosSelecionados={[]}
        setNpModelosSelecionados={vi.fn()}
        npTagMotoInput=""
        setNpTagMotoInput={vi.fn()}
        npQuantidade="15"
        setNpQuantidade={vi.fn()}
        npAlertaMinimo="3"
        setNpAlertaMinimo={vi.fn()}
        npPreco="150.00"
        setNpPreco={vi.fn()}
        npEmPromocao={false}
        setNpEmPromocao={vi.fn()}
        npPrecoPromo=""
        setNpPrecoPromo={vi.fn()}
        npSaving={false}
        onSubmit={vi.fn().mockResolvedValue(undefined)}
        onChangeTab={vi.fn()}
      />,
    );

    const gridRow = container.querySelector('.resp-grid-2');
    expect(gridRow).not.toBeNull();
    const qtdInput = screen.getByDisplayValue('15');
    const alertaInput = screen.getByDisplayValue('3');
    expect(gridRow).toContainElement(qtdInput);
    expect(gridRow).toContainElement(alertaInput);
  });
});
