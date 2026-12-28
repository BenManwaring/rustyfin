package com.rustyfin.server

import android.graphics.Color
import android.text.InputFilter
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Consulta sob demanda, uma página por vez; não participa do polling de status do servidor. */
internal class AbaAcervo(
    private val tela: TelaServidor,
    private val aoConsultar: (FiltroAcervo, (Result<ResultadoAcervo>) -> Unit) -> Unit,
    private val aoCancelar: () -> Unit,
) {
    val root = tela.pagina()
    private var filtro = FiltroAcervo()
    private var bibliotecas = emptyList<Biblioteca>()
    private var pagina: PaginaAcervo? = null
    private var visivel = false
    private var carregando = false
    private var geracao = 0L
    private val busca = with(tela) {
        EditText(this).apply {
            hint = getString(R.string.catalog_search_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setSingleLine(true)
            filters = arrayOf(InputFilter.LengthFilter(PoliticaAcervo.MAX_BUSCA))
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEARCH && visivel && !carregando) {
                    consultarFiltros()
                    true
                } else false
            }
        }
    }
    private val seletorBiblioteca = Spinner(tela)
    private val seletorProblema = Spinner(tela)
    private val resumo = tela.texto()
    private val estado = tela.texto()
    private val lista = tela.pagina()
    private val imagens = ImagensAcervo(tela)
    private val pesquisar = with(tela) {
        botao(getString(R.string.catalog_search), TelaServidor.Estilo.PRIMARIO) { consultarFiltros() }
    }
    private val anterior = with(tela) {
        botao(getString(R.string.catalog_previous), TelaServidor.Estilo.CONTORNO) {
            consultar(filtro.copy(pagina = (filtro.pagina - 1).coerceAtLeast(1)))
        }
    }
    private val proximo = with(tela) {
        botao(getString(R.string.catalog_next), TelaServidor.Estilo.CONTORNO) {
            consultar(filtro.copy(pagina = (filtro.pagina + 1).coerceAtMost(PoliticaAcervo.MAX_PAGINA)))
        }
    }

    init {
        with(tela) {
            val c = cartao()
            c.addView(tituloDeCartao(getString(R.string.catalog_title)))
            c.addView(resumo)
            c.addView(busca)
            c.addView(texto(getString(R.string.libraries_title)))
            atualizarBibliotecas(emptyList(), "")
            c.addView(seletorBiblioteca)
            c.addView(texto(getString(R.string.catalog_problem_filter)))
            seletorProblema.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                listOf(R.string.catalog_all, R.string.catalog_missing_metadata, R.string.catalog_missing_cover,
                    R.string.catalog_missing_subtitle, R.string.catalog_missing_signature, R.string.catalog_not_analyzed)
                    .map { getString(it) })
            c.addView(seletorProblema)
            c.addView(pesquisar)
            estado.text = getString(R.string.server_stopped_paren)
            c.addView(estado)
            root.bloco(c)
            root.bloco(lista)
            root.bloco(linha(anterior, proximo))
            ajustarControles()
        }
    }

    /** Reabre/atualiza ao voltar para a aba, não a cada tick de 5 segundos. */
    fun atualizarEstado(ativo: Boolean, selecionado: Boolean) {
        val deveMostrar = ativo && selecionado
        if (deveMostrar == visivel) return
        visivel = deveMostrar
        if (deveMostrar) {
            consultar(filtro)
        } else {
            geracao++
            aoCancelar()
            carregando = false
            pagina = null
            imagens.limparPagina()
            lista.removeAllViews()
            resumo.text = ""
            estado.text = tela.getString(R.string.server_stopped_paren)
            ajustarControles()
        }
    }

    fun encerrar() {
        imagens.encerrar()
    }

    private fun consultarFiltros() {
        val id = bibliotecas.getOrNull(seletorBiblioteca.selectedItemPosition - 1)?.id.orEmpty()
        val problema = PoliticaAcervo.problemas.getOrElse(seletorProblema.selectedItemPosition) { "" }
        (tela.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
            ?.hideSoftInputFromWindow(busca.windowToken, 0)
        busca.clearFocus()
        consultar(FiltroAcervo(busca.text.toString().trim(), id, problema))
    }

    private fun consultar(novo: FiltroAcervo) {
        if (!visivel || carregando) return
        filtro = novo
        // As setas paginam o filtro aplicado; desfaz campos ainda não submetidos.
        if (busca.text.toString() != novo.busca) busca.setText(novo.busca)
        seletorBiblioteca.setSelection(bibliotecas.indexOfFirst { it.id == novo.biblioteca } + 1)
        seletorProblema.setSelection(PoliticaAcervo.problemas.indexOf(novo.problema).coerceAtLeast(0))
        carregando = true
        val token = ++geracao
        pagina = null
        imagens.limparPagina()
        lista.removeAllViews()
        estado.text = tela.getString(R.string.loading)
        ajustarControles()
        aoConsultar(novo) { resultado ->
            if (!visivel || token != geracao) return@aoConsultar
            carregando = false
            resultado.onSuccess { exibir(it) }.onFailure {
                resumo.text = ""
                estado.text = tela.getString(R.string.catalog_failed)
            }
            ajustarControles()
        }
    }

    private fun atualizarBibliotecas(libs: List<Biblioteca>, selecionada: String) = with(tela) {
        bibliotecas = libs
        seletorBiblioteca.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf(getString(R.string.admin_all_libraries)) + libs.map { it.nome })
        seletorBiblioteca.setSelection(libs.indexOfFirst { it.id == selecionada } + 1)
    }

    private fun ajustarControles() = with(tela) {
        val livre = visivel && !carregando
        busca.isEnabled = livre
        seletorBiblioteca.isEnabled = livre
        seletorProblema.isEnabled = livre
        pesquisar.habilitar(livre)
        val p = pagina
        anterior.habilitar(livre && p != null && p.pagina > 1)
        proximo.habilitar(livre && p != null && p.pagina < PoliticaAcervo.ultimaPagina(p.total, p.porPagina))
    }

    private fun exibir(resultado: ResultadoAcervo) = with(tela) {
        filtro = resultado.filtro
        atualizarBibliotecas(resultado.bibliotecas, filtro.biblioteca)
        val p = resultado.pagina
        pagina = p
        val r = p.resumo
        resumo.text = getString(R.string.catalog_summary, r.total, r.filmes, r.episodios,
            r.semMetadados, r.semCapa, r.semLegenda, r.semAssinatura, r.naoAnalisados)
        val posicao = getString(R.string.catalog_page, p.pagina,
            PoliticaAcervo.ultimaPagina(p.total, p.porPagina), p.total)
        estado.text = listOfNotNull(posicao,
            getString(R.string.catalog_empty).takeIf { p.itens.isEmpty() },
            getString(R.string.catalog_library_removed).takeIf { resultado.bibliotecaRemovida }).joinToString("\n")
        lista.removeAllViews()
        var grupo: String? = null
        p.itens.forEach { item ->
            val agrupamento = item.serie ?: item.colecao
            if (agrupamento != null && grupo != item.grupo) {
                lista.addView(tituloDeCartao(agrupamento).apply { setPadding(0, dp(12), 0, dp(4)) })
            }
            grupo = item.grupo
            val c = cartao()
            c.addView(tituloDeCartao(item.nome))
            imagens.linha(item)?.let { c.addView(it) }
            val informacao = listOfNotNull(
                getString(if (item.tipo == "Episode") R.string.catalog_episode else R.string.catalog_movie),
                episodio(item), item.ano?.toString(), item.biblioteca
            ).joinToString(" · ")
            c.addView(texto(informacao))
            val problemas = problemas(item)
            c.addView(texto(if (problemas.isEmpty()) getString(R.string.catalog_complete)
                else problemas.joinToString(" · ")).apply {
                setTextColor(Color.parseColor(if (problemas.isEmpty()) TelaServidor.VERDE else TelaServidor.AMBAR))
            })
            c.addView(botao(getString(R.string.catalog_details), TelaServidor.Estilo.CONTORNO, compacto = true) {
                detalhes(item)
            })
            lista.bloco(c)
        }
    }

    private fun episodio(item: TituloAcervo): String? =
        if (item.temporada != null && item.episodio != null)
            tela.getString(R.string.catalog_episode_number, item.temporada, item.episodio) else null

    private fun problemas(item: TituloAcervo): List<String> = with(tela) {
        listOfNotNull(
            getString(R.string.catalog_missing_metadata).takeUnless { item.metadados },
            getString(R.string.catalog_missing_cover).takeUnless { item.capa },
            getString(R.string.catalog_missing_subtitle).takeUnless { item.legenda },
            getString(R.string.catalog_missing_signature).takeUnless { item.assinatura },
            getString(R.string.catalog_not_analyzed).takeUnless { item.analisado }
        )
    }

    private fun detalhes(item: TituloAcervo) = with(tela) {
        val resolucao = if (item.largura != null && item.altura != null)
            "${item.largura} × ${item.altura}" else "—"
        val tamanho = android.text.format.Formatter.formatFileSize(this, item.tamanho)
        val info = listOfNotNull(item.serie, episodio(item), item.biblioteca,
            getString(R.string.catalog_technical, item.container ?: "—", item.video ?: "—",
                item.audio ?: "—", resolucao, item.duracao / 60, tamanho), item.caminho,
            problemas(item).joinToString(" · ").takeIf { it.isNotEmpty() }).joinToString("\n\n")
        MaterialAlertDialogBuilder(this).setTitle(item.nome).setMessage(info)
            .setPositiveButton(android.R.string.ok, null).show()
    }
}
