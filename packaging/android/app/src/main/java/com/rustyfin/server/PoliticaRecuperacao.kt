package com.rustyfin.server

/** Política independente do Android. As chamadas são serializadas pelo cicloLock do serviço. */
internal class PoliticaRecuperacao {
    companion object {
        const val MAX_TENTATIVAS = 3
        const val MAX_FALHAS_PING = 3
        const val ESTABILIDADE_MS = 5 * 60_000L
        private const val ATRASO_INICIAL_MS = 5_000L
    }

    var tentativasUsadas = 0
        private set
    var falhasConsecutivas = 0
        private set
    private var saudavelDesde: Long? = null

    /** Apenas uma partida/reinício solicitado pelo usuário começa um novo orçamento. */
    fun reiniciar() {
        tentativasUsadas = 0
        falhasConsecutivas = 0
        saudavelDesde = null
    }

    fun pronto(agoraMs: Long) {
        falhasConsecutivas = 0
        saudavelDesde = agoraMs
    }

    /** Retorna true somente quando houve falhas consecutivas suficientes para recuperar. */
    fun registrarPing(sucesso: Boolean, agoraMs: Long): Boolean {
        if (sucesso) {
            falhasConsecutivas = 0
            val desde = saudavelDesde ?: agoraMs.also { saudavelDesde = it }
            if (agoraMs - desde >= ESTABILIDADE_MS) tentativasUsadas = 0
            return false
        }
        saudavelDesde = null
        falhasConsecutivas++
        return falhasConsecutivas >= MAX_FALHAS_PING
    }

    /** 5, 10 e 20 s. Uma recuperação bem-sucedida não repõe imediatamente as tentativas. */
    fun proximoAtrasoMs(): Long? {
        if (tentativasUsadas >= MAX_TENTATIVAS) return null
        val atraso = ATRASO_INICIAL_MS shl tentativasUsadas
        tentativasUsadas++
        falhasConsecutivas = 0
        saudavelDesde = null
        return atraso
    }
}
