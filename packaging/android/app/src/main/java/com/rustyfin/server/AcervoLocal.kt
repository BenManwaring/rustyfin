package com.rustyfin.server

import org.json.JSONObject
import java.net.URLEncoder

internal data class FiltroAcervo(
    val busca: String = "",
    val biblioteca: String = "",
    val problema: String = "",
    val pagina: Int = 1,
)

internal data class ResumoAcervo(
    val total: Long, val filmes: Long, val episodios: Long, val semMetadados: Long,
    val semCapa: Long, val semLegenda: Long, val semAssinatura: Long, val naoAnalisados: Long,
)

internal data class TituloAcervo(
    val id: String, val nome: String, val tipo: String, val ano: Int?, val serie: String?,
    val temporada: Int?, val episodio: Int?, val biblioteca: String?, val caminho: String,
    val container: String?, val video: String?, val audio: String?, val largura: Int?,
    val altura: Int?, val duracao: Long, val tamanho: Long, val grupo: String, val colecao: String?,
    val metadados: Boolean, val capa: Boolean, val legenda: Boolean, val assinatura: Boolean,
    val analisado: Boolean, val fundo: Boolean,
)

internal data class PaginaAcervo(
    val total: Long, val pagina: Int, val porPagina: Int, val itens: List<TituloAcervo>,
    val resumo: ResumoAcervo,
)

internal data class ResultadoAcervo(
    val bibliotecas: List<Biblioteca>, val filtro: FiltroAcervo, val pagina: PaginaAcervo,
    val bibliotecaRemovida: Boolean,
)

internal object PoliticaAcervo {
    const val POR_PAGINA = 20
    const val MAX_PAGINA = 100_000
    const val MAX_BUSCA = 128
    val problemas = listOf("", "metadados", "capa", "legenda", "assinatura", "analise")

    fun ultimaPagina(total: Long, porPagina: Int): Int {
        val tamanho = porPagina.coerceAtLeast(1)
        val paginas = if (total <= 0) 1 else (total - 1) / tamanho + 1
        return paginas.coerceIn(1, MAX_PAGINA.toLong()).toInt()
    }

    fun consulta(f: FiltroAcervo): String {
        require(f.busca.length <= MAX_BUSCA)
        require(f.problema in problemas)
        fun e(s: String) = URLEncoder.encode(s, "UTF-8")
        return "busca=${e(f.busca.trim())}&biblioteca=${e(f.biblioteca)}&problema=${e(f.problema)}" +
            "&pagina=${f.pagina.coerceIn(1, MAX_PAGINA)}&porPagina=$POR_PAGINA"
    }
}

/** Consulta administrativa paginada. As imagens são carregadas separadamente pela tela. */
internal object AcervoLocal {
    fun buscar(filtro: FiltroAcervo): ResultadoAcervo {
        val libs = PainelLocal.bibliotecas().filter { it.id.isNotBlank() }
        val removida = filtro.biblioteca.isNotBlank() && libs.none { it.id == filtro.biblioteca }
        val consulta = if (removida) filtro.copy(biblioteca = "", pagina = 1) else filtro
        var resultado = pagina(consulta)
        val ultima = PoliticaAcervo.ultimaPagina(resultado.total, resultado.porPagina)
        // Uma exclusão/varredura pode reduzir o total entre consultas.
        val filtroFinal = if (resultado.pagina > ultima) {
            consulta.copy(pagina = ultima).also { resultado = pagina(it) }
        } else consulta
        return ResultadoAcervo(libs, filtroFinal.copy(pagina = resultado.pagina), resultado, removida)
    }

    private fun pagina(f: FiltroAcervo): PaginaAcervo {
        val j = JSONObject(PainelLocal.pedir("/admin/api/acervo?" + PoliticaAcervo.consulta(f),
            timeoutLeitura = 15_000))
        val resumo = j.getJSONObject("resumo")
        val dados = j.getJSONArray("itens")
        val itens = List(dados.length()) { i ->
            val t = dados.getJSONObject(i)
            val selos = t.getJSONObject("selos")
            fun s(k: String) = if (t.isNull(k)) null else t.getString(k)
            fun n(k: String) = if (t.isNull(k)) null else t.getInt(k)
            TituloAcervo(t.getString("id"), t.getString("nome"), t.getString("tipo"), n("ano"), s("serie"),
                n("temporada"), n("episodio"), s("biblioteca"), t.getString("caminho"),
                s("container"), s("videoCodec"), s("audioCodec"), n("largura"), n("altura"),
                t.getLong("duracaoSegundos"), t.getLong("tamanho"), t.getString("grupo"),
                s("colecao"), selos.getBoolean("metadados"), selos.getBoolean("capa"),
                selos.getBoolean("legenda"), selos.getBoolean("assinatura"), selos.getBoolean("analisado"),
                selos.optBoolean("fundo"))
        }
        return PaginaAcervo(j.getLong("total"), j.getInt("pagina"), j.getInt("porPagina"), itens,
            ResumoAcervo(resumo.getLong("total"), resumo.getLong("filmes"), resumo.getLong("episodios"),
                resumo.getLong("semMetadados"), resumo.getLong("semCapa"), resumo.getLong("semLegenda"),
                resumo.getLong("semAssinatura"), resumo.getLong("naoAnalisados")))
    }
}
