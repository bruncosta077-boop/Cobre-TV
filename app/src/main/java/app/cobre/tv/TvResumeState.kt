package app.cobre.tv

import org.json.JSONArray
import org.json.JSONObject

/** Fila e posição salvas para o "continuar de onde parou". Guarda só ids de faixa, nunca caminhos ou tokens. */
internal data class TvResumeState(
    val trackIds: List<Int>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int,
)

internal object TvResumeCodec {
    const val MAX_QUEUE = 500

    /** Monta o estado a salvar; filas maiores que [MAX_QUEUE] são recortadas ao redor da faixa atual. */
    fun build(
        queueIds: List<Int>,
        currentId: Int?,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: Int,
    ): TvResumeState? {
        if (queueIds.isEmpty() || currentId == null) return null
        val currentIndex = queueIds.indexOf(currentId)
        if (currentIndex < 0) return null
        val start = if (queueIds.size <= MAX_QUEUE) 0 else (currentIndex - MAX_QUEUE / 4).coerceIn(0, queueIds.size - MAX_QUEUE)
        val window = queueIds.subList(start, minOf(queueIds.size, start + MAX_QUEUE))
        return TvResumeState(window, currentIndex - start, positionMs.coerceAtLeast(0L), shuffle, repeatMode)
    }

    fun encode(state: TvResumeState): String = JSONObject()
        .put("v", 1)
        .put("ids", JSONArray(state.trackIds))
        .put("index", state.index)
        .put("positionMs", state.positionMs)
        .put("shuffle", state.shuffle)
        .put("repeat", state.repeatMode)
        .toString()

    fun decode(json: String?): TvResumeState? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            if (root.optInt("v") != 1) return null
            val array = root.getJSONArray("ids")
            val ids = buildList { for (i in 0 until minOf(array.length(), MAX_QUEUE)) add(array.getInt(i)) }
            if (ids.isEmpty()) return null
            TvResumeState(
                trackIds = ids,
                index = root.optInt("index").coerceIn(0, ids.size - 1),
                positionMs = root.optLong("positionMs").coerceAtLeast(0L),
                shuffle = root.optBoolean("shuffle"),
                repeatMode = root.optInt("repeat").coerceIn(0, 2),
            )
        }.getOrNull()
    }
}
