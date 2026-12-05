package app.cobre.tv

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource

internal enum class PlaybackFailure(val wireCode: String, val message: String) {
    Network("network", "Conexão com o computador interrompida."),
    Expired("authorization", "O acesso ao computador precisa ser renovado."),
    Denied("authorization", "Verifique a autorização deste aparelho no Desktop."),
    Service("desktop_service", "O serviço de áudio do computador está indisponível."),
    Output("track", "Verifique a saída de áudio da TV."),
    Sharing("authorization", "Confira o compartilhamento no celular."),
    Format("track", "A TV não conseguiu decodificar o áudio desta faixa."),
    Track("track", "Não foi possível reproduzir esta faixa."),
}

internal fun playbackFailure(error: PlaybackException): PlaybackFailure {
    val causes = generateSequence(error.cause) { it.cause }.toList()
    return when {
        causes.any { it is TvPhoneClosed } -> PlaybackFailure.Sharing
        causes.any { it is TvPhoneTrackUnavailable } -> PlaybackFailure.Track
        else -> playbackFailure(error.errorCode, causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()?.responseCode)
    }
}

internal fun playbackFailure(code: Int, status: Int?): PlaybackFailure = when {
    status == 401 -> PlaybackFailure.Expired
    status == 403 -> PlaybackFailure.Denied
    status == 408 || status == 429 || status != null && status in 500..599 -> PlaybackFailure.Service
    status != null -> PlaybackFailure.Track
    code == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
        code == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> PlaybackFailure.Output
    code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
        code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
        code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
        code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
        code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> PlaybackFailure.Format
    code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
        code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
        code == PlaybackException.ERROR_CODE_TIMEOUT -> PlaybackFailure.Network
    else -> PlaybackFailure.Track
}

internal fun recoveryDelay(failure: PlaybackFailure, attempts: Int): Long? = when (failure) {
    PlaybackFailure.Network, PlaybackFailure.Service -> listOf(1_000L, 3_000L, 7_000L, 15_000L).getOrNull(attempts)
    PlaybackFailure.Expired -> listOf(400L, 2_000L, 5_000L).getOrNull(attempts)
    PlaybackFailure.Output -> listOf(500L, 1_500L).getOrNull(attempts)
    PlaybackFailure.Denied, PlaybackFailure.Sharing, PlaybackFailure.Format, PlaybackFailure.Track -> null
}

internal data class TvPlaybackNotice(
    val failure: PlaybackFailure,
    val phone: Boolean,
    val retrying: Boolean,
    val waitingForNetwork: Boolean = false,
) {
    val source: String get() = if (phone) "celular" else "computador"
    val message: String get() = when {
        waitingForNetwork -> "Aguardando a rede para retomar…"
        retrying && failure == PlaybackFailure.Output -> "Restabelecendo a saída de áudio…"
        retrying -> "Reconectando ao $source…"
        phone && failure == PlaybackFailure.Network -> "Conexão com o celular interrompida."
        phone && failure == PlaybackFailure.Service -> "O áudio do celular está indisponível."
        phone && failure in setOf(PlaybackFailure.Expired, PlaybackFailure.Denied) -> PlaybackFailure.Sharing.message
        else -> failure.message
    }
}
