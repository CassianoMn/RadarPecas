package br.com.radarpecas.android

import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.core.util.limitesAnoMoto
import br.com.radarpecas.android.core.util.parseHorariosFuncionamento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
