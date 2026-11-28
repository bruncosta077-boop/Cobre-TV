package app.cobre.tv

import java.net.URLEncoder

/** A short-lived, credential-free QR for approving this TV in the authenticated Mobile app. */
object TvPairingQr {
    fun create(serverUrl: String, userCode: String, expiresAt: Long): String {
        val server = TvNetworkEndpoint.normalize(serverUrl, "Cobre Server")
        require(server.isNotBlank()) { "Configure primeiro o endereço do Cobre Server." }
        require(userCode.matches(Regex("[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}"))) { "Código de pareamento inválido." }
        require(expiresAt > System.currentTimeMillis()) { "O código de pareamento expirou." }
        return "cobre://tv-pair?v=1&server=${encode(server)}&code=$userCode&expires=$expiresAt"
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
