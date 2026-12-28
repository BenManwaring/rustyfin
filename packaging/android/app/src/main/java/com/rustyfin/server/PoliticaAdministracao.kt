package com.rustyfin.server

/** Valida snapshots da interface antes de mutações; o servidor continua sendo a autoridade. */
internal object PoliticaAdministracao {
    fun codigoValido(codigo: String): Boolean =
        codigo.length == 6 && codigo.all { it in '0'..'9' }

    fun bibliotecaAtual(alvo: Biblioteca, atuais: List<Biblioteca>): Boolean =
        alvo.id.isNotBlank() && atuais.any { it == alvo }

    fun mesmasBibliotecas(anteriores: List<Biblioteca>, atuais: List<Biblioteca>): Boolean =
        anteriores.map { it.id to it.nome }.toSet() == atuais.map { it.id to it.nome }.toSet()

    fun politicaAtual(anterior: UsuarioResumo, atual: UsuarioResumo): Boolean =
        anterior.id == atual.id && anterior.isAdmin == atual.isAdmin &&
            anterior.isDisabled == atual.isDisabled && anterior.allLibraries == atual.allLibraries &&
            anterior.libraries.toSet() == atual.libraries.toSet()
}
