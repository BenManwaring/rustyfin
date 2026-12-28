package com.rustyfin.server

import org.json.JSONObject

internal enum class IntegracaoMetadados { TMDB, OPENSUBTITLES }

/** A API devolve somente a indicação/máscara das credenciais, nunca os valores completos. */
internal data class ConfigMetadados(
    val tmdbConfigurado: Boolean,
    val tmdbChaveMascarada: String?,
    val idioma: String,
    val osConfigurado: Boolean,
    val osChaveMascarada: String?,
    val osUsuario: String,
    val osSenhaDefinida: Boolean,
)

internal object PoliticaMetadados {
    fun idiomaValido(idioma: String): Boolean = idioma.length <= 10 &&
        idioma.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

    fun tmdb(base: ConfigMetadados, idioma: String, chave: String): Map<String, String> =
        buildMap {
            if (idioma.trim() != base.idioma) put("tmdbLanguage", idioma.trim())
            if (chave.isNotBlank()) put("tmdbApiKey", chave.trim())
        }

    fun opensubtitles(base: ConfigMetadados, usuario: String, chave: String, senha: String): Map<String, String> =
        buildMap {
            if (usuario.trim() != base.osUsuario) put("opensubtitlesUsername", usuario.trim())
            if (chave.isNotBlank()) put("opensubtitlesApiKey", chave.trim())
            if (senha.isNotEmpty()) put("opensubtitlesPassword", senha)
        }

    fun remover(tipo: IntegracaoMetadados): Map<String, String> = when (tipo) {
        IntegracaoMetadados.TMDB -> mapOf("tmdbApiKey" to "")
        IntegracaoMetadados.OPENSUBTITLES -> mapOf(
            "opensubtitlesApiKey" to "", "opensubtitlesUsername" to "", "opensubtitlesPassword" to ""
        )
    }

    /** Detecta mudanças observáveis; não compara o valor secreto de uma senha. */
    fun mesmaIntegracao(base: ConfigMetadados, atual: ConfigMetadados, tipo: IntegracaoMetadados): Boolean =
        when (tipo) {
            IntegracaoMetadados.TMDB -> base.tmdbConfigurado == atual.tmdbConfigurado &&
                base.tmdbChaveMascarada == atual.tmdbChaveMascarada && base.idioma == atual.idioma
            IntegracaoMetadados.OPENSUBTITLES -> base.osConfigurado == atual.osConfigurado &&
                base.osChaveMascarada == atual.osChaveMascarada && base.osUsuario == atual.osUsuario &&
                base.osSenhaDefinida == atual.osSenhaDefinida
        }
}

internal object MetadadosLocal {
    fun configuracao(): ConfigMetadados {
        val j = JSONObject(PainelLocal.pedir("/admin/api/settings"))
        fun opcional(chave: String): String? = if (j.isNull(chave)) null else j.getString(chave)
        return ConfigMetadados(
            j.getBoolean("tmdbConfigured"), opcional("tmdbKeyPreview"),
            j.getString("tmdbLanguage"), j.getBoolean("opensubtitlesConfigured"),
            opcional("opensubtitlesKeyPreview"), opcional("opensubtitlesUsername").orEmpty(),
            j.getBoolean("opensubtitlesPasswordSet")
        )
    }

    fun salvar(base: ConfigMetadados, tipo: IntegracaoMetadados, alteracoes: Map<String, String>) {
        if (alteracoes.isEmpty()) return
        if (!PoliticaMetadados.mesmaIntegracao(base, configuracao(), tipo)) throw PainelLocal.Falha(409)
        PainelLocal.salvarConfiguracoes(JSONObject(alteracoes))
    }
}
