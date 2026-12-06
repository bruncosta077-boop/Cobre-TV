package app.cobre.tv

import java.net.URI

/** Allows cleartext HTTP only on a private LAN or inside a Tailscale tailnet. */
internal object TvNetworkEndpoint {
    fun normalizeServer(raw: String): String = normalizeWithDefaultPort(raw, "Cobre Server", 8080)

    fun normalizeDesktop(raw: String): String = normalizeWithDefaultPort(raw, "Cobre Desktop", 8787)

    fun usesTailscale(origin: String): Boolean {
        val host = runCatching { URI(origin).host?.lowercase()?.trimEnd('.') }.getOrNull() ?: return false
        return isTailscaleIpv4(host) || isTailscaleMagicDns(host)
    }

    fun tailscaleOrigins(rawHost: String): Pair<String, String> {
        val host = rawHost.trim().lowercase().trimEnd('.')
        require(host.isNotBlank() && !host.contains("://") && !host.contains('/') && !host.contains('@') && !host.contains('?') && !host.contains('#')) {
            "Informe somente o IP 100.x ou o nome MagicDNS do Tailscale."
        }
        require(isTailscaleIpv4(host) || isTailscaleMagicDns(host)) {
            "Este endereço não parece ser do Tailscale. Use o IP 100.x ou o nome terminado em .ts.net."
        }
        return "http://$host:8080" to "http://$host:8787"
    }

    fun normalize(raw: String, serviceName: String): String {
        val value = raw.trim().trimEnd('/')
        if (value.isBlank()) return ""
        val uri = runCatching { URI(value) }
            .getOrElse { throw IllegalArgumentException("Endereço do $serviceName inválido.") }
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()?.trimEnd('.').orEmpty()
        if (scheme !in setOf("http", "https") || host.isBlank() ||
            uri.userInfo != null || uri.query != null || uri.fragment != null ||
            uri.rawPath !in listOf("", "/") || (uri.port != -1 && uri.port !in 1..65535)
        ) {
            throw IllegalArgumentException("Informe somente o endereço base do $serviceName.")
        }
        if (scheme == "http" && !isAllowedHttpHost(host)) {
            throw IllegalArgumentException("Por segurança, HTTP só é aceito na rede local ou pela VPN Tailscale.")
        }
        return value
    }

    private fun normalizeWithDefaultPort(raw: String, serviceName: String, defaultPort: Int): String {
        val value = normalize(raw, serviceName)
        if (value.isBlank()) return value
        val uri = URI(value)
        if (uri.scheme.equals("http", ignoreCase = true) && uri.port == -1) return "$value:$defaultPort"
        return value
    }

    internal fun isAllowedHttpHost(host: String): Boolean =
        isPrivateIpv4(host) || isTailscaleIpv4(host) || isTailscaleMagicDns(host)

    private fun isPrivateIpv4(host: String): Boolean {
        val octets = host.split('.').map { it.toIntOrNull() ?: return false }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        val (a, b) = octets
        return a == 10 || a == 127 || (a == 192 && b == 168) ||
            (a == 172 && b in 16..31) || (a == 169 && b == 254)
    }

    private fun isTailscaleIpv4(host: String): Boolean {
        val octets = host.split('.').map { it.toIntOrNull() ?: return false }
        return octets.size == 4 && octets.all { it in 0..255 } &&
            octets[0] == 100 && octets[1] in 64..127
    }

    private fun isTailscaleMagicDns(host: String): Boolean =
        host.endsWith(".ts.net") && MAGIC_DNS.matches(host)

    private val MAGIC_DNS = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\\.ts\\.net$")
}
