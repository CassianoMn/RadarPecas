package br.com.radarpecas.android.core.util

import br.com.radarpecas.android.core.network.NetworkModule
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.text.NumberFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val ptBr = Locale.forLanguageTag("pt-BR")
private val utc = TimeZone.getTimeZone("UTC")
private val isoDatePattern = Regex(
    """(\d{4}-\d{2}-\d{2})(?:T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d+)?)?(?:Z|[+-](?:[01]\d|2[0-3]):[0-5]\d)?)?""",
)
private val summaryPrefix = Regex("""^resumo\s*:\s*""", RegexOption.IGNORE_CASE)
private val scheduleSeparator = Regex("[|\r\n]+")
private val scheduleLabel = Regex("""^([^:]*\p{L}[^:]*):\s*(.+)$""")
private val summaryKeys = setOf("resumo", "descricao", "descrição", "texto", "geral", "horario", "horarios")
private val dayLabels = mapOf(
    "seg_sex" to "Seg a Sex",
    "seg_a_sex" to "Seg a Sex",
    "seg_sab" to "Seg a Sáb",
    "seg_a_sab" to "Seg a Sáb",
    "seg" to "Segunda",
    "ter" to "Terça",
    "terca" to "Terça",
    "qua" to "Quarta",
    "qui" to "Quinta",
    "sex" to "Sexta",
    "sab" to "Sáb",
    "sabado" to "Sábado",
    "dom" to "Dom",
)

fun formatCurrencyBrl(value: Double): String = NumberFormat.getCurrencyInstance(ptBr).format(value)

fun formatDistanceKm(km: Double?): String? {
    if (km == null || !km.isFinite() || km < 0) return null
    if (km < 1.0) return "${(km * 1_000).roundToInt()} m"

    val number = NumberFormat.getNumberInstance(ptBr).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return "${number.format(km)} km"
}

fun formatIsoDateBr(isoDate: String?): String {
    val datePart = isoDate?.trim()?.let(isoDatePattern::matchEntire)?.groupValues?.get(1) ?: return ""
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
        timeZone = utc
    }
    val date = try {
        parser.parse(datePart)
    } catch (_: ParseException) {
        null
    } ?: return ""
    return SimpleDateFormat("dd/MM/yyyy", ptBr).apply { timeZone = utc }.format(date)
}

fun limitesAnoMoto(
    anoInicio: Int?,
    anoFim: Int?,
    currentUtcYear: Int = Calendar.getInstance(utc, Locale.ROOT).get(Calendar.YEAR),
): Pair<Int, Int> {
    val globalMin = 1950
    val globalMax = currentUtcYear + 2
    val min = anoInicio?.let { maxOf(globalMin, it - 15) } ?: globalMin
    val max = anoFim?.let { minOf(globalMax, it + 5) } ?: globalMax
    return (if (min <= max) min else globalMin) to max
}

fun parseHorariosFuncionamento(rawJson: String?): List<Pair<String, String>> {
    val text = rawJson?.trim().orEmpty()
    if (text.isEmpty()) return emptyList()

    if (text.first() !in charArrayOf('{', '[', '"')) return parseScheduleText(text)

    val parsed = try {
        NetworkModule.json.parseToJsonElement(text)
    } catch (_: SerializationException) {
        null
    }

    return when (parsed) {
        is JsonObject -> parsed.entries.flatMap { (key, element) ->
            val value = (element as? JsonPrimitive).scheduleText() ?: return@flatMap emptyList()
            if (key.trim().lowercase(ptBr) in summaryKeys) {
                parseScheduleText(value)
            } else {
                listOf(dayLabel(key) to value)
            }
        }
        is JsonArray -> parsed.mapNotNull { (it as? JsonObject)?.toScheduleItem() }
        is JsonPrimitive -> parseScheduleText(parsed.scheduleText().orEmpty())
        null -> parseScheduleText(text)
    }
}

private fun JsonObject.toScheduleItem(): Pair<String, String> {
    fun value(key: String) = (get(key) as? JsonPrimitive).scheduleText()
    fun isClosed(key: String) = (get(key) as? JsonPrimitive)?.booleanOrNull == true

    val label = value("dia") ?: value("label") ?: value("day") ?: ""
    val opens = value("abre")
    val closes = value("fecha")
    val hours = when {
        isClosed("fechado") || isClosed("closed") -> "Fechado"
        opens != null && closes != null -> "$opens - $closes"
        else -> value("valor") ?: value("horario") ?: "Fechado"
    }
    return dayLabel(label) to hours
}

private fun JsonPrimitive?.scheduleText(): String? =
    this?.takeIf { it.isString }?.content?.trim()?.replaceFirst(summaryPrefix, "")?.takeIf(String::isNotBlank)

private fun dayLabel(value: String): String {
    val normalized = value.trim().lowercase(ptBr).replace('-', '_')
    return dayLabels[normalized] ?: normalized.replace('_', ' ').replaceFirstChar { it.titlecase(ptBr) }
}

private fun parseScheduleText(text: String): List<Pair<String, String>> =
    text.replaceFirst(summaryPrefix, "").split(scheduleSeparator).mapNotNull { part ->
        val clean = part.trim().takeIf(String::isNotBlank) ?: return@mapNotNull null
        val label = scheduleLabel.matchEntire(clean)
        if (label == null) "" to clean else label.groupValues[1].trim() to label.groupValues[2].trim()
    }

fun buildWhatsAppOfertaMessage(
    nomePeca: String,
    nomeLoja: String,
    precoEfetivo: Double,
    motoDescricao: String? = null,
): String = buildString {
    append("Olá! Vi a oferta de $nomePeca na loja $nomeLoja por ${formatCurrencyBrl(precoEfetivo)} no RadarPeças.")
    append(" A peça está disponível?")
    if (!motoDescricao.isNullOrBlank()) {
        append(" Ela é compatível com minha ${motoDescricao.trim()}?")
    }
}
