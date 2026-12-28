package com.rustyfin.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliticaRecuperacaoTest {
    @Test
    fun recuperaApenasAposTresFalhasConsecutivas() {
        val politica = PoliticaRecuperacao()
        politica.pronto(0)
        assertFalse(politica.registrarPing(false, 30_000))
        assertFalse(politica.registrarPing(false, 60_000))
        assertTrue(politica.registrarPing(false, 90_000))
    }

    @Test
    fun respostaBemSucedidaZeraSequenciaDeFalhas() {
        val politica = PoliticaRecuperacao()
        assertFalse(politica.registrarPing(false, 30_000))
        assertFalse(politica.registrarPing(false, 60_000))
        assertFalse(politica.registrarPing(true, 90_000))
        assertEquals(0, politica.falhasConsecutivas)
        assertFalse(politica.registrarPing(false, 120_000))
    }

    @Test
    fun backoffExponencialTemLimite() {
        val politica = PoliticaRecuperacao()
        assertEquals(5_000L, politica.proximoAtrasoMs() ?: -1L)
        assertEquals(10_000L, politica.proximoAtrasoMs() ?: -1L)
        assertEquals(20_000L, politica.proximoAtrasoMs() ?: -1L)
        assertNull(politica.proximoAtrasoMs())
        assertEquals(3, politica.tentativasUsadas)
    }

    @Test
    fun novaPartidaAutomaticaNaoReiniciaOrcamento() {
        val politica = PoliticaRecuperacao()
        politica.proximoAtrasoMs()
        politica.pronto(0)
        politica.registrarPing(true, 30_000)
        assertEquals(1, politica.tentativasUsadas)
        assertEquals(10_000L, politica.proximoAtrasoMs() ?: -1L)
    }

    @Test
    fun periodoEstavelRepoeOrcamento() {
        val politica = PoliticaRecuperacao()
        repeat(3) { politica.proximoAtrasoMs() }
        politica.pronto(0)
        politica.registrarPing(true, PoliticaRecuperacao.ESTABILIDADE_MS - 1)
        assertEquals(3, politica.tentativasUsadas)
        politica.registrarPing(true, PoliticaRecuperacao.ESTABILIDADE_MS)
        assertEquals(0, politica.tentativasUsadas)
        assertEquals(5_000L, politica.proximoAtrasoMs() ?: -1L)
    }

    @Test
    fun falhaIntermediariaAtrasaReposicaoDoOrcamento() {
        val politica = PoliticaRecuperacao()
        politica.proximoAtrasoMs()
        politica.pronto(0)
        politica.registrarPing(false, 240_000)
        politica.registrarPing(true, 270_000)
        politica.registrarPing(true, 300_000)
        assertEquals(1, politica.tentativasUsadas)
        politica.registrarPing(true, 270_000 + PoliticaRecuperacao.ESTABILIDADE_MS)
        assertEquals(0, politica.tentativasUsadas)
    }

    @Test
    fun partidaManualIniciaNovoOrcamento() {
        val politica = PoliticaRecuperacao()
        repeat(3) { politica.proximoAtrasoMs() }
        politica.reiniciar()
        assertEquals(0, politica.tentativasUsadas)
        assertEquals(5_000L, politica.proximoAtrasoMs() ?: -1L)
    }
}
