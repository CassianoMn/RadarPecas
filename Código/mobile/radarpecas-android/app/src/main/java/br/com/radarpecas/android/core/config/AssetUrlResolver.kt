package br.com.radarpecas.android.core.config

/**
 * Resolve caminhos de imagem vindos da API do RadarPeças:
 * - Caminhos relativos (ex.: "/seed/pastilha-freio.webp") são resolvidos contra o host da API
 *   (que expõe os assets estáticos sob "/seed/").
 * - URLs absolutas (http/https) e Data URIs (data:image/...) são preservados intactos.
 */
object AssetUrlResolver {
    fun resolve(rawUrl: String?, apiBaseUrl: String): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("data:image/", ignoreCase = true)
        ) {
            return trimmed
        }

        val origin = apiBaseUrl
            .trim()
            .removeSuffix("/")
            .removeSuffix("/api")
            .removeSuffix("/")

        val normalizedPath = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        return "$origin$normalizedPath"
    }
}
