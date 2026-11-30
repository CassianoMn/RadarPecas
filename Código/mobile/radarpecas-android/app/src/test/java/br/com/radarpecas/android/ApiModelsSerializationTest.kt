package br.com.radarpecas.android

import br.com.radarpecas.android.core.network.ApiResponse
import br.com.radarpecas.android.core.network.LoginResponse
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.OfertaBuscaItemDto
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiModelsSerializationTest {

    @Test
    fun deserializeLoginResponseWithRefreshToken() {
        val raw = """
            {
              "success": true,
              "message": "Login realizado com sucesso.",
              "data": {
                "token": "eyJ.access.sig",
                "refreshToken": "eyJ.refresh.sig",
                "expiresAtUtc": "2026-12-01T20:00:00Z",
                "refreshExpiresAtUtc": "2026-12-30T20:00:00Z",
                "userId": "11111111-1111-1111-1111-111111111111",
                "nome": "Lucas Oliveira",
                "email": "motociclista@radarpecas.com.br",
                "tipoUsuario": "MOTOCICLISTA"
              }
            }
        """.trimIndent()

        val parsed = NetworkModule.json.decodeFromString(
            ApiResponse.serializer(LoginResponse.serializer()),
            raw,
        )

        assertTrue(parsed.success)
        assertEquals("eyJ.access.sig", parsed.data?.token)
        assertEquals("eyJ.refresh.sig", parsed.data?.refreshToken)
        assertEquals("MOTOCICLISTA", parsed.data?.tipoUsuario)
    }

    @Test
    fun deserializeOfertaBuscaIgnoringUnknownKeys() {
        val raw = """
            [
              {
                "estoqueId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                "pecaId": 42,
                "nomePeca": "Pastilha de Freio Dianteira",
                "categoria": "Freios",
                "fotoPecaUrl": "/seed/pastilha-freio.webp",
                "lojaId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                "nomeLoja": "Itabaiana Motos Honda",
                "precoVenda": 65.90,
                "precoEfetivo": 54.90,
                "promocaoAtiva": true,
                "quantidadeEstoque": 12,
                "compativel": true,
                "campoFuturoIgnorado": "ok"
              }
            ]
        """.trimIndent()

        val items = NetworkModule.json.decodeFromString(
            ListSerializer(OfertaBuscaItemDto.serializer()),
            raw,
        )

        assertEquals(1, items.size)
        assertEquals(54.90, items[0].precoEfetivo, 0.001)
        assertTrue(items[0].promocaoAtiva)
    }
}
