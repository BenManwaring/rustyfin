package com.rustyfin.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModoEnergiaTest {
    @Test
    fun wifiEconomicoSomenteComSessoesRecentes() {
        assertFalse(ModoEnergia.ECONOMICO.manterWifi(0, superaquecido = false, bateriaBaixa = false))
        assertTrue(ModoEnergia.ECONOMICO.manterWifi(1, superaquecido = false, bateriaBaixa = false))
    }

    @Test
    fun equilibradoEDesempenhoMantemWifiMesmoOcioso() {
        for (modo in listOf(ModoEnergia.EQUILIBRADO, ModoEnergia.DESEMPENHO)) {
            assertTrue(modo.manterWifi(0, superaquecido = false, bateriaBaixa = false))
        }
    }

    @Test
    fun bateriaBaixaReservaWifiSomenteComSessoesRecentes() {
        for (modo in ModoEnergia.entries) {
            assertFalse(modo.manterWifi(0, superaquecido = false, bateriaBaixa = true))
            assertTrue(modo.manterWifi(1, superaquecido = false, bateriaBaixa = true))
        }
    }

    @Test
    fun protecaoTermicaLiberaWifiMesmoComSessoesAtivas() {
        for (modo in ModoEnergia.entries) {
            for (bateriaBaixa in listOf(false, true)) {
                assertFalse(modo.manterWifi(0, superaquecido = true, bateriaBaixa = bateriaBaixa))
                assertFalse(modo.manterWifi(1, superaquecido = true, bateriaBaixa = bateriaBaixa))
            }
        }
    }
}
