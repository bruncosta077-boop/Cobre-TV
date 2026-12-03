package app.cobre.tv

import org.json.JSONObject
import java.io.Reader

internal fun readTvSettingsBackup(reader: Reader): JSONObject {
    val buffer = CharArray(8192)
    val content = StringBuilder()
    while (true) {
        val count = reader.read(buffer)
        if (count < 0) break
        require(content.length + count <= 2 * 1024 * 1024) { "Este backup excede 2 milhões de caracteres." }
        content.append(buffer, 0, count)
    }
    val backup = JSONObject(content.toString())
    require(backup.optString("format") == "cobre-tv-settings" && backup.optInt("schema") == 1) {
        "Este arquivo não é um backup compatível do Cobre TV."
    }
    return backup
}

internal data class TvRestoredAddresses(val server: String?, val desktop: String?, val retainedPairing: Boolean)

internal fun tvRestoredAddresses(backup: JSONObject, currentServer: String, currentDesktop: String, connected: Boolean): TvRestoredAddresses {
    val server = backup.optString("serverAddress").takeIf(String::isNotBlank)?.let(TvNetworkEndpoint::normalizeServer)
    val desktop = backup.optString("desktopAddress").takeIf(String::isNotBlank)?.let(TvNetworkEndpoint::normalizeDesktop)
    val changedServer = server != null && server != currentServer
    val changedDesktop = desktop != null && desktop != currentDesktop
    return TvRestoredAddresses(
        server.takeIf { changedServer && !connected },
        desktop.takeIf { changedDesktop && !connected },
        retainedPairing = connected && (changedServer || changedDesktop),
    )
}
