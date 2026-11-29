package app.cobre.tv

/** Timer de sono: a música abaixa devagar e pausa no fim. */
internal object TvSleepTimer {
    val OPTIONS_MINUTES = listOf(0, 15, 30, 45, 60, 90)
    const val FADE_MS = 15_000L

    /** Próxima opção ao apertar o botão (volta para "desligado" depois de 90 min). */
    fun next(currentMinutes: Int): Int {
        val index = OPTIONS_MINUTES.indexOf(currentMinutes)
        return OPTIONS_MINUTES[(index + 1).mod(OPTIONS_MINUTES.size)]
    }

    /** Volume de 0 a 1: cheio até faltarem [FADE_MS], depois cai linearmente até zero. */
    fun volume(remainingMs: Long): Float = when {
        remainingMs <= 0L -> 0f
        remainingMs >= FADE_MS -> 1f
        else -> remainingMs.toFloat() / FADE_MS
    }
}

/** "27 min" ou "45 s" para o selo do player. */
internal fun formatSleepRemaining(remainingMs: Long): String {
    val seconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1_000L
    return if (seconds >= 60L) "Dormir em ${(seconds + 59L) / 60L} min" else "Dormir em $seconds s"
}
