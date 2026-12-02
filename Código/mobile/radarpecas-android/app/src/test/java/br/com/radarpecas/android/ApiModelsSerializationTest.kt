package br.com.radarpecas.android

import br.com.radarpecas.android.core.network.ApiResponse
import br.com.radarpecas.android.core.network.AtualizarPromocaoRequest
import br.com.radarpecas.android.core.network.AvaliacoesResumoDto
import br.com.radarpecas.android.core.network.DashboardLojistaDto
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LoginResponse
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.OfertaBuscaItemDto
import br.com.radarpecas.android.core.network.OfertaDetalheDto
import br.com.radarpecas.android.core.network.PagedResult
import br.com.radarpecas.android.core.network.PecaDetalheDto
import br.com.radarpecas.android.core.network.UpdateEstoqueRequest
import br.com.radarpecas.android.core.network.UserProfileDto
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiModelsSerializationTest {

    @Test
    fun deserializeLoginResponseWithRefreshToken() {
        val raw = """
            {
              "success": true,
              "message": "Login realizado com sucesso.",
              "data": {
                "token": "eyJ.access.sig",
                "refreshToken": "eyJ.refresh.sig",
                "expiresAtUtc": "2026-12-01T20:00:00Z",
                "refreshExpiresAtUtc": "2026-12-30T20:00:00Z",
                "userId": "11111111-1111-1111-1111-111111111111",
                "nome": "Lucas Oliveira",
                "email": "motociclista@radarpecas.com.br",
                "tipoUsuario": "MOTOCICLISTA"
              }
            }
        """.trimIndent()

        val parsed = NetworkModule.json.decodeFromString(
            ApiResponse.serializer(LoginResponse.serializer()),
            raw,
        )

        assertTrue(parsed.success)
        assertEquals("eyJ.access.sig", parsed.data?.token)
        assertEquals("eyJ.refresh.sig", parsed.data?.refreshToken)
        assertEquals("MOTOCICLISTA", parsed.data?.tipoUsuario)
    }

    @Test
    fun deserializeOfertaBuscaIgnoringUnknownKeys() {
        val raw = """
            [
              {
                "estoqueId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                "pecaId": 42,
                "nomePeca": "Pastilha de Freio Dianteira",
                "categoria": "Freios",
                "fotoPecaUrl": "/seed/pastilha-freio.webp",
                "especificacoes": "Composto semimetálico",
                "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                "nomeLoja": "Itabaiana Motos Honda",
                "precoVenda": 65.90,
                "precoEfetivo": 54.90,
                "promocaoAtiva": true,
                "quantidadeEstoque": 12,
                "compativel": true,
                "campoFuturoIgnorado": "ok"
              }
            ]
        """.trimIndent()

        val items = NetworkModule.json.decodeFromString(
            ListSerializer(OfertaBuscaItemDto.serializer()),
            raw,
        )

        assertEquals(1, items.size)
        assertEquals(54.90, items[0].precoEfetivo, 0.001)
        assertTrue(items[0].promocaoAtiva)
        assertEquals("Composto semimetálico", items[0].especificacoes)
    }

    @Test
    fun deserializeOfertaDetalheWithPecaLojaAndCompatibilidades() {
        val result = NetworkModule.json.decodeFromString<ApiResponse<OfertaDetalheDto>>(
            """
            {
              "success": true,
              "data": {
                "estoqueId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                "peca": {
                  "id": 42, "sku": "PF-042", "codigoEan": "7891234567890",
                  "nome": "Pastilha", "categoria": "Freios", "especificacoes": "Semimetálica"
                },
                "loja": {"id": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "nomeFantasia": "Motos Honda"},
                "compatibilidades": [{"id": 7, "marca": "Honda", "modelo": "CG 160", "anoInicio": 2016}],
                "quantidadeEstoque": 12, "precoVenda": 65.90, "emPromocao": true,
                "precoPromocional": 54.90, "precoEfetivo": 54.90, "promocaoAtiva": true,
                "dataInicioPromocao": "2026-11-30", "dataFimPromocao": "2026-12-05",
                "distanciaKm": 2.4, "visualizacoes": 17, "cliques": 3
              }
            }
            """.trimIndent(),
        )

        assertTrue(result.success)
        val oferta = requireNotNull(result.data)
        assertEquals("7891234567890", oferta.peca.codigoEan)
        assertEquals("Semimetálica", oferta.peca.especificacoes)
        assertEquals("Motos Honda", oferta.loja.nomeFantasia)
        assertEquals("CG 160", oferta.compatibilidades.single().modelo)
        assertEquals(54.90, oferta.precoEfetivo, 0.001)
        assertEquals("2026-11-30", oferta.dataInicioPromocao)
        assertEquals("2026-12-05", oferta.dataFimPromocao)
        assertEquals(2.4, requireNotNull(oferta.distanciaKm), 0.001)
        assertEquals(17, oferta.visualizacoes)
        assertEquals(3, oferta.cliques)
    }

    @Test
    fun deserializeAvaliacoesResumoWithNullableComentario() {
        val result = NetworkModule.json.decodeFromString<ApiResponse<AvaliacoesResumoDto>>(
            """
            {
              "success": true,
              "data": {
                "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "mediaNotas": 5.0,
                "totalAvaliacoes": 1, "percentualRecomendacao": 100.0,
                "avaliacoes": [{
                  "id": "cccccccc-cccc-cccc-cccc-cccccccccccc", "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                  "usuarioId": "11111111-1111-1111-1111-111111111111", "nomeUsuario": "Lucas Oliveira",
                  "nota": 5, "comentario": null, "recomenda": true, "dataAvaliacao": "2026-11-30T15:20:00Z"
                }]
              }
            }
            """.trimIndent(),
        )

        val resumo = requireNotNull(result.data)
        assertEquals(5.0, resumo.mediaNotas, 0.001)
        assertEquals(100.0, resumo.percentualRecomendacao, 0.001)
        assertEquals(1, resumo.totalAvaliacoes)
        val avaliacao = resumo.avaliacoes.single()
        assertNull(avaliacao.comentario)
        assertTrue(avaliacao.recomenda)
        assertEquals("2026-11-30T15:20:00Z", avaliacao.dataAvaliacao)
    }

    @Test
    fun deserializeEstoqueItemInPagedResult() {
        val result = NetworkModule.json.decodeFromString<ApiResponse<PagedResult<EstoqueItemDto>>>(
            """
            {
              "success": true,
              "data": {
                "page": 1, "pageSize": 10, "totalCount": 1, "totalPages": 1,
                "items": [{
                  "id": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                  "nomeLoja": "Motos Honda", "pecaId": 42, "nomePeca": "Pastilha", "categoriaPeca": "Freios",
                  "sku": null, "quantidadeEstoque": 2, "alertaEstoqueMinimo": 3, "estoqueBaixo": true,
                  "precoVenda": 65.90, "emPromocao": false, "precoPromocional": null, "precoEfetivo": 65.90,
                  "promocaoAtiva": false, "visualizacoes": 17, "cliques": 3,
                  "descricaoCompatibilidade": "Honda CG 160", "dataAtualizacao": "2026-11-30T15:20:00Z"
                }]
              }
            }
            """.trimIndent(),
        )

        val page = requireNotNull(result.data)
        assertEquals(10, page.pageSize)
        val item = page.items.single()
        assertEquals(42, item.pecaId)
        assertTrue(item.estoqueBaixo)
        assertEquals(3, item.alertaEstoqueMinimo)
        assertNull(item.precoPromocional)
        assertNull(item.dataFimPromocao)
        assertEquals("Honda CG 160", item.descricaoCompatibilidade)
        assertEquals("2026-11-30T15:20:00Z", item.dataAtualizacao)
    }

    @Test
    fun deserializeUserProfileWithLoja() {
        val result = NetworkModule.json.decodeFromString<ApiResponse<UserProfileDto>>(
            """
            {
              "success": true,
              "data": {
                "id": "11111111-1111-1111-1111-111111111111", "nome": "Lucas Oliveira",
                "email": "lojista@radarpecas.com.br", "tipoUsuario": "LOJISTA",
                "dataCadastro": "2026-11-30T15:20:00Z",
                "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "nomeLoja": "Motos Honda"
              }
            }
            """.trimIndent(),
        )

        val profile = requireNotNull(result.data)
        assertEquals("11111111-1111-1111-1111-111111111111", profile.id)
        assertEquals("LOJISTA", profile.tipoUsuario)
        assertEquals("2026-11-30T15:20:00Z", profile.dataCadastro)
        assertEquals("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", profile.lojaId)
        assertEquals("Motos Honda", profile.nomeLoja)
    }

    @Test
    fun deserializeLocalizacaoSugestaoWithAddressFields() {
        val result = NetworkModule.json.decodeFromString<ApiResponse<List<LocalizacaoSugestaoDto>>>(
            """
            {
              "success": true,
              "data": [
                {
                  "displayName": "Rua São Paulo, Itabaiana, Sergipe, Brasil", "titulo": "Rua São Paulo",
                  "subtitulo": "Itabaiana, SE", "rua": "Rua São Paulo", "cidade": "Itabaiana",
                  "estado": "Sergipe", "pais": "Brasil", "nomeFormatadoPadrao": "Rua São Paulo, Itabaiana - SE",
                  "latitude": -10.686, "longitude": -37.425, "tipo": "residential"
                },
                {"titulo": "Itabaiana", "rua": null, "latitude": -10.686, "longitude": -37.425}
              ]
            }
            """.trimIndent(),
        )

        val (endereco, cidade) = requireNotNull(result.data)
        assertEquals("Rua São Paulo", endereco.rua)
        assertEquals("Brasil", endereco.pais)
        assertEquals("Rua São Paulo, Itabaiana - SE", endereco.nomeFormatadoPadrao)
        assertEquals("residential", endereco.tipo)
        assertEquals(-10.686, endereco.latitude, 0.001)
        assertNull(cidade.rua)
        assertNull(cidade.tipo)
    }

    @Test
    fun deserializeDashboardLojistaAndPecaDetalhe() {
        val dashResult = NetworkModule.json.decodeFromString<ApiResponse<DashboardLojistaDto>>(
            """
            {
              "success": true,
              "data": {
                "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                "nomeLoja": "Itabaiana Motos",
                "totalProdutosCadastrados": 14,
                "totalItensEstoqueBaixo": 2,
                "totalOfertasAtivas": 4,
                "buscasRadar24h": 53,
                "totalVisualizacoesOfertas": 290,
                "totalCliquesOfertas": 41,
                "mediaAvaliacaoLoja": 4.9,
                "totalAvaliacoes": 28,
                "itensEstoqueCritico": [],
                "ofertasMaisAcessadas": [
                  {"estoqueId": "est-1", "nomePeca": "Kit Relação", "preco": 119.90, "visualizacoes": 90, "cliques": 15}
                ],
                "maisProcuradosRegiao": [
                  {
                    "pecaId": 7, "nomePeca": "Óleo Mobil 4T", "categoria": "Lubrificantes",
                    "fotoPecaUrl": "/seed/oleo-mobil.webp",
                    "compatibilidadeResumo": "Universal", "totalBuscas7d": 180,
                    "crescimentoPercentual": 25, "quantidadeEstoqueLoja": 0,
                    "estoqueIdLoja": null, "precoVendaLoja": null
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        val dash = requireNotNull(dashResult.data)
        assertEquals(14, dash.totalProdutosCadastrados)
        assertEquals(53, dash.buscasRadar24h)
        assertEquals("Kit Relação", dash.ofertasMaisAcessadas.single().nomePeca)
        assertEquals(25, dash.maisProcuradosRegiao.single().crescimentoPercentual)
        assertEquals("/seed/oleo-mobil.webp", dash.maisProcuradosRegiao.single().fotoPecaUrl)

        val pecaResult = NetworkModule.json.decodeFromString<ApiResponse<PecaDetalheDto>>(
            """
            {
              "success": true,
              "data": {
                "id": 7, "sku": "OIL-07", "codigoEan": "789000000007",
                "nome": "Óleo Mobil 4T", "categoria": "Lubrificantes",
                "compatibilidades": [{"id": 1, "marca": "Honda", "modelo": "CG 160"}]
              }
            }
            """.trimIndent(),
        )
        val peca = requireNotNull(pecaResult.data)
        assertEquals(7, peca.id)
        assertEquals("CG 160", peca.compatibilidades.single().modelo)
    }

    @Test
    fun serializePromoAndStockRequestsAlwaysIncludeZeroAndFalseFields() {
        val encerrarJson = NetworkModule.json.encodeToString(
            AtualizarPromocaoRequest.serializer(),
            AtualizarPromocaoRequest(emPromocao = false),
        )
        assertTrue(encerrarJson.contains("\"emPromocao\":false"))

        val zerarJson = NetworkModule.json.encodeToString(
            UpdateEstoqueRequest.serializer(),
            UpdateEstoqueRequest(quantidadeEstoque = 0, alertaEstoqueMinimo = 0, precoVenda = 49.9),
        )
        assertTrue(zerarJson.contains("\"quantidadeEstoque\":0"))
        assertTrue(zerarJson.contains("\"alertaEstoqueMinimo\":0"))
    }
}
