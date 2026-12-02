package br.com.radarpecas.android

import br.com.radarpecas.android.core.util.DEFAULT_HORARIOS_LOJA
import br.com.radarpecas.android.core.util.addDaysIsoUtc
import br.com.radarpecas.android.core.util.calcularDescontoPercentual
import br.com.radarpecas.android.core.util.calcularPrecoComDesconto
import br.com.radarpecas.android.core.util.epochMillisToIsoDate
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDecimalInput
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.core.util.isOfertaExpirandoEmBreve
import br.com.radarpecas.android.core.util.isoDateToEpochMillis
import br.com.radarpecas.android.core.util.limitesAnoMoto
import br.com.radarpecas.android.core.util.parseDecimalInput
import br.com.radarpecas.android.core.util.parseHorariosEditor
import br.com.radarpecas.android.core.util.parseHorariosFuncionamento
import br.com.radarpecas.android.core.util.serializeEspecificacoesJson
import br.com.radarpecas.android.core.util.serializeHorariosEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersTest {
    @Test
    fun formatCurrencyBrlUsesBrazilianSeparators() {
        val formatted = formatCurrencyBrl(1234.56).replace('\u00a0', ' ').replace('\u202f', ' ')
        assertEquals("R$ 1.234,56", formatted)
    }

    @Test
    fun formatDistanceKmSwitchesUnitsAtOneKilometer() {
        assertNull(formatDistanceKm(null))
        assertNull(formatDistanceKm(Double.NaN))
        assertEquals("450 m", formatDistanceKm(0.4504))
        assertEquals("1,0 km", formatDistanceKm(1.0))
        assertEquals("2,4 km", formatDistanceKm(2.43))
    }

    @Test
    fun formatIsoDateBrPreservesTheDateAndRejectsInvalidInput() {
        assertEquals("30/11/2026", formatIsoDateBr("2026-11-30"))
        assertEquals("30/11/2026", formatIsoDateBr("2026-11-30T15:20:00Z"))
        assertEquals("30/11/2026", formatIsoDateBr("2026-11-30T23:59:59.1234567-03:00"))
        assertEquals("", formatIsoDateBr("2026-02-29"))
        assertEquals("", formatIsoDateBr("2026-11-30T25:00:00Z"))
        assertEquals("", formatIsoDateBr("30/11/2026"))
        assertEquals("", formatIsoDateBr(null))
    }

    @Test
    fun limitesAnoMotoMatchesFrontendMarginsAndFallback() {
        assertEquals(1950 to 2028, limitesAnoMoto(null, null, 2026))
        assertEquals(1995 to 2025, limitesAnoMoto(2010, 2020, 2026))
        assertEquals(1950 to 2028, limitesAnoMoto(1955, 2027, 2026))
        assertEquals(1950 to 2028, limitesAnoMoto(2050, null, 2026))
    }

    @Test
    fun parseHorariosFuncionamentoSupportsObjectAndPanelArray() {
        assertEquals(
            listOf("Segunda" to "08:00 - 18:00", "Sábado" to "08:00 - 12:00"),
            parseHorariosFuncionamento("""{"segunda":"08:00 - 18:00","sabado":"08:00 - 12:00","domingo":null}"""),
        )
        assertEquals(
            listOf("Terça" to "08:00 - 18:00", "Domingo" to "Fechado"),
            parseHorariosFuncionamento(
                """[{"dia":"Terça","abre":"08:00","fecha":"18:00"},{"dia":"Domingo","fechado":true}]""",
            ),
        )
    }

    @Test
    fun parseHorariosFuncionamentoSupportsFreeTextAndHandlesInvalidJson() {
        val text = "Resumo: Segunda a Sexta: 08:00 às 17:30 | Sábado: 08:00 às 12:00"
        val expected = listOf("Segunda a Sexta" to "08:00 às 17:30", "Sábado" to "08:00 às 12:00")
        assertEquals(expected, parseHorariosFuncionamento(text))
        assertEquals(expected, parseHorariosFuncionamento("""{"resumo":"$text"}"""))
        assertEquals(listOf("" to "08:00 - 18:00"), parseHorariosFuncionamento("08:00 - 18:00"))
        assertEquals(listOf("" to "Fechado"), parseHorariosFuncionamento("Fechado"))
        assertEquals(listOf("" to "{inválido"), parseHorariosFuncionamento("{inválido"))
        assertEquals(emptyList<Pair<String, String>>(), parseHorariosFuncionamento(null))
    }

    @Test
    fun parseAndSerializeHorariosEditorRoundTrip() {
        val json = serializeHorariosEditor(DEFAULT_HORARIOS_LOJA)
        assertTrue(json.contains("\"fechado\":false"))
        assertTrue(json.contains("\"fechado\":true"))
        assertEquals(DEFAULT_HORARIOS_LOJA, parseHorariosEditor(json))

        val displayItems = parseHorariosFuncionamento(json)
        assertEquals(7, displayItems.size)
        assertEquals("Segunda" to "08:00 - 18:00", displayItems[0])
        assertEquals("Domingo" to "Fechado", displayItems[6])

        val fromLegado = parseHorariosEditor("""{"seg_sex":"08:30 - 17:30","sab":"08:00 - 12:00","dom":"Fechado"}""")
        assertEquals("08:30", fromLegado[0].abre)
        assertEquals("17:30", fromLegado[4].fecha)
        assertEquals("12:00", fromLegado[5].fecha)
        assertTrue(fromLegado[6].fechado)

        val fromText = parseHorariosEditor("Segunda a Sexta: 07:30 às 18:00 | Sábado: 08:00 às 12:00 | Domingo: Fechado")
        assertEquals("07:30", fromText[0].abre)
        assertTrue(fromText[6].fechado)
    }

    @Test
    fun decimalPromoAndUtcDateHelpersBehaveConsistently() {
        assertEquals(65.90, requireNotNull(parseDecimalInput("65,90")), 0.001)
        assertEquals(1250.50, requireNotNull(parseDecimalInput("1.250,50")), 0.001)
        assertEquals(65.90, requireNotNull(parseDecimalInput("65.90")), 0.001)
        assertNull(parseDecimalInput("abc"))
        assertEquals("65,90", formatDecimalInput(65.9))

        assertEquals(20, calcularDescontoPercentual(100.0, 80.0))
        assertEquals(0, calcularDescontoPercentual(100.0, 100.0))
        assertEquals(79.92, calcularPrecoComDesconto(99.90, 20), 0.001)

        val millis = requireNotNull(isoDateToEpochMillis("2026-12-01"))
        assertEquals("2026-12-01", epochMillisToIsoDate(millis))
        assertEquals("2026-12-08", addDaysIsoUtc(7, "2026-12-01"))

        assertTrue(isOfertaExpirandoEmBreve("2026-12-01", hojeIso = "2026-12-01"))
        assertTrue(isOfertaExpirandoEmBreve("2026-12-04", hojeIso = "2026-12-01"))
        assertFalse(isOfertaExpirandoEmBreve("2026-12-05", hojeIso = "2026-12-01"))
        assertFalse(isOfertaExpirandoEmBreve("2026-11-30", hojeIso = "2026-12-01"))
        assertFalse(isOfertaExpirandoEmBreve(null, hojeIso = "2026-12-01"))
    }

    @Test
    fun serializeEspecificacoesJsonHandlesBlankJsonKeyValueAndPlainText() {
        assertNull(serializeEspecificacoesJson(null))
        assertNull(serializeEspecificacoesJson("   "))
        assertEquals(
            """{"Viscosidade":"10W-30","API":"SL"}""",
            serializeEspecificacoesJson("Viscosidade: 10W-30\nAPI: SL"),
        )
        assertEquals(
            """{"detalhes":"10W-30 Semissintetico 1L"}""",
            serializeEspecificacoesJson("10W-30 Semissintetico 1L"),
        )
        assertEquals(
            """{"tipo":"Sintético","volume":"1L"}""",
            serializeEspecificacoesJson("""{"tipo": "Sintético", "volume": "1L"}"""),
        )
    }
}
