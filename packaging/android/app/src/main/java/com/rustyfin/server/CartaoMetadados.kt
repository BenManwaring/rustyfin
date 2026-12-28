package com.rustyfin.server

import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Formulários isolados do polling: nenhum segredo é preenchido a partir do servidor. */
internal class CartaoMetadados(
    private val tela: TelaServidor,
    private val carregar: ((ConfigMetadados) -> Unit) -> Unit,
    private val salvar: (ConfigMetadados, IntegracaoMetadados, Map<String, String>) -> Unit,
) {
    private val tmdbStatus = tela.texto("—")
    private val osStatus = tela.texto("—")
    private val tmdbBotao = with(tela) {
        botao(getString(R.string.metadata_configure_tmdb), TelaServidor.Estilo.TONAL, compacto = true) {
            carregar { abrir(it, IntegracaoMetadados.TMDB) }
        }
    }
    private val osBotao = with(tela) {
        botao(getString(R.string.metadata_configure_os), TelaServidor.Estilo.TONAL, compacto = true) {
            carregar { abrir(it, IntegracaoMetadados.OPENSUBTITLES) }
        }
    }
    val root = with(tela) {
        cartao().apply {
            addView(tituloDeCartao(getString(R.string.settings_metadata_title)))
            addView(tmdbStatus)
            addView(tmdbBotao)
            addView(osStatus)
            addView(osBotao)
        }
    }

    fun atualizar(ativo: Boolean, config: ConfigServidor?) = with(tela) {
        val disponivel = ativo && config != null
        tmdbBotao.habilitar(disponivel)
        osBotao.habilitar(disponivel)
        if (!disponivel || config == null) {
            tmdbStatus.text = getString(if (ativo) R.string.loading else R.string.server_stopped_paren)
            osStatus.text = ""
        } else {
            val tmdb = getString(if (config.tmdbConfigured) R.string.configured else R.string.not_configured)
            tmdbStatus.text = getString(R.string.tmdb_status_label, tmdb, config.tmdbLanguage.ifBlank { "—" })
            val os = getString(if (config.opensubtitlesConfigured) R.string.configured else R.string.not_configured)
            osStatus.text = getString(R.string.opensubtitles_status_label, os)
        }
    }

    private fun campo(rotulo: Int, atual: String = "", secreto: Boolean = false) = with(tela) {
        EditText(this).apply {
            hint = getString(rotulo)
            inputType = InputType.TYPE_CLASS_TEXT or
                (if (secreto) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            setSingleLine(true)
            setText(atual)
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
    }

    private fun abrir(base: ConfigMetadados, tipo: IntegracaoMetadados) = with(tela) {
        val tmdb = tipo == IntegracaoMetadados.TMDB
        val titulo = if (tmdb) R.string.metadata_configure_tmdb else R.string.metadata_configure_os
        val form = pagina().apply { setPadding(dp(20), dp(8), dp(20), dp(8)) }
        val chave = campo(R.string.metadata_new_key, secreto = true)
        val outro = if (tmdb) campo(R.string.metadata_language, base.idioma)
            else campo(R.string.metadata_username, base.osUsuario)
        val senha = campo(R.string.metadata_new_password, secreto = true)
        form.addView(texto(getString(if (tmdb) R.string.metadata_keep_key else R.string.metadata_keep_secret)))
        form.addView(chave)
        form.addView(texto(getString(if (tmdb) R.string.metadata_language else R.string.metadata_username)))
        form.addView(outro)
        if (!tmdb) form.addView(senha)
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(titulo)
            .setView(ScrollView(this).apply { addView(form) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save_settings, null)
        val temCredencial = if (tmdb) base.tmdbConfigurado else
            base.osConfigurado || base.osUsuario.isNotEmpty() || base.osSenhaDefinida
        if (temCredencial) {
            builder.setNeutralButton(R.string.metadata_remove_credentials) { _, _ ->
                confirmar(R.string.metadata_remove_credentials,
                    getString(if (tmdb) R.string.metadata_clear_tmdb else R.string.metadata_clear_os),
                    R.string.admin_delete) {
                    salvar(base, tipo, PoliticaMetadados.remover(tipo))
                }
            }
        }
        val dialog = builder.show()
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val valor = outro.text.toString().trim()
            if (tmdb && !PoliticaMetadados.idiomaValido(valor)) {
                outro.error = getString(R.string.metadata_language_invalid)
                return@setOnClickListener
            }
            val alteracoes = if (tmdb) PoliticaMetadados.tmdb(base, valor, chave.text.toString())
                else PoliticaMetadados.opensubtitles(base, valor, chave.text.toString(), senha.text.toString())
            if (alteracoes.isNotEmpty()) salvar(base, tipo, alteracoes)
            else toast(getString(R.string.metadata_no_changes))
            dialog.dismiss()
        }
        dialog.setOnDismissListener {
            chave.text.clear()
            senha.text.clear()
        }
    }
}
