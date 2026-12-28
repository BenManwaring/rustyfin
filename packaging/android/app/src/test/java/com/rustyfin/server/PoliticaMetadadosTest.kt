package com.rustyfin.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliticaMetadadosTest {
    private val base = ConfigMetadados(true, "abcd…1234", "pt-BR", true, "efgh…5678", "teste", true)

    @Test fun tmdbNaoSobrescreveChaveQuandoEmBranco() {
        assertTrue(PoliticaMetadados.tmdb(base, "pt-BR", "").isEmpty())
        assertEquals(mapOf("tmdbLanguage" to "en-US"), PoliticaMetadados.tmdb(base, "en-US", " "))
        assertEquals(mapOf("tmdbApiKey" to "nova"), PoliticaMetadados.tmdb(base, "pt-BR", " nova "))
    }

    @Test fun opensubtitlesMantemSegredosEAtualizaApenasCamposAlterados() {
        assertTrue(PoliticaMetadados.opensubtitles(base, "teste", "", "").isEmpty())
        assertEquals(mapOf("opensubtitlesUsername" to ""),
            PoliticaMetadados.opensubtitles(base, "", "", ""))
        assertEquals(mapOf("opensubtitlesPassword" to " senha "),
            PoliticaMetadados.opensubtitles(base, "teste", "", " senha "))
    }

    @Test fun apagarCredenciaisExigePayloadExplicito() {
        assertEquals(mapOf("tmdbApiKey" to ""), PoliticaMetadados.remover(IntegracaoMetadados.TMDB))
        assertEquals(mapOf("opensubtitlesApiKey" to "", "opensubtitlesUsername" to "",
            "opensubtitlesPassword" to ""), PoliticaMetadados.remover(IntegracaoMetadados.OPENSUBTITLES))
    }

    @Test fun idiomaSegueContratoDoServidor() {
        for (ok in listOf("", "pt-BR", "en-US", "zh-Hant-TW")) assertTrue(PoliticaMetadados.idiomaValido(ok))
        for (invalido in listOf("pt_BR", " português", "ABCDEFGHIJK", "pt BR"))
            assertFalse(PoliticaMetadados.idiomaValido(invalido))
    }

    @Test fun conflitosSaoLimitadosAIntegracaoEditada() {
        assertFalse(PoliticaMetadados.mesmaIntegracao(base, base.copy(idioma = "en-US"), IntegracaoMetadados.TMDB))
        assertTrue(PoliticaMetadados.mesmaIntegracao(base, base.copy(osUsuario = "outro"), IntegracaoMetadados.TMDB))
        assertFalse(PoliticaMetadados.mesmaIntegracao(base, base.copy(osSenhaDefinida = false),
            IntegracaoMetadados.OPENSUBTITLES))
        assertTrue(PoliticaMetadados.mesmaIntegracao(base, base.copy(idioma = "en-US"),
            IntegracaoMetadados.OPENSUBTITLES))
    }
}
