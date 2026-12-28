package com.rustyfin.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PoliticaImagemAcervoTest {
    @Test fun amostraLimitaCapaEImagemDeFundo() {
        assertEquals(1, PoliticaImagemAcervo.amostra(100, 150, 256))
        assertEquals(8, PoliticaImagemAcervo.amostra(2000, 1000, 256))
        assertEquals(4, PoliticaImagemAcervo.amostra(1000, 4000, 1600))
        assertEquals(2, PoliticaImagemAcervo.amostra(257, 200, 256))
    }

    @Test fun dimensoesInvalidasOuExcessivasSaoRecusadas() {
        assertNull(PoliticaImagemAcervo.amostra(-1, 120, 256))
        assertNull(PoliticaImagemAcervo.amostra(120, 0, 256))
        assertNull(PoliticaImagemAcervo.amostra(Int.MAX_VALUE, 120, 256))
        assertNull(PoliticaImagemAcervo.amostra(120, 120, 0))
    }

    @Test fun rotaEscapaId() {
        assertEquals("/admin/api/acervo/a%2Fb/arte/capa", PoliticaImagemAcervo.rota("a/b", "capa"))
        assertEquals("/admin/api/acervo/abc/arte/fundo", PoliticaImagemAcervo.rota("abc", "fundo"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejeitaTipoDesconhecido() {
        PoliticaImagemAcervo.rota("abc", "outro")
    }
}
