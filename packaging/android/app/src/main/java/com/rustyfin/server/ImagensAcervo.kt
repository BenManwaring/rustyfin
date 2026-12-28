package com.rustyfin.server

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal object PoliticaImagemAcervo {
    const val MINIATURA = 256
    const val AMPLIADA = 1600
    const val MAX_BYTES = 12L * 1024 * 1024

    /** Usa potências de dois, suportadas pelo BitmapFactory, antes de alocar o bitmap. */
    fun amostra(largura: Int, altura: Int, limite: Int): Int? {
        if (largura <= 0 || altura <= 0 || limite <= 0) return null
        // Rejeita dimensões patológicas mesmo se o arquivo comprimido for pequeno.
        if (largura > 32768 || altura > 32768) return null
        var amostra = 1
        while ((maxOf(largura, altura).toLong() + amostra - 1) / amostra > limite) {
            amostra *= 2
        }
        return amostra
    }

    fun rota(id: String, tipo: String): String {
        require(tipo == "capa" || tipo == "fundo")
        return "/admin/api/acervo/${URLEncoder.encode(id, "UTF-8")}/arte/$tipo"
    }
}

/** Uma fila para miniaturas e outra para a imagem aberta. Sem polling ou extração de vídeo. */
internal class ImagensAcervo(private val tela: TelaServidor) {
    private fun executor() = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue<Runnable>())
    private val miniaturas = executor()
    private val ampliadas = executor()
    private val tarefas = mutableListOf<Future<*>>()
    private var tarefaAmpliada: Future<*>? = null
    private var geracao = 0L
    private var dialogo: Dialog? = null
    private val cache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun carregar(rota: String, limite: Int): Bitmap? {
        val arquivo = File.createTempFile("acervo-", ".img", tela.cacheDir)
        try {
            PainelLocal.baixarImagem(rota, arquivo, PoliticaImagemAcervo.MAX_BYTES)
            if (Thread.currentThread().isInterrupted) return null
            val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(arquivo.path, info)
            val amostra = PoliticaImagemAcervo.amostra(info.outWidth, info.outHeight, limite) ?: return null
            return BitmapFactory.decodeFile(arquivo.path, BitmapFactory.Options().apply {
                inSampleSize = amostra
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } finally {
            arquivo.delete()
        }
    }

    fun linha(item: TituloAcervo): View? {
        if (!item.capa && !item.fundo) return null
        val vistas = mutableListOf<View>()
        if (item.capa) vistas.add(miniatura(item, "capa", R.string.catalog_open_cover))
        if (item.fundo) vistas.add(miniatura(item, "fundo", R.string.catalog_open_backdrop))
        return tela.linha(*vistas.toTypedArray())
    }

    private fun miniatura(item: TituloAcervo, tipo: String, descricao: Int): View = with(tela) {
        val rota = PoliticaImagemAcervo.rota(item.id, tipo)
        val bloco = FrameLayout(this).apply {
            minimumHeight = dp(140)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(TelaServidor.SUPERFICIE_2))
                cornerRadius = dp(10).toFloat()
            }
            clipToOutline = true
        }
        val imagem = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, dp(140))
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(descricao, item.nome)
            visibility = View.INVISIBLE
        }
        val estado = texto(getString(R.string.loading)).apply { gravity = Gravity.CENTER }
        bloco.addView(imagem)
        bloco.addView(estado, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        fun mostrar(bitmap: Bitmap?) {
            if (bitmap == null) {
                estado.text = getString(R.string.catalog_image_unavailable)
                return
            }
            imagem.setImageBitmap(bitmap)
            imagem.visibility = View.VISIBLE
            estado.visibility = View.GONE
            imagem.isFocusable = true
            imagem.setOnClickListener { abrir(item, rota, descricao, bitmap) }
        }
        val pronta = cache.get(rota)
        if (pronta != null) {
            mostrar(pronta)
        } else {
            val token = geracao
            tarefas += miniaturas.submit {
                val bitmap = runCatching { carregar(rota, PoliticaImagemAcervo.MINIATURA) }.getOrNull()
                if (Thread.currentThread().isInterrupted) return@submit
                runOnUiThread {
                    if (token != geracao) return@runOnUiThread
                    bitmap?.let { cache.put(rota, it) }
                    mostrar(bitmap)
                }
            }
        }
        bloco
    }

    private fun abrir(item: TituloAcervo, rota: String, descricao: Int, miniatura: Bitmap) = with(tela) {
        dialogo?.dismiss()
        val janela = Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen)
        val fundo = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val imagem = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(descricao, item.nome)
            setImageBitmap(miniatura)
        }
        fundo.addView(imagem, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        val fechar = ImageButton(this).apply {
            setImageResource(R.drawable.ic_close_image)
            contentDescription = getString(R.string.catalog_close_image)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xD9333333.toInt())
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener { janela.dismiss() }
        }
        fundo.addView(fechar, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(16)
            marginEnd = dp(16)
        })
        janela.setContentView(fundo)
        janela.setOnDismissListener {
            if (dialogo === janela) {
                tarefaAmpliada?.cancel(true)
                ampliadas.purge()
                tarefaAmpliada = null
                dialogo = null
            }
            imagem.setImageDrawable(null)
        }
        dialogo = janela
        janela.show()
        janela.window?.setLayout(MATCH_PARENT, MATCH_PARENT)
        tarefaAmpliada = ampliadas.submit {
            val bitmap = runCatching { carregar(rota, PoliticaImagemAcervo.AMPLIADA) }.getOrNull()
            if (Thread.currentThread().isInterrupted) return@submit
            runOnUiThread {
                if (dialogo === janela && janela.isShowing && bitmap != null) imagem.setImageBitmap(bitmap)
            }
        }
    }

    fun limparPagina() {
        geracao++
        dialogo?.dismiss()
        tarefas.forEach { it.cancel(true) }
        tarefas.clear()
        miniaturas.purge()
        cache.evictAll()
    }

    fun encerrar() {
        limparPagina()
        miniaturas.shutdownNow()
        ampliadas.shutdownNow()
    }
}
