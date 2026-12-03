package app.cobre.tv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

internal class TvUpdateManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("cobre-tv-updates", Context.MODE_PRIVATE)
    private val updateDir get() = File(context.cacheDir, "cobre-tv-update")

    suspend fun check(force: Boolean = false): TvUpdate? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("checked", 0L) in 0 until CHECK_INTERVAL_MS) return@withContext cached()
        val origin = URI(TV_RELEASES_API)
        val connection = open(origin, "application/vnd.github+json")
        try {
            check(connection.responseCode == 200) { "O GitHub respondeu HTTP ${connection.responseCode}." }
            val content = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(output.size() + count <= MAX_RELEASE_LIST_BYTES) { "Lista de versões acima do limite." }
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }
            val update = selectTvUpdate(JSONArray(content), BuildConfig.VERSION_NAME)
            prefs.edit().putLong("checked", now).apply {
                if (update == null) remove("version").remove("notes").remove("digest").remove("size")
                else putString("version", update.version).putString("notes", update.notes)
                    .putString("digest", "sha256:${update.sha256}").putLong("size", update.bytes)
            }.apply()
            update
        } finally {
            connection.disconnect()
        }
    }

    fun cached(): TvUpdate? {
        val update = tvUpdateRecord(prefs.getString("version", "").orEmpty(), prefs.getString("notes", "").orEmpty(),
            prefs.getString("digest", "").orEmpty(), prefs.getLong("size", 0)) ?: return null
        return update.takeIf { compareTvVersions(it.version, BuildConfig.VERSION_NAME) > 0 }
    }

    suspend fun download(update: TvUpdate, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        check(updateDir.isDirectory || updateDir.mkdirs()) { "Não consegui preparar o cache da atualização." }
        updateDir.listFiles()?.filter { it.isFile && (it.extension == "apk" || it.extension == "part") }?.forEach { it.delete() }
        requireFreeSpace(update.bytes * 2 + INSTALL_RESERVE_BYTES)
        val partial = File.createTempFile("cobre-tv-preparando-", ".apk", updateDir)
        val dest = File(updateDir, "Cobre-TV-${update.version}.apk")
        try {
            val connection = openAsset(URI(update.downloadUrl))
            try {
                val expected = update.bytes
                val length = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                check(length <= 0L || length == expected) { "O tamanho do APK mudou. Busque atualizações de novo." }
                val digest = MessageDigest.getInstance("SHA-256")
                var received = 0L
                var lastPercent = -1
                connection.inputStream.use { input ->
                    partial.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            received += count
                            check(received <= expected) { "O APK ultrapassou o tamanho publicado." }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            val percent = (received * 100 / expected).toInt().coerceAtMost(99)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                check(received == expected && hash == update.sha256) { "O arquivo baixado não passou na verificação de integridade." }
            } finally { connection.disconnect() }
            verifyPackage(partial, update.version)
            requireFreeSpace(update.bytes + INSTALL_RESERVE_BYTES)
            check(partial.renameTo(dest)) { "Não consegui preparar o APK." }
            onProgress(100)
            dest
        } finally { partial.delete() }
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(apk: File, version: String) {
        val manager = context.packageManager
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val installed = manager.getPackageInfo(context.packageName, flag)
        val archive = manager.getPackageArchiveInfo(apk.absolutePath, flag)
            ?: error("O arquivo baixado não é um APK válido.")
        check(archive.packageName == context.packageName && archive.versionName == version) {
            "O pacote ou a versão do APK não corresponde à publicação."
        }
        val newer = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode > installed.longVersionCode
            else archive.versionCode > installed.versionCode
        check(newer) { "O APK não é mais recente que o instalado." }
        val signedBy = signerSet(archive)
        check(signedBy.isNotEmpty() && signedBy == signerSet(installed)) {
            "A assinatura do APK é diferente da instalada. Seus dados foram preservados."
        }
    }

    @Suppress("DEPRECATION")
    private fun signerSet(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        return signatures.orEmpty().map { it.toCharsString() }.toSet()
    }

    fun canInstall(): Boolean = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun permissionIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    @Suppress("DEPRECATION")
    fun installerIntent(apk: File): Intent {
        check(apk.isFile && apk.parentFile == updateDir) { "O APK saiu do cache. Baixe novamente." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.update-files", apk)
        return Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun shownUpdateVersion(): String? = prefs.getString("shown_update_version", null)

    fun rememberUpdateNotice(version: String) {
        prefs.edit().putString("shown_update_version", version).apply()
    }

    fun rememberNotes(update: TvUpdate) {
        prefs.edit().putString("pending_version", update.version).putString("pending_notes", update.notes).apply()
    }

    fun notesOnLaunch(): String? {
        val seen = prefs.getString("seen_version", null)
        val pending = prefs.getString("pending_version", null) == BuildConfig.VERSION_NAME
        if (!pending && seen == BuildConfig.VERSION_NAME) return null
        if (!pending && seen == null && !updatedExistingInstall()) {
            markCurrentNotesSeen()
            return null
        }
        return if (pending) prefs.getString("pending_notes", "").orEmpty().ifBlank { BuildConfig.RELEASE_NOTES }
            else BuildConfig.RELEASE_NOTES
    }

    @Suppress("DEPRECATION")
    private fun updatedExistingInstall(): Boolean = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.lastUpdateTime > info.firstInstallTime
    }.getOrDefault(false)

    fun markCurrentNotesSeen() {
        prefs.edit().putString("seen_version", BuildConfig.VERSION_NAME).apply {
            if (prefs.getString("pending_version", null) == BuildConfig.VERSION_NAME) remove("pending_version").remove("pending_notes")
        }.apply()
    }

    private fun requireFreeSpace(needed: Long) {
        val available = StatFs(updateDir.absolutePath).availableBytes
        check(available >= needed) { "Libere ${(needed - available + 1_048_575) / 1_048_576} MB na TV para atualizar." }
    }

    private fun openAsset(initial: URI): HttpURLConnection {
        var target = initial
        repeat(5) {
            check(trustedTvAssetLocation(target)) { "O download apontou para um endereço inesperado." }
            val connection = open(target, "application/octet-stream")
            try {
                val code = connection.responseCode
                if (code == 200) return connection
                check(code in REDIRECTS) { "Não consegui baixar o APK (HTTP $code)." }
                val to = connection.getHeaderField("Location") ?: error("Redirecionamento sem destino.")
                target = target.resolve(to)
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
            connection.disconnect()
        }
        error("O GitHub redirecionou o download muitas vezes.")
    }

    private fun open(url: URI, accept: String) = (url.toURL().openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("Accept", accept)
        setRequestProperty("User-Agent", "Cobre-TV/${BuildConfig.VERSION_NAME}")
    }

    companion object {
        private const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1_000
        private const val MAX_RELEASE_LIST_BYTES = 2 * 1024 * 1024
        private const val INSTALL_RESERVE_BYTES = 32L * 1024 * 1024
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
