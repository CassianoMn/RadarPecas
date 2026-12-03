package br.com.radarpecas.android.core.config

/**
 * Resolve caminhos de imagem vindos da API do RadarPeças:
 * - Caminhos relativos (ex.: "/seed/pastilha-freio.webp") são resolvidos contra o host da API
 *   (que expõe os assets estáticos sob "/seed/").
 * - URLs absolutas (http/https) e Data URIs (data:image/...) são preservados intactos.
 * - Também fornece URI de fallback local (`file:///android_asset/seed/...`) caso o servidor
 *   retorne 404 ou esteja temporariamente sem os assets estáticos de seed publicados.
 */
object AssetUrlResolver {
    private val safeAssetName = Regex("^[a-zA-Z0-9._-]+$")

    fun resolve(rawUrl: String?, apiBaseUrl: String): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("data:image/", ignoreCase = true) ||
            trimmed.startsWith("file:///android_asset/", ignoreCase = true)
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

    /**
     * Se [rawUrl] apontar para um asset de seed (ex.: "/seed/filtro-oleo.webp"),
     * retorna o URI local empacotado no APK (`file:///android_asset/seed/filtro-oleo.webp`).
     */
    fun resolveBundledSeedAsset(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        val path = when {
            trimmed.startsWith("/seed/", ignoreCase = true) -> trimmed.substringAfter("/seed/")
            trimmed.startsWith("seed/", ignoreCase = true) -> trimmed.substringAfter("seed/")
            else -> return null
        }.substringBefore('?').substringBefore('#')

        if (path.isEmpty() || path == "." || path.contains("..") || !safeAssetName.matches(path)) {
            return null
        }
        return "file:///android_asset/seed/$path"
    }
}
