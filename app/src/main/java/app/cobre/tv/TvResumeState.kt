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
    val libraryScopes: List<String> = emptyList(),
    val phoneKeys: List<String?> = emptyList(),
    val vinylSides: List<Int> = emptyList(),
    val vinylTurn: Boolean = false,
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
        currentIndex: Int = queueIds.indexOf(currentId),
        libraryScopes: List<String> = emptyList(),
        phoneKeys: List<String?> = emptyList(),
        vinylSides: List<Int> = emptyList(),
        vinylTurn: Boolean = false,
    ): TvResumeState? {
        if (queueIds.isEmpty() || currentId == null) return null
        if (queueIds.getOrNull(currentIndex) != currentId) return null
        if (libraryScopes.isNotEmpty() && libraryScopes.size != queueIds.size) return null
        if (phoneKeys.isNotEmpty() && (libraryScopes.isEmpty() || phoneKeys.size != queueIds.size)) return null
        if (vinylSides.isNotEmpty() && vinylSides.size != queueIds.size) return null
        val start = if (queueIds.size <= MAX_QUEUE) 0 else (currentIndex - MAX_QUEUE / 4).coerceIn(0, queueIds.size - MAX_QUEUE)
        val end = minOf(queueIds.size, start + MAX_QUEUE)
        return TvResumeState(queueIds.subList(start, end), currentIndex - start, positionMs.coerceAtLeast(0L),
            shuffle, repeatMode, libraryScope, libraryScopes.takeIf { it.isNotEmpty() }?.subList(start, end).orEmpty(),
            phoneKeys.takeIf { it.isNotEmpty() }?.subList(start, end).orEmpty(),
            vinylSides.takeIf { it.any { side -> side > 0 } }?.subList(start, end).orEmpty(),
            vinylTurn && vinylSides.getOrNull(currentIndex) == 2)
    }

    fun encode(state: TvResumeState): String = JSONObject()
        .put("v", if (state.libraryScopes.isNotEmpty()) 3 else if (state.libraryScope == null) 1 else 2)
        .put("libraryScope", state.libraryScope)
        .put("libraryScopes", state.libraryScopes.takeIf { it.isNotEmpty() }?.let(::JSONArray))
        .put("phoneKeys", state.phoneKeys.takeIf { it.any { key -> key != null } }?.let(::JSONArray))
        .put("vinylSides", state.vinylSides.takeIf { it.isNotEmpty() }?.let(::JSONArray))
        .put("vinylTurn", state.vinylTurn)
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
            if (version !in 1..3) return null
            val validScope = Regex("[a-f0-9]{64}")
            val scope = root.optString("libraryScope", "").takeIf { version >= 2 && it.matches(validScope) }
            if (version >= 2 && scope == null) return null
            val array = root.getJSONArray("ids")
            val ids = buildList { for (i in 0 until minOf(array.length(), MAX_QUEUE)) add(array.getInt(i)) }
            if (ids.isEmpty()) return null
            val scopes = if (version == 3) {
                val sources = root.getJSONArray("libraryScopes")
                if (sources.length() != ids.size) return null
                ids.indices.map { sources.getString(it).also { value -> require(value.matches(validScope)) } }
            } else emptyList()
            val keys = root.optJSONArray("phoneKeys")?.let { values ->
                if (version != 3 || values.length() != ids.size) return null
                ids.indices.map { slot ->
                    if (values.isNull(slot)) null else values.getString(slot).also { require(ids[slot] < 0 && it.matches(validScope)) }
                }
            }.orEmpty()
            val sides = root.optJSONArray("vinylSides")?.let { values ->
                if (values.length() != ids.size) return null
                ids.indices.map { values.getInt(it).also { side -> require(side in 0..2) } }
            }.orEmpty()
            val index = root.optInt("index").coerceIn(0, ids.size - 1)
            TvResumeState(
                trackIds = ids,
                index = index,
                positionMs = root.optLong("positionMs").coerceAtLeast(0L),
                shuffle = root.optBoolean("shuffle"),
                repeatMode = root.optInt("repeat").coerceIn(0, 2),
                libraryScope = scope,
                libraryScopes = scopes,
                phoneKeys = keys,
                vinylSides = sides,
                vinylTurn = root.optBoolean("vinylTurn") && sides.getOrNull(index) == 2,
            )
        }.getOrNull()
    }
}
