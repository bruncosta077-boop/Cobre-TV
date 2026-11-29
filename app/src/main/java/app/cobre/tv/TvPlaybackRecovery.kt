package app.cobre.tv

import androidx.media3.common.PlaybackException

/** Tipos de falha que mudam a reação do player. */
internal enum class TvPlaybackFailure { Unauthorized, Network, Server, Other }

internal sealed interface TvRecoveryAction {
    /** Tenta de novo após [delayMs]; com [refreshGrant] renova a permissão do Desktop antes. */
    data class Retry(val delayMs: Long, val refreshGrant: Boolean) : TvRecoveryAction
    /** Desiste desta faixa: o chamador pula para a próxima se houver, senão para. */
    data class SkipTrack(val message: String) : TvRecoveryAction
    data class GiveUp(val message: String) : TvRecoveryAction
}

internal fun classifyPlaybackFailure(errorCode: Int, httpStatus: Int?): TvPlaybackFailure = when {
    httpStatus == 401 || httpStatus == 403 -> TvPlaybackFailure.Unauthorized
    httpStatus != null && httpStatus >= 500 -> TvPlaybackFailure.Server
    httpStatus != null -> TvPlaybackFailure.Other
    errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
        errorCode == PlaybackException.ERROR_CODE_TIMEOUT -> TvPlaybackFailure.Network
    else -> TvPlaybackFailure.Other
}

/**
 * Decide o que fazer quando o Media3 falha. Cenário típico: a música ficou pausada por horas, a permissão do
 * Desktop expirou e o play falhava em silêncio. Agora renovamos a permissão e tentamos de novo.
 * O contador zera quando a reprodução volta a ficar pronta ([reset]); falhas seguidas em várias faixas
 * (ex.: ajuste de áudio incompatível) param em vez de pular a fila inteira.
 */
internal class TvPlaybackRecovery {
    private var attempts = 0

    fun reset() { attempts = 0 }

    fun next(failure: TvPlaybackFailure): TvRecoveryAction {
        attempts++
        return when (failure) {
            TvPlaybackFailure.Unauthorized ->
                if (attempts <= 2) TvRecoveryAction.Retry(500L, refreshGrant = true)
                else TvRecoveryAction.GiveUp("A permissão do computador expirou. Conecte o computador novamente nas configurações.")
            TvPlaybackFailure.Network ->
                if (attempts <= NETWORK_BACKOFF_MS.size) TvRecoveryAction.Retry(NETWORK_BACKOFF_MS[attempts - 1], refreshGrant = false)
                else TvRecoveryAction.GiveUp("Sem conexão com o computador. Confira se o Cobre Desktop está ligado e na mesma rede.")
            TvPlaybackFailure.Server, TvPlaybackFailure.Other -> when {
                attempts <= 1 -> TvRecoveryAction.Retry(1_500L, refreshGrant = false)
                attempts <= 3 -> TvRecoveryAction.SkipTrack("Não foi possível tocar esta faixa. Pulando para a próxima.")
                else -> TvRecoveryAction.GiveUp("A reprodução falhou em várias faixas seguidas. Confira o computador, a rede e os ajustes de áudio.")
            }
        }
    }

    companion object {
        private val NETWORK_BACKOFF_MS = longArrayOf(2_000L, 5_000L, 10_000L)
    }
}
