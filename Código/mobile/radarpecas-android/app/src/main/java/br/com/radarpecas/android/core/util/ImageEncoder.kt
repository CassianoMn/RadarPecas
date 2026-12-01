package br.com.radarpecas.android.core.util

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

object ImageEncoder {
    private const val MAX_SIDE_PX = 900
    private const val JPEG_QUALITY = 75

    suspend fun encode(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        encodeJpeg(bitmap)
    }

    suspend fun encode(uri: Uri, contentResolver: ContentResolver): String = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Não foi possível ler a imagem selecionada.")
        }

        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (maxSide / inSampleSize >= MAX_SIDE_PX * 2) {
                inSampleSize *= 2
            }
        }
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Não foi possível abrir a imagem selecionada.")
        try {
            encodeJpeg(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun encodeJpeg(bitmap: Bitmap): String {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        val resized = if (maxSide > MAX_SIDE_PX) {
            val scale = MAX_SIDE_PX.toDouble() / maxSide
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }

        try {
            val output = ByteArrayOutputStream()
            if (!resized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                throw IOException("Não foi possível comprimir a imagem selecionada.")
            }
            return "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        } finally {
            if (resized !== bitmap) resized.recycle()
        }
    }
}
