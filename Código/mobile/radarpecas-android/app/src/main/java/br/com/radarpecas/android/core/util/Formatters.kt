package br.com.radarpecas.android.core.util

import br.com.radarpecas.android.core.network.NetworkModule
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.text.NumberFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val ptBr = Locale.forLanguageTag("pt-BR")
private val utc = TimeZone.getTimeZone("UTC")
private val brlCurrencyFormatter = ThreadLocal.withInitial { NumberFormat.getCurrencyInstance(ptBr) }
private val oneDecimalFormatter = ThreadLocal.withInitial {
    NumberFormat.getNumberInstance(ptBr).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
}
private val isoDateParser = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
        timeZone = utc
    }
}
private val brDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("dd/MM/yyyy", ptBr).apply {
        timeZone = utc
    }
}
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

fun formatCurrencyBrl(value: Double): String = brlCurrencyFormatter.get()!!.format(value)

fun formatDistanceKm(km: Double?): String? {
    if (km == null || !km.isFinite() || km < 0) return null
    if (km < 1.0) return "${(km * 1_000).roundToInt()} m"
    return "${oneDecimalFormatter.get()!!.format(km)} km"
}

fun formatIsoDateBr(isoDate: String?): String {
    val datePart = isoDate?.trim()?.let(isoDatePattern::matchEntire)?.groupValues?.get(1) ?: return ""
    val date = try {
        isoDateParser.get()!!.parse(datePart)
    } catch (_: ParseException) {
        null
    } ?: return ""
    return brDateFormatter.get()!!.format(date)
}

fun limitesAnoMoto(
    anoInicio: Int?,
    anoFim: Int?,
    currentUtcYear: Int = Calendar.getInstance(utc, Locale.ROOT).get(Calendar.YEAR),
): Pair<Int, Int> {
    val globalMin = 1950
    val globalMax = maxOf(globalMin, currentUtcYear + 2)
    val min = anoInicio?.let { maxOf(globalMin, it - 15) } ?: globalMin
    val max = anoFim?.let { minOf(globalMax, it + 5) }?.coerceAtLeast(globalMin) ?: globalMax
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

@Serializable
data class HorarioDia(
    val dia: String,
    val abre: String,
    val fecha: String,
    val fechado: Boolean,
)

val DEFAULT_HORARIOS_LOJA: List<HorarioDia> = listOf(
    HorarioDia(dia = "Segunda", abre = "08:00", fecha = "18:00", fechado = false),
    HorarioDia(dia = "Terça", abre = "08:00", fecha = "18:00", fechado = false),
    HorarioDia(dia = "Quarta", abre = "08:00", fecha = "18:00", fechado = false),
    HorarioDia(dia = "Quinta", abre = "08:00", fecha = "18:00", fechado = false),
    HorarioDia(dia = "Sexta", abre = "08:00", fecha = "18:00", fechado = false),
    HorarioDia(dia = "Sábado", abre = "08:00", fecha = "13:00", fechado = false),
    HorarioDia(dia = "Domingo", abre = "00:00", fecha = "00:00", fechado = true),
)

private val horarioIntervaloSeparator = Regex("""\s*(?:-|–|às|as)\s*""", RegexOption.IGNORE_CASE)
private val horaFormatoRegex = Regex("""([01]\d|2[0-3]):[0-5]\d""")

fun parseHorariosEditor(rawJson: String?): List<HorarioDia> {
    val text = rawJson?.trim().orEmpty()
    if (text.isEmpty()) return DEFAULT_HORARIOS_LOJA

    val parsed = if (text.first() in charArrayOf('{', '[', '"')) {
        try {
            NetworkModule.json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            null
        }
    } else {
        null
    }

    if (parsed is JsonArray) {
        val entries = parsed.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val dia = (obj["dia"] as? JsonPrimitive).scheduleText()
                ?: (obj["label"] as? JsonPrimitive).scheduleText()
                ?: return@mapNotNull null
            val abre = (obj["abre"] as? JsonPrimitive).scheduleText()
            val fecha = (obj["fecha"] as? JsonPrimitive).scheduleText()
            val fechado = (obj["fechado"] as? JsonPrimitive)?.booleanOrNull
                ?: (obj["closed"] as? JsonPrimitive)?.booleanOrNull
                ?: false
            dia to Triple(abre, fecha, fechado)
        }
        if (entries.isNotEmpty()) {
            return DEFAULT_HORARIOS_LOJA.map { def ->
                val found = entries.firstOrNull { (dia, _) ->
                    normalizarDiaChave(dia) == normalizarDiaChave(def.dia)
                }?.second
                if (found != null) {
                    val (abre, fecha, fechado) = found
                    def.copy(
                        abre = abre?.takeIf(horaFormatoRegex::matches) ?: def.abre,
                        fecha = fecha?.takeIf(horaFormatoRegex::matches) ?: def.fecha,
                        fechado = fechado,
                    )
                } else {
                    def
                }
            }
        }
    }

    if (parsed is JsonObject) {
        val porChave = parsed.entries.associate { (k, v) ->
            normalizarDiaChave(k) to (v as? JsonPrimitive).scheduleText()
        }
        val resumo = summaryKeys.firstNotNullOfOrNull { porChave[it] }
        if (!resumo.isNullOrBlank() && porChave.size == 1) {
            return parseHorariosEditorFromItems(parseScheduleText(resumo))
        }
        val segSabRaw = porChave["seg_sab"] ?: porChave["seg_a_sab"]
        val segSexRaw = porChave["seg_sex"] ?: porChave["seg_a_sex"] ?: segSabRaw
        val sabRaw = porChave["sab"] ?: porChave["sabado"] ?: segSabRaw
        val domRaw = porChave["dom"] ?: porChave["domingo"]

        val temIndividuais = listOf("seg", "segunda", "ter", "terca", "qua", "quarta", "qui", "quinta", "sex", "sexta")
            .any { it in porChave }

        if (temIndividuais || segSexRaw != null || sabRaw != null || domRaw != null) {
            return DEFAULT_HORARIOS_LOJA.map { def ->
                val rawDia = when (normalizarDiaChave(def.dia)) {
                    "segunda" -> porChave["segunda"] ?: porChave["seg"] ?: segSexRaw
                    "terca" -> porChave["terca"] ?: porChave["ter"] ?: segSexRaw
                    "quarta" -> porChave["quarta"] ?: porChave["qua"] ?: segSexRaw
                    "quinta" -> porChave["quinta"] ?: porChave["qui"] ?: segSexRaw
                    "sexta" -> porChave["sexta"] ?: porChave["sex"] ?: segSexRaw
                    "sabado" -> sabRaw
                    "domingo" -> domRaw
                    else -> null
                }
                if (rawDia == null && normalizarDiaChave(def.dia) == "domingo") {
                    def.copy(fechado = true)
                } else if (rawDia != null) {
                    extrairHorarioDia(def, rawDia)
                } else {
                    def
                }
            }
        }
    }

    val freeItems = when (parsed) {
        is JsonPrimitive -> parseScheduleText(parsed.scheduleText().orEmpty())
        else -> parseScheduleText(text)
    }
    return parseHorariosEditorFromItems(freeItems)
}

private fun parseHorariosEditorFromItems(items: List<Pair<String, String>>): List<HorarioDia> {
    if (items.isEmpty()) return DEFAULT_HORARIOS_LOJA
    val mapa = items.associate { (label, valor) -> normalizarDiaChave(label) to valor }
    val segSab = mapa["segunda_a_sabado"] ?: mapa["seg_a_sab"] ?: mapa["seg_sab"]
    val segSex = mapa["segunda_a_sexta"] ?: mapa["seg_a_sex"] ?: mapa["seg_sex"] ?: segSab
    val sab = mapa["sabado"] ?: mapa["sab"] ?: segSab
    val dom = mapa["domingo"] ?: mapa["dom"]
    val temAlgum = segSex != null || sab != null || dom != null ||
        listOf("segunda", "terca", "quarta", "quinta", "sexta").any { it in mapa }
    if (!temAlgum) return DEFAULT_HORARIOS_LOJA

    return DEFAULT_HORARIOS_LOJA.map { def ->
        val key = normalizarDiaChave(def.dia)
        val raw = when (key) {
            "segunda", "terca", "quarta", "quinta", "sexta" -> mapa[key] ?: segSex
            "sabado" -> sab
            "domingo" -> dom
            else -> null
        }
        if (raw != null) extrairHorarioDia(def, raw) else def
    }
}

private fun extrairHorarioDia(default: HorarioDia, valor: String): HorarioDia {
    val clean = valor.trim()
    if (clean.contains("fechado", ignoreCase = true)) {
        return default.copy(fechado = true)
    }
    val parts = clean.split(horarioIntervaloSeparator).map { it.trim() }.filter(String::isNotBlank)
    val horarios = parts.mapNotNull { part -> horaFormatoRegex.find(part)?.value }
    return if (horarios.size >= 2) {
        default.copy(abre = horarios[0], fecha = horarios[1], fechado = false)
    } else {
        default
    }
}

private fun normalizarDiaChave(dia: String): String = dia.trim()
    .lowercase(ptBr)
    .replace('á', 'a')
    .replace('à', 'a')
    .replace('ã', 'a')
    .replace('ç', 'c')
    .replace('é', 'e')
    .replace('ê', 'e')
    .replace('í', 'i')
    .replace('ó', 'o')
    .replace('ô', 'o')
    .replace('ú', 'u')
    .replace('-', '_')
    .replace(' ', '_')

fun serializeHorariosEditor(horarios: List<HorarioDia>): String =
    NetworkModule.json.encodeToString(ListSerializer(HorarioDia.serializer()), horarios)

fun parseDecimalInput(raw: String): Double? {
    val cleaned = raw.trim()
        .replace("R$", "", ignoreCase = true)
        .replace("\u00A0", "")
        .replace("\u202F", "")
        .replace(" ", "")
    if (cleaned.isEmpty()) return null

    val hasComma = ',' in cleaned
    val hasDot = '.' in cleaned
    val normalized = when {
        hasComma && hasDot -> {
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned.replace(".", "").replace(',', '.')
            } else {
                cleaned.replace(",", "")
            }
        }
        hasComma -> cleaned.replace(',', '.')
        else -> cleaned
    }
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun formatDecimalInput(value: Double): String {
    if (!value.isFinite()) return ""
    return String.format(ptBr, "%.2f", value)
}

fun todayIsoUtc(nowMillis: Long = System.currentTimeMillis()): String =
    isoDateParser.get()!!.format(Date(nowMillis))

fun addDaysIsoUtc(days: Int, baseIso: String? = null): String {
    val cal = Calendar.getInstance(utc, Locale.ROOT)
    val baseMillis = isoDateToEpochMillis(baseIso)
    if (baseMillis != null) {
        cal.timeInMillis = baseMillis
    } else {
        cal.timeInMillis = isoDateToEpochMillis(todayIsoUtc()) ?: System.currentTimeMillis()
    }
    cal.add(Calendar.DAY_OF_YEAR, days)
    return epochMillisToIsoDate(cal.timeInMillis)
}

fun epochMillisToIsoDate(millis: Long): String =
    isoDateParser.get()!!.format(Date(millis))

fun isoDateToEpochMillis(isoDate: String?): Long? {
    val datePart = isoDate?.trim()?.let(isoDatePattern::matchEntire)?.groupValues?.get(1) ?: return null
    return try {
        isoDateParser.get()!!.parse(datePart)?.time
    } catch (_: ParseException) {
        null
    }
}

fun isPromocaoExpirada(
    dataFimPromocao: String?,
    hojeIso: String = todayIsoUtc(),
): Boolean {
    val fimMillis = isoDateToEpochMillis(dataFimPromocao) ?: return false
    val hojeMillis = isoDateToEpochMillis(hojeIso) ?: return false
    return fimMillis < hojeMillis
}

fun isOfertaExpirandoEmBreve(
    dataFimPromocao: String?,
    hojeIso: String = todayIsoUtc(),
    maxDias: Int = 3,
): Boolean {
    val fimMillis = isoDateToEpochMillis(dataFimPromocao) ?: return false
    val hojeMillis = isoDateToEpochMillis(hojeIso) ?: return false
    val diffDays = (fimMillis - hojeMillis) / 86_400_000L
    return diffDays in 0L..maxDias.toLong()
}

fun calcularDescontoPercentual(precoVenda: Double, precoPromocional: Double): Int {
    if (!precoVenda.isFinite() || !precoPromocional.isFinite()) return 0
    if (precoVenda <= 0.0 || precoPromocional <= 0.0 || precoPromocional >= precoVenda) return 0
    return (((precoVenda - precoPromocional) / precoVenda) * 100.0).roundToInt().coerceIn(1, 99)
}

fun calcularPrecoComDesconto(precoVenda: Double, descontoPct: Int): Double {
    if (!precoVenda.isFinite() || precoVenda <= 0.0 || descontoPct !in 1..99) return 0.0
    val raw = precoVenda * (1.0 - descontoPct / 100.0)
    return (raw * 100.0).roundToLong() / 100.0
}

/**
 * Garante um JSON objeto válido para `pecas.especificacoes` (coluna `JSONB` no PostgreSQL):
 * - vazio/branco -> `null`
 * - JSON objeto válido -> preservado
 * - linhas `chave: valor` -> `{ "chave": "valor", ... }`
 * - texto livre -> `{ "detalhes": "<texto>" }`
 */
fun serializeEspecificacoesJson(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf(String::isNotBlank) ?: return null

    if (trimmed.startsWith("{")) {
        runCatching {
            val parsed = NetworkModule.json.parseToJsonElement(trimmed)
            if (parsed is JsonObject) {
                return NetworkModule.json.encodeToString(JsonObject.serializer(), parsed)
            }
        }
        return NetworkModule.json.encodeToString(
            JsonObject.serializer(),
            JsonObject(mapOf("detalhes" to JsonPrimitive(trimmed))),
        )
    }

    val lines = trimmed.lines().map(String::trim).filter(String::isNotBlank)
    val pairs = lines.mapNotNull { line ->
        val idx = line.indexOf(':')
        if (idx <= 0 || idx >= line.lastIndex) return@mapNotNull null
        val key = line.substring(0, idx).trim()
        val value = line.substring(idx + 1).trim()
        if (key.isBlank() || value.isBlank()) null else key to value
    }

    val jsonObject = if (pairs.size == lines.size && pairs.isNotEmpty()) {
        JsonObject(pairs.associate { (k, v) -> k to JsonPrimitive(v) })
    } else {
        JsonObject(mapOf("detalhes" to JsonPrimitive(trimmed)))
    }
    return NetworkModule.json.encodeToString(JsonObject.serializer(), jsonObject)
}
