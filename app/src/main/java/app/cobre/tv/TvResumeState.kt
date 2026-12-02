package app.cobre.tv

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal const val TV_RESUME_SCOPE_KEY = "app.cobre.tv.library"

internal fun tvResumeScope(hostId: String?, email: String): String? {
    if (hostId.isNullOrBlank() || email.isBlank()) return null
    return MessageDigest.getInstance("SHA-256")
        .digest((hostId.lowercase() + "\n" + email.trim().lowercase()).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

/** Fila e posição salvas para o "continuar de onde parou". Guarda só ids de faixa, nunca caminhos ou tokens. */
internal data class TvResumeState(
    val trackIds: List<Int>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int,
    val libraryScope: String? = null,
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
        libraryScope: String? = null,
    ): TvResumeState? {
        if (queueIds.isEmpty() || currentId == null) return null
        val currentIndex = queueIds.indexOf(currentId)
        if (currentIndex < 0) return null
        val start = if (queueIds.size <= MAX_QUEUE) 0 else (currentIndex - MAX_QUEUE / 4).coerceIn(0, queueIds.size - MAX_QUEUE)
        val window = queueIds.subList(start, minOf(queueIds.size, start + MAX_QUEUE))
        return TvResumeState(window, currentIndex - start, positionMs.coerceAtLeast(0L), shuffle, repeatMode, libraryScope)
    }

    fun encode(state: TvResumeState): String = JSONObject()
        .put("v", if (state.libraryScope == null) 1 else 2)
        .put("libraryScope", state.libraryScope)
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
            val version = root.optInt("v")
            if (version !in 1..2) return null
            val scope = root.optString("libraryScope", "").takeIf { version == 2 && it.matches(Regex("[a-f0-9]{64}")) }
            if (version == 2 && scope == null) return null
            val array = root.getJSONArray("ids")
            val ids = buildList { for (i in 0 until minOf(array.length(), MAX_QUEUE)) add(array.getInt(i)) }
            if (ids.isEmpty()) return null
            TvResumeState(
                trackIds = ids,
                index = root.optInt("index").coerceIn(0, ids.size - 1),
                positionMs = root.optLong("positionMs").coerceAtLeast(0L),
                shuffle = root.optBoolean("shuffle"),
                repeatMode = root.optInt("repeat").coerceIn(0, 2),
                libraryScope = scope,
            )
        }.getOrNull()
    }
}
