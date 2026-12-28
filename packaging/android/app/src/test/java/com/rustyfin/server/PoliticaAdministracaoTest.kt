package com.rustyfin.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliticaAdministracaoTest {
    private val biblioteca = Biblioteca("Filmes", "movies", listOf("/sdcard/Filmes"), "lib-1")
    private val usuario = UsuarioResumo("user-1", "Ana", false, true, false, false, listOf("lib-1"))

    @Test fun codigoQuickConnectExigeSeisDigitosAscii() {
        assertTrue(PoliticaAdministracao.codigoValido("001234"))
        for (invalido in listOf("", "12345", "1234567", "12 456", "abcdef", "１２３４５６")) {
            assertFalse(PoliticaAdministracao.codigoValido(invalido))
        }
    }

    @Test fun bibliotecaDeveExistirComMesmoIdENome() {
        assertTrue(PoliticaAdministracao.bibliotecaAtual(biblioteca, listOf(biblioteca)))
        assertFalse(PoliticaAdministracao.bibliotecaAtual(biblioteca, listOf(biblioteca.copy(id = "lib-2"))))
        assertFalse(PoliticaAdministracao.bibliotecaAtual(biblioteca, listOf(biblioteca.copy(nome = "Novo"))))
        assertFalse(PoliticaAdministracao.bibliotecaAtual(biblioteca, emptyList()))
    }

    @Test fun naoAlteraSugestoesNemBibliotecaComPastasAlteradas() {
        val sugestao = biblioteca.copy(id = "")
        assertFalse(PoliticaAdministracao.bibliotecaAtual(sugestao, listOf(sugestao)))
        assertFalse(PoliticaAdministracao.bibliotecaAtual(biblioteca, listOf(biblioteca.copy(pastas = emptyList()))))
    }

    @Test fun politicaIgnoraOrdemMasDetectaAlteracoesDeAcesso() {
        val u = usuario.copy(libraries = listOf("a", "b"))
        assertTrue(PoliticaAdministracao.politicaAtual(u, u.copy(libraries = listOf("b", "a"))))
        assertFalse(PoliticaAdministracao.politicaAtual(u, u.copy(libraries = listOf("a"))))
        assertFalse(PoliticaAdministracao.politicaAtual(u, u.copy(isAdmin = true)))
        assertFalse(PoliticaAdministracao.politicaAtual(u, u.copy(isDisabled = true)))
        assertFalse(PoliticaAdministracao.politicaAtual(u, u.copy(allLibraries = true)))
        assertFalse(PoliticaAdministracao.politicaAtual(u, u.copy(id = "outro")))
    }

    @Test fun politicaDetectaMudancasNasBibliotecasDisponiveis() {
        val outra = biblioteca.copy(id = "lib-2", nome = "Séries")
        assertTrue(PoliticaAdministracao.mesmasBibliotecas(listOf(biblioteca, outra), listOf(outra, biblioteca)))
        assertFalse(PoliticaAdministracao.mesmasBibliotecas(listOf(biblioteca), listOf(biblioteca, outra)))
        assertFalse(PoliticaAdministracao.mesmasBibliotecas(listOf(biblioteca), listOf(biblioteca.copy(nome = "Novo"))))
    }
}
