package com.rustyfin.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliticaAcervoTest {
    @Test fun paginasLimitadasMesmoComCatalogoVazioOuEnorme() {
        assertEquals(1, PoliticaAcervo.ultimaPagina(0, 20))
        assertEquals(1, PoliticaAcervo.ultimaPagina(20, 20))
        assertEquals(2, PoliticaAcervo.ultimaPagina(21, 20))
        assertEquals(100_000, PoliticaAcervo.ultimaPagina(Long.MAX_VALUE, 20))
    }

    @Test fun consultaEscapaBuscaEIdMantendoTamanhoLimitado() {
        val consulta = PoliticaAcervo.consulta(FiltroAcervo(" Série & filme ", "id+1", "capa", 2))
        assertEquals("busca=S%C3%A9rie+%26+filme&biblioteca=id%2B1&problema=capa&pagina=2&porPagina=20", consulta)
    }

    @Test fun limitaNumeroDePagina() {
        assertTrue(PoliticaAcervo.consulta(FiltroAcervo(pagina = 0)).contains("&pagina=1&"))
        assertTrue(PoliticaAcervo.consulta(FiltroAcervo(pagina = Int.MAX_VALUE)).contains("&pagina=100000&"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejeitaBuscaMuitoLonga() {
        PoliticaAcervo.consulta(FiltroAcervo(busca = "a".repeat(129)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejeitaProblemaDesconhecido() {
        PoliticaAcervo.consulta(FiltroAcervo(problema = "invalido"))
    }
}
