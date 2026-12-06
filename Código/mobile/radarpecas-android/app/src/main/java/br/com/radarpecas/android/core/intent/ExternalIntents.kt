package br.com.radarpecas.android.core.intent

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Abre conversões nativas do RadarPeças (WhatsApp para reserva física e Maps/Waze para rota).
 */
object ExternalIntents {

    fun hasPhoneNumber(phone: String?): Boolean =
        !phone.isNullOrBlank() && phone.count(Char::isDigit) >= 8

    internal fun formatWhatsAppDigits(phone: String): String? {
        val rawDigits = phone.filter(Char::isDigit)
        if (rawDigits.length < 8) return null
        return if (rawDigits.length >= 12 && rawDigits.startsWith("55")) rawDigits else "55$rawDigits"
    }

    fun openWhatsApp(context: Context, phone: String, message: String): Boolean {
        val digits = formatWhatsAppDigits(phone) ?: return false
        val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openRoute(context: Context, latitude: Double, longitude: Double, label: String): Boolean {
        val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})")
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (geoIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(geoIntent)
                true
            }.getOrDefault(false)
        }
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
        val webIntent = Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }
}
