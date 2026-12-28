package com.rustyfin.server

import android.graphics.Color
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Administração nativa: os diálogos são separados da lista que recebe atualizações periódicas. */
internal class CartaoUsuarios(
    private val tela: TelaServidor,
    private val executar: (Int, Int, () -> Unit) -> Unit,
    private val carregarPolitica: (UsuarioResumo, (UsuarioResumo, List<Biblioteca>) -> Unit) -> Unit,
) {
    private var listaAtual: List<UsuarioResumo>? = null
    private var ativoAtual = false
    private var desenhado = false
    private val lista = tela.pagina()
    private val criar = with(tela) {
        botao(getString(R.string.admin_new_user), TelaServidor.Estilo.TONAL) { novoUsuario() }
    }
    private val quickConnect = with(tela) {
        botao(getString(R.string.admin_quick_connect), TelaServidor.Estilo.CONTORNO) {
            autorizar(listaAtual.orEmpty().filterNot { it.isDisabled })
        }
    }
    val root = with(tela) {
        cartao().apply {
            addView(tituloDeCartao(getString(R.string.users_title)))
            addView(linha(criar, quickConnect).apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
            })
            addView(lista)
        }
    }

    fun atualizar(ativo: Boolean, usuarios: List<UsuarioResumo>?) = with(tela) {
        if (desenhado && ativoAtual == ativo && listaAtual == usuarios) return@with
        desenhado = true
        ativoAtual = ativo
        listaAtual = usuarios
        criar.habilitar(ativo && usuarios != null)
        quickConnect.habilitar(ativo && usuarios.orEmpty().any { !it.isDisabled })
        lista.removeAllViews()
        if (!ativo || usuarios == null) {
            lista.addView(texto(getString(if (ativo) R.string.loading else R.string.server_stopped_paren)))
            return@with
        }
        if (usuarios.isEmpty()) lista.addView(texto(getString(R.string.admin_no_users)))
        usuarios.forEach { u ->
            val item = pagina().apply {
                background = superficie(Color.parseColor(TelaServidor.SUPERFICIE_2),
                    dp(12).toFloat(), Color.parseColor(TelaServidor.BORDA))
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            item.addView(tituloDeCartao(u.nome))
            val estado = listOf(
                getString(if (u.isAdmin) R.string.admin_role_admin else R.string.admin_role_user),
                getString(if (u.isDisabled) R.string.admin_user_disabled else R.string.admin_user_enabled),
                getString(if (u.hasPassword) R.string.admin_has_password else R.string.admin_no_password),
                getString(if (u.allLibraries) R.string.admin_all_libraries else R.string.admin_selected_libraries)
            ).joinToString(" · ")
            item.addView(texto(estado))
            item.addView(botao(getString(R.string.admin_manage_user), TelaServidor.Estilo.CONTORNO,
                compacto = true) { menuUsuario(u) })
            lista.addView(item, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
    }

    private fun menuUsuario(u: UsuarioResumo): Unit = with(tela) {
        if (!ativoAtual) return@with
        val opcoes = intArrayOf(R.string.admin_rename, R.string.admin_password, R.string.admin_permissions,
            R.string.admin_delete)
        MaterialAlertDialogBuilder(this)
            .setTitle(u.nome)
            .setItems(opcoes.map { getString(it) }.toTypedArray()) { _, pos ->
                when (pos) {
                    0 -> renomear(u)
                    1 -> senha(u)
                    2 -> carregarPolitica(u, ::permissoes)
                    3 -> confirmar(R.string.admin_delete_user,
                        getString(R.string.admin_delete_user_message, u.nome), R.string.admin_delete) {
                        executar(R.string.admin_user_deleted, R.string.admin_not_found) {
                            PainelLocal.excluirUsuario(u.id)
                        }
                    }
                }
            }.show()
        Unit
    }

    private fun formulario() = with(tela) {
        pagina().apply { setPadding(dp(20), dp(8), dp(20), dp(8)) }
    }

    private fun campo(rotulo: Int, tipo: Int = InputType.TYPE_CLASS_TEXT,
                      inicial: String = "") = with(tela) {
        EditText(this).apply {
            hint = getString(rotulo)
            inputType = tipo
            setSingleLine(true)
            setText(inicial)
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
    }

    private fun caixa(rotulo: Int, marcado: Boolean = false) = CheckBox(tela).apply {
        text = tela.getString(rotulo)
        isChecked = marcado
    }

    private fun dialogo(titulo: String, conteudo: LinearLayout, acao: Int = android.R.string.ok,
                       salvar: () -> Boolean) = with(tela) {
        val scroll = ScrollView(this).apply { addView(conteudo) }
        val d = MaterialAlertDialogBuilder(this)
            .setTitle(titulo).setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(acao, null)
            .show()
        d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            if (salvar()) d.dismiss()
        }
    }

    private fun novoUsuario() = with(tela) {
        val form = formulario()
        val nome = campo(R.string.admin_user_name)
        val pw = campo(R.string.admin_optional_password,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val admin = caixa(R.string.admin_role_admin)
        form.addView(nome)
        form.addView(pw)
        form.addView(admin)
        form.addView(texto(getString(R.string.admin_password_recommendation)))
        dialogo(getString(R.string.admin_new_user), form) {
            val n = nome.text.toString().trim()
            if (n.isEmpty()) {
                nome.error = getString(R.string.admin_name_required)
                false
            } else {
                val valor = pw.text.toString()
                val isAdmin = admin.isChecked
                if (isAdmin && valor.isEmpty()) {
                    pw.error = getString(R.string.admin_password_required)
                    false
                } else {
                    pw.text.clear()
                    executar(R.string.admin_user_created, R.string.admin_not_found) {
                        PainelLocal.criarUsuario(n, valor, isAdmin)
                    }
                    true
                }
            }
        }
    }

    private fun renomear(u: UsuarioResumo) = with(tela) {
        val form = formulario()
        val nome = campo(R.string.admin_user_name, inicial = u.nome)
        form.addView(nome)
        dialogo(getString(R.string.admin_rename), form) {
            val n = nome.text.toString().trim()
            if (n.isEmpty()) {
                nome.error = getString(R.string.admin_name_required)
                false
            } else {
                if (n != u.nome) executar(R.string.admin_user_saved, R.string.admin_not_found) {
                    PainelLocal.renomearUsuario(u.id, n)
                }
                true
            }
        }
    }

    private fun senha(u: UsuarioResumo) = with(tela) {
        val form = formulario()
        val pw = campo(R.string.admin_password,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        form.addView(pw)
        form.addView(texto(getString(R.string.admin_password_empty)))
        dialogo(getString(R.string.admin_password_for, u.nome), form) {
            val valor = pw.text.toString()
            pw.text.clear()
            if (valor.isEmpty()) {
                confirmar(R.string.admin_remove_password, getString(R.string.admin_remove_password_message, u.nome),
                    R.string.admin_remove_password) {
                    executar(R.string.admin_user_saved, R.string.admin_not_found) {
                        PainelLocal.alterarSenhaUsuario(u.id, "")
                    }
                }
            } else {
                executar(R.string.admin_user_saved, R.string.admin_not_found) {
                    PainelLocal.alterarSenhaUsuario(u.id, valor)
                }
            }
            true
        }
    }

    private fun permissoes(u: UsuarioResumo, libs: List<Biblioteca>) = with(tela) {
        val form = formulario()
        val admin = caixa(R.string.admin_role_admin, u.isAdmin)
        val desativado = caixa(R.string.admin_user_disabled, u.isDisabled)
        val todas = caixa(R.string.admin_all_libraries, u.allLibraries)
        form.addView(admin)
        form.addView(desativado)
        form.addView(todas)
        val permissoes = libs.filter { it.id.isNotBlank() }.map { lib ->
            lib.id to CheckBox(this).apply {
                text = lib.nome
                isChecked = lib.id in u.libraries
                isEnabled = !todas.isChecked
                form.addView(this)
            }
        }
        todas.setOnCheckedChangeListener { _, marcada ->
            permissoes.forEach { (_, cb) -> cb.isEnabled = !marcada }
        }
        form.addView(texto(getString(R.string.admin_last_admin_hint)))
        dialogo(getString(R.string.admin_permissions_for, u.nome), form) {
            val a = admin.isChecked
            val d = desativado.isChecked
            val t = todas.isChecked
            val ids = permissoes.filter { it.second.isChecked }.map { it.first }
            executar(R.string.admin_policy_saved, R.string.admin_not_found) {
                PainelLocal.salvarPolitica(u, libs, a, d, t, ids)
            }
            true
        }
    }

    private fun autorizar(usuarios: List<UsuarioResumo>) = with(tela) {
        if (!ativoAtual || usuarios.isEmpty()) return@with
        val form = formulario()
        form.addView(texto(getString(R.string.admin_qc_hint)))
        val codigo = campo(R.string.admin_qc_code, InputType.TYPE_CLASS_NUMBER).apply {
            filters = arrayOf(InputFilter.LengthFilter(6))
        }
        val seletor = Spinner(this).apply {
            adapter = ArrayAdapter(this@with, android.R.layout.simple_spinner_dropdown_item,
                usuarios.map { it.nome })
        }
        form.addView(codigo)
        form.addView(texto(getString(R.string.admin_qc_user)))
        form.addView(seletor)
        dialogo(getString(R.string.admin_quick_connect), form, R.string.admin_authorize) {
            val c = codigo.text.toString()
            val u = usuarios.getOrNull(seletor.selectedItemPosition)
            if (!PoliticaAdministracao.codigoValido(c) || u == null) {
                codigo.error = getString(R.string.admin_qc_invalid)
                false
            } else {
                codigo.text.clear()
                executar(R.string.admin_qc_success, R.string.admin_qc_expired) {
                    PainelLocal.autorizarQuickConnect(c, u.id)
                }
                true
            }
        }
    }
}
