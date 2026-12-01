package br.com.radarpecas.android.core.intent

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Abre conversões nativas do RadarPeças (WhatsApp para reserva física e Maps/Waze para rota).
 */
object ExternalIntents {

    fun openWhatsApp(context: Context, phone: String, message: String) {
        val digits = phone.filter(Char::isDigit).let { raw ->
            if (raw.startsWith("55")) raw else "55$raw"
        }
        val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openRoute(context: Context, latitude: Double, longitude: Double, label: String) {
        val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})")
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (geoIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(geoIntent)
        } else {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
