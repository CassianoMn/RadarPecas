package br.com.radarpecas.android

import br.com.radarpecas.android.core.config.AssetUrlResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetUrlResolverTest {

    private val apiBase = "https://radarpecas.onrender.com/api/"

    @Test
    fun `resolve relative seed path against api host`() {
        assertEquals(
            "https://radarpecas.onrender.com/seed/filtro-oleo.webp",
            AssetUrlResolver.resolve("/seed/filtro-oleo.webp", apiBase),
        )
    }

    @Test
    fun `preserve absolute https and data urls`() {
        val httpsUrl = "https://images.unsplash.com/photo-123"
        val dataUrl = "data:image/jpeg;base64,abc123"
        assertEquals(httpsUrl, AssetUrlResolver.resolve(httpsUrl, apiBase))
        assertEquals(dataUrl, AssetUrlResolver.resolve(dataUrl, apiBase))
    }

    @Test
    fun `resolveBundledSeedAsset maps valid seed paths to android_asset uri`() {
        assertEquals(
            "file:///android_asset/seed/filtro-oleo.webp",
            AssetUrlResolver.resolveBundledSeedAsset("/seed/filtro-oleo.webp"),
        )
        assertEquals(
            "file:///android_asset/seed/honda-cg160-titan.webp",
            AssetUrlResolver.resolveBundledSeedAsset("seed/honda-cg160-titan.webp?v=1"),
        )
    }

    @Test
    fun `resolveBundledSeedAsset rejects external urls and path traversal`() {
        assertNull(AssetUrlResolver.resolveBundledSeedAsset("https://example.com/seed/x.webp"))
        assertNull(AssetUrlResolver.resolveBundledSeedAsset("/seed/../secret.txt"))
        assertNull(AssetUrlResolver.resolveBundledSeedAsset("/seed/sub/dir.webp"))
        assertNull(AssetUrlResolver.resolveBundledSeedAsset(""))
    }
}
