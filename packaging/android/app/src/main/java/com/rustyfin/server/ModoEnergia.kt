package com.rustyfin.server

/** Perfis de energia e desempenho do servidor no Android. */
enum class ModoEnergia(
    val id: String,
    val scanIntervalSecs: Long,
    val maxTranscodes: Int,
    val wifiSempreAtivo: Boolean,
    val janelaInatividadeSegs: Long,
) {
    /** Prioriza Direct Play e usa Wi-Fi de desempenho apenas com sessões recentes. */
    ECONOMICO(
        id = "economico",
        scanIntervalSecs = 0L,
        maxTranscodes = 1,
        wifiSempreAtivo = false,
        janelaInatividadeSegs = 180L,
    ),

    /** Varredura a cada 15 min e Wi-Fi solicitado enquanto o servidor estiver ativo. */
    EQUILIBRADO(
        id = "equilibrado",
        scanIntervalSecs = 900L,
        maxTranscodes = 1,
        wifiSempreAtivo = true,
        janelaInatividadeSegs = 300L,
    ),

    /** Destinado ao aparelho no carregador: até 2 transcodificações. */
    DESEMPENHO(
        id = "desempenho",
        scanIntervalSecs = 300L,
        maxTranscodes = 2,
        wifiSempreAtivo = true,
        janelaInatividadeSegs = 600L,
    );

    /** O WakeLock da CPU independe do perfil. Economize energia de Wi-Fi quando possível. */
    fun manterWifi(sessoesRecentes: Int, superaquecido: Boolean, bateriaBaixa: Boolean): Boolean =
        !superaquecido && (sessoesRecentes > 0 || (wifiSempreAtivo && !bateriaBaixa))

    companion object {
        fun deId(id: String?): ModoEnergia =
            entries.firstOrNull { it.id == id } ?: EQUILIBRADO
    }
}
