package br.com.radarpecas.android

import br.com.radarpecas.android.ui.navigation.AppRoutes
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingNavigationTest {

    @Test
    fun primeiroAcessoSemSessaoAbreTelaDeBoasVindas() {
        assertEquals(
            AppRoutes.WELCOME,
            AppRoutes.resolveStartDestination(hasSeenWelcome = false, isAuthenticated = false),
        )
    }

    @Test
    fun aposVerBoasVindasAbreMapaDireto() {
        assertEquals(
            AppRoutes.MAPA,
            AppRoutes.resolveStartDestination(hasSeenWelcome = true, isAuthenticated = false),
        )
    }

    @Test
    fun usuarioJaAutenticadoAbreMapaMesmoSemFlagDeOnboarding() {
        assertEquals(
            AppRoutes.MAPA,
            AppRoutes.resolveStartDestination(hasSeenWelcome = false, isAuthenticated = true),
        )
    }

    @Test
    fun lojistaAutenticadoAbrePainelLojistaDireto() {
        assertEquals(
            AppRoutes.LOJISTA,
            AppRoutes.resolveStartDestination(hasSeenWelcome = true, isAuthenticated = true, isLojista = true),
        )
        assertEquals(
            AppRoutes.LOJISTA,
            AppRoutes.resolveStartDestination(hasSeenWelcome = false, isAuthenticated = true, isLojista = true),
        )
    }
}
