package br.com.radarpecas.android

import br.com.radarpecas.android.core.config.AssetUrlResolver
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.intent.ExternalIntents
import br.com.radarpecas.android.core.network.ApiResponse
import br.com.radarpecas.android.core.network.LoginRequest
import br.com.radarpecas.android.core.network.LoginResponse
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.UserProfileDto
import br.com.radarpecas.android.core.util.calcularDescontoPercentual
import br.com.radarpecas.android.core.util.calcularPrecoComDesconto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.isOfertaExpirandoEmBreve
import br.com.radarpecas.android.core.util.isPromocaoExpirada
import br.com.radarpecas.android.core.util.limitesAnoMoto
import br.com.radarpecas.android.core.util.parseDecimalInput
import br.com.radarpecas.android.core.util.parseHorariosEditor
import br.com.radarpecas.android.core.util.serializeEspecificacoesJson
import br.com.radarpecas.android.core.util.serializeHorariosEditor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Testes baseados em propriedades (PBT) para regressões históricas do app Android:
 * JSONB de especificações (a791fe0), limites de ano (3ccd35c), assets /seed/ (b96ea96),
 * corrida de sessionVersion (7f17f9e), vigência/desconto/moeda e DDI 55 do WhatsApp.
 */
class HistoricalBugsPropertyTest {

    @Test
    fun serializeEspecificacoesJsonSempreRetornaNullOuJsonObjectValido() {
        PropCheck.forAll(
            name = "serializeEspecificacoesJson (a791fe0)",
            generator = { gen -> gen.text(60) },
            edgeCases = listOf(
                "",
                "   ",
                "{cor: azul",
                "{invalido\nchave: valor",
                "{\"ok\":true}",
                "[1,2,3]",
                "Marca: Cobreq\nModelo: N-905",
            ),
            assertion = { raw ->
                val result = serializeEspecificacoesJson(raw)
                if (raw.isBlank()) {
                    assertNull(result)
                } else {
                    assertNotNull(result)
                    val parsed = NetworkModule.json.parseToJsonElement(result!!)
                    assertTrue("Esperava JsonObject, obteve $parsed", parsed is JsonObject)
                }
            },
        )
    }

    @Test
    fun formatCurrencyBrlEParseDecimalInputFazemRoundtripSemQuebrarComNbsp() {
        PropCheck.forAll(
            name = "parseDecimalInput(formatCurrencyBrl(x)) roundtrip",
            generator = { gen -> gen.int(1, 99_999_999) / 100.0 },
            edgeCases = listOf(0.01, 1.0, 65.90, 1234.56, 999_999.99),
            assertion = { valor ->
                val formatted = formatCurrencyBrl(valor)
                val parsed = parseDecimalInput(formatted)
                assertNotNull("Falhou ao parsear '$formatted'", parsed)
                assertTrue(
                    "Roundtrip divergiu: $valor -> '$formatted' -> $parsed",
                    abs(parsed!! - valor) <= 0.01,
                )
            },
        )
    }

    @Test
    fun descontoPercentualEPrecoComDescontoNuncaEstouramIntNemInvertemOrdem() {
        PropCheck.forAll(
            name = "calcularDescontoPercentual & calcularPrecoComDesconto",
            generator = { gen ->
                Triple(
                    gen.double(1.0, 50_000_000.0),
                    gen.int(1, 99),
                    gen.double(0.01, 50_000_000.0),
                )
            },
            edgeCases = listOf(
                Triple(25_000_000.0, 10, 20_000_000.0),
                Triple(100.0, 99, 1.0),
                Triple(0.0, 20, 0.0),
            ),
            assertion = { (precoVenda, pct, precoPromo) ->
                val desconto = calcularDescontoPercentual(precoVenda, precoPromo)
                assertTrue("Desconto fora de [0,99]: $desconto", desconto in 0..99)
                if (precoVenda > 0.0 && precoPromo > 0.0 && precoPromo < precoVenda) {
                    assertTrue("Esperava desconto >= 1", desconto >= 1)
                }

                val calculado = calcularPrecoComDesconto(precoVenda, pct)
                assertTrue("Preço com desconto não finito: $calculado", calculado.isFinite())
                assertTrue("Preço com desconto negativo: $calculado", calculado >= 0.0)
                if (precoVenda >= 1.0) {
                    assertTrue("Preço com desconto ($calculado) >= venda ($precoVenda)", calculado < precoVenda)
                }
            },
        )
    }

    @Test
    fun limitesAnoMotoSempreMantemInvariante1950MenorIgualMinMenorIgualMax() {
        PropCheck.forAll(
            name = "limitesAnoMoto (3ccd35c)",
            generator = { gen ->
                Triple(
                    if (gen.bool()) gen.int(1800, 2100) else null,
                    if (gen.bool()) gen.int(1800, 2100) else null,
                    gen.int(2020, 2035),
                )
            },
            edgeCases = listOf(
                Triple(2050, 1940, 2026),
                Triple(null, 1930, 2026),
                Triple(1900, 1900, 2026),
                Triple(2025, 2010, 2026),
            ),
            assertion = { (inicio, fim, utcYear) ->
                val (minAno, maxAno) = limitesAnoMoto(inicio, fim, utcYear)
                assertTrue("minAno < 1950: $minAno", minAno >= 1950)
                assertTrue("maxAno > utcYear+2: $maxAno", maxAno <= utcYear + 2)
                assertTrue("minAno ($minAno) > maxAno ($maxAno)", minAno <= maxAno)
            },
        )
    }

    @Test
    fun parseESerializeHorariosEditorSempreRetornam7DiasESaoIdempotentes() {
        PropCheck.forAll(
            name = "parseHorariosEditor idempotencia",
            generator = { gen ->
                when (gen.int(0, 3)) {
                    0 -> gen.text(40)
                    1 -> """{"seg_sab":"08:00 - 17:00","dom":"Fechado"}"""
                    2 -> """{"seg_sex":"07:30 às 18:30","sab":"08:00 às 12:00"}"""
                    else -> "Segunda a Sábado: 08:00 às 18:00 | Domingo: Fechado"
                }
            },
            edgeCases = listOf(
                "",
                "{quebrado",
                """{"seg_sab":"08:30 - 17:30","dom":"Fechado"}""",
            ),
            assertion = { raw ->
                val once = parseHorariosEditor(raw)
                assertEquals(7, once.size)
                val serialized = serializeHorariosEditor(once)
                val twice = parseHorariosEditor(serialized)
                assertEquals(once, twice)
            },
        )
    }

    @Test
    fun vigenciaPromocaoExpiradaEExpirandoEmBreveSaoMutuamenteExclusivas() {
        PropCheck.forAll(
            name = "isPromocaoExpirada vs isOfertaExpirandoEmBreve (91a3f42)",
            generator = { gen ->
                val year = gen.int(2024, 2029)
                val month = gen.int(1, 12)
                val day = gen.int(1, 28)
                val hojeDay = gen.int(1, 28)
                val fimIso = "%04d-%02d-%02d".format(year, month, day)
                val hojeIso = "%04d-%02d-%02d".format(year, month, hojeDay)
                fimIso to hojeIso
            },
            assertion = { (fimIso, hojeIso) ->
                val expirada = isPromocaoExpirada(fimIso, hojeIso)
                val expirando = isOfertaExpirandoEmBreve(fimIso, hojeIso)
                assertFalse("Não pode ser expirada e expirando simultaneamente: fim=$fimIso hoje=$hojeIso", expirada && expirando)
                if (fimIso < hojeIso) assertTrue(expirada)
                if (fimIso == hojeIso) {
                    assertFalse(expirada)
                    assertTrue(expirando)
                }
            },
        )
    }

    @Test
    fun assetUrlResolverBloqueiaTraversalEOrigensExternasNoSeedFallback() {
        val bloqueados = listOf(
            "/seed/.",
            "/seed/..",
            "/seed/../segredo.webp",
            "/seed/sub/foto.webp",
            "https://example.com/seed/foto.webp",
            "javascript:alert(1)",
            "",
        )
        for (bad in bloqueados) {
            assertNull("Esperava null para '$bad'", AssetUrlResolver.resolveBundledSeedAsset(bad))
        }

        PropCheck.forAll(
            name = "AssetUrlResolver.resolveBundledSeedAsset (b96ea96)",
            generator = { gen -> gen.stringFrom("abcdefghijklmnopqrstuvwxyz0123456789_-", 1, 16) + ".webp" },
            assertion = { fileName ->
                val bundled = AssetUrlResolver.resolveBundledSeedAsset("/seed/$fileName?v=1")
                assertEquals("file:///android_asset/seed/$fileName", bundled)
                val resolved = AssetUrlResolver.resolve("/seed/$fileName", "https://api.radarpecas.test/api/")
                assertEquals("https://api.radarpecas.test/seed/$fileName", resolved)
            },
        )
    }

    @Test
    fun formatWhatsAppDigitsPreservaDdd55ESempreRetornaPrefixo55Valido() {
        PropCheck.forAll(
            name = "ExternalIntents.formatWhatsAppDigits (DDD 55 bug)",
            generator = { gen ->
                val ddd = if (gen.bool()) "55" else "${gen.int(11, 99)}"
                val local = gen.stringFrom("0123456789", 8, 9)
                val comDdi = gen.bool()
                Triple(comDdi, ddd, local)
            },
            edgeCases = listOf(
                Triple(false, "55", "999990000"),
                Triple(false, "55", "33334444"),
                Triple(true, "79", "999991111"),
            ),
            assertion = { (comDdi, ddd, local) ->
                val input = if (comDdi) "+55 ($ddd) $local" else "($ddd) $local"
                val digits = ExternalIntents.formatWhatsAppDigits(input)
                assertNotNull(digits)
                assertTrue("Deve começar com 55: $digits", digits!!.startsWith("55"))
                assertEquals("55$ddd$local", digits)
            },
        )
    }

    @Test
    fun authRepositoryLogoutNuncaEhRessuscitadoPorGetProfileEmVoo() = runTest {
        repeat(15) { idx ->
            val sessao = sessaoFixture("user-$idx")
            val sessions = InMemorySessionHolder(sessao)
            val motoStore = InMemoryActiveMotoStorage(motoFixture())
            val profileGate = CompletableDeferred<ApiResponse<UserProfileDto>>()
            val api = FakeRadarPecasApi().apply {
                onGetProfile = { profileGate.await() }
                onLogin = {
                    respostaOk(
                        LoginResponse(
                            token = sessao.accessToken,
                            refreshToken = sessao.refreshToken,
                            userId = sessao.userId,
                            nome = sessao.nome,
                            email = sessao.email,
                        ),
                    )
                }
            }
            val repo = AuthRepository(api, sessions, motoStore)
            val profileJob = launch { repo.getProfile() }
            testScheduler.runCurrent()

            // Logout ocorre enquanto getProfile() ainda está em voo
            repo.logout()
            profileGate.complete(
                respostaOk(
                    UserProfileDto(
                        id = sessao.userId,
                        nome = "Fantasma",
                        email = sessao.email,
                        tipoUsuario = sessao.tipoUsuario,
                        dataCadastro = "2026-12-01T00:00:00Z",
                    ),
                ),
            )
            profileJob.join()

            assertNull("Sessão não pode ressuscitar após logout (iter #$idx)", repo.session.value)
            assertNull("Store não pode ressuscitar após logout (iter #$idx)", sessions.getSession())
            assertNull("Moto ativa deve permanecer limpa após logout", motoStore.activeMoto.value)

            // Novo login após logout volta a funcionar normalmente
            val relogin = repo.login(LoginRequest(sessao.email, "Senha123"))
            assertNotNull(relogin)
            assertEquals(sessao.userId, repo.session.value?.userId)
        }
    }
}
