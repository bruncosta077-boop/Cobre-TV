package app.cobre.tv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local-only listening log; it stores track metadata, never media, tokens, or file paths. */
internal class TvListeningHistory(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("cobre-tv-listening-history", Context.MODE_PRIVATE)

    fun read(): List<TvListenRecord> = runCatching {
        val array = JSONArray(preferences.getString(KEY_EVENTS, "[]"))
        buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                add(TvListenRecord(
                    title = row.optString("title"),
                    artist = row.optString("artist"),
                    album = row.optString("album"),
                    playedAtMs = row.optLong("playedAtMs"),
                    listenedMs = row.optLong("listenedMs").coerceAtLeast(0L),
                ))
            }
        }
    }.getOrDefault(emptyList())

    fun record(event: TvListenRecord) {
        if (event.listenedMs < MIN_LISTEN_MS || event.title.isBlank() || event.artist.isBlank()) return
        val rows = JSONArray()
        read().takeLast(MAX_EVENTS - 1).forEach { rows.put(it.toJson()) }
        rows.put(event.toJson())
        preferences.edit().putString(KEY_EVENTS, rows.toString()).apply()
        revision++
    }

    private fun TvListenRecord.toJson() = JSONObject()
        .put("title", title.take(256))
        .put("artist", artist.take(256))
        .put("album", album.take(256))
        .put("playedAtMs", playedAtMs)
        .put("listenedMs", listenedMs.coerceAtMost(24 * 60 * 60 * 1000L))

    companion object {
        const val MIN_LISTEN_MS = 30_000L
        private const val KEY_EVENTS = "events-json"
        private const val MAX_EVENTS = 2_000
        @Volatile var revision: Int = 0
            private set
    }
}

internal data class TvListenRecord(
    val title: String,
    val artist: String,
    val album: String,
    val playedAtMs: Long,
    val listenedMs: Long,
)

internal data class TvReplayRank(val name: String, val artist: String, val plays: Int)

internal data class TvReplaySummary(
    val plays: Int,
    val listeningMinutes: Long,
    val artists: List<TvReplayRank>,
    val albums: List<TvReplayRank>,
    val tracks: List<TvReplayRank>,
)

internal fun buildTvReplay(records: List<TvListenRecord>, year: Int): TvReplaySummary {
    val yearRecords = records.filter { record ->
        record.listenedMs >= TvListeningHistory.MIN_LISTEN_MS &&
        java.util.Calendar.getInstance().apply { timeInMillis = record.playedAtMs }.get(java.util.Calendar.YEAR) == year
    }
    fun rank(keyOf: (TvListenRecord) -> String, artistOf: (TvListenRecord) -> String = { "" }): List<TvReplayRank> =
        yearRecords.groupBy { keyOf(it).trim().lowercase() to artistOf(it).trim().lowercase() }.mapNotNull { (_, group) ->
            val representative = group.firstOrNull { keyOf(it).isNotBlank() } ?: return@mapNotNull null
            TvReplayRank(keyOf(representative), artistOf(representative), group.size)
        }.sortedWith(compareByDescending<TvReplayRank> { it.plays }.thenBy { it.name.lowercase() }).take(5)

    return TvReplaySummary(
        plays = yearRecords.size,
        listeningMinutes = yearRecords.sumOf { it.listenedMs } / 60_000L,
        artists = rank({ it.artist }),
        albums = rank({ it.album }, { it.artist }),
        tracks = rank({ it.title }, { it.artist }),
    )
}
