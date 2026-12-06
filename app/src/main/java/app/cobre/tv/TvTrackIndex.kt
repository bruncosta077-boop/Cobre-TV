package app.cobre.tv

/**
 * Índices para achar a faixa atual pelo `mediaId` do Media3. Assim a TV continua certa mesmo depois de
 * mover/remover itens da fila, de trocar o player ao aplicar o EQ ou de reabrir o app com a música tocando.
 */
internal class TvTrackIndex(
    private val trackById: Map<Int, DesktopTrack>,
    private val coverTrackIdByTrackId: Map<Int, Int>,
    private val releaseYearByCoverId: Map<Int, Int>,
) {
    fun track(mediaId: String?): DesktopTrack? = mediaId?.toIntOrNull()?.let { trackById[it] }
    fun track(id: Int): DesktopTrack? = trackById[id]

    /** Todas as faixas de um álbum usam a capa da primeira faixa: uma imagem baixada, não uma por faixa. */
    fun coverTrackIdFor(track: DesktopTrack): Int = coverTrackIdByTrackId[track.id] ?: track.id

    fun releaseYearFor(track: DesktopTrack): Int? =
        releaseYearByCoverId[coverTrackIdFor(track)] ?: track.year.takeIf { it in 1000..9999 }
}

internal fun buildTrackIndex(albums: List<DesktopAlbum>): TvTrackIndex {
    val tracks = HashMap<Int, DesktopTrack>()
    val covers = HashMap<Int, Int>()
    val releaseYears = HashMap<Int, Int>()
    for (album in albums) {
        val cover = album.coverTrackId
        albumYear(album)?.let { releaseYears[cover] = it }
        for (track in album.tracks) {
            tracks[track.id] = track
            covers[track.id] = cover
        }
    }
    return TvTrackIndex(tracks, covers, releaseYears)
}

/** Maior fator (potência de 2) de redução que ainda deixa o lado maior com pelo menos [targetPixels]. */
internal fun coverSampleSize(longestSide: Int, targetPixels: Int): Int {
    if (longestSide <= 0 || targetPixels <= 0) return 1
    var sample = 1
    while (longestSide / (sample * 2) >= targetPixels) sample *= 2
    return sample
}
