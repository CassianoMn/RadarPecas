package br.com.radarpecas.android

import br.com.radarpecas.android.core.config.AssetUrlResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetUrlResolverTest {

    private val prodApi = "https://radarpecas.onrender.com/api/"

    @Test
    fun resolveRelativeSeedPathAgainstApiOrigin() {
        val resolved = AssetUrlResolver.resolve("/seed/pastilha-freio.webp", prodApi)
        assertEquals("https://radarpecas.onrender.com/seed/pastilha-freio.webp", resolved)
    }

    @Test
    fun preserveAbsoluteHttpsAndDataUri() {
        val https = "https://cdn.exemplo.com/foto.webp"
        val dataUri = "data:image/webp;base64,UklGRh4AAABXRUJQ"

        assertEquals(https, AssetUrlResolver.resolve(https, prodApi))
        assertEquals(dataUri, AssetUrlResolver.resolve(dataUri, prodApi))
    }

    @Test
    fun returnNullForBlankValues() {
        assertNull(AssetUrlResolver.resolve(null, prodApi))
        assertNull(AssetUrlResolver.resolve("   ", prodApi))
    }
}
