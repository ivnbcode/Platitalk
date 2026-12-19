package com.platitalk.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.platitalk.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String,
    val sha256: String? = null
)

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object OfflineOrError : UpdateCheckResult
}

@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val MANIFEST_URL =
            "https://raw.githubusercontent.com/ivnbcode/Platitalk/main/releases/latest.json"
        private const val CONNECT_TIMEOUT_MS = 6_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MAX_REDIRECTS = 5
        private const val MAX_APK_BYTES = 100L * 1024L * 1024L // 100 MB ceiling

        private val INT_FIELD_REGEX_TEMPLATE = """"%s"\s*:\s*(\d+)"""
        private val STRING_FIELD_REGEX_TEMPLATE = """"%s"\s*:\s*"((?:\\.|[^"\\])*)""""
        private val SHA256_HEX_REGEX = Regex("^[a-fA-F0-9]{64}$")

        private val TRUSTED_EXACT_HOSTS = setOf(
            "github.com",
            "raw.githubusercontent.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

        internal fun isTrustedUpdateUrl(urlString: String): Boolean {
            val uri = runCatching { URI(urlString) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase() ?: return false
            return host in TRUSTED_EXACT_HOSTS ||
                host.endsWith(".githubusercontent.com") ||
                host.endsWith(".github.com")
        }

        internal fun parseManifestJson(rawJson: String): UpdateInfo? {
            val trimmed = rawJson.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null

            val versionCode = Regex(INT_FIELD_REGEX_TEMPLATE.format("versionCode"))
                .find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val versionName = extractStringField(trimmed, "versionName").trim()
            val apkUrl = extractStringField(trimmed, "apkUrl").trim()
            val changelog = extractStringField(trimmed, "changelog").trim()
            val rawSha256 = extractStringField(trimmed, "sha256").trim()

            if (rawSha256.isNotEmpty() && !SHA256_HEX_REGEX.matches(rawSha256)) {
                return null
            }

            return if (versionCode <= 0 || versionName.isEmpty() || !isTrustedUpdateUrl(apkUrl)) {
                null
            } else {
                UpdateInfo(
                    versionCode = versionCode,
                    versionName = versionName,
                    apkUrl = apkUrl,
                    changelog = changelog.ifEmpty { "Mejoras de rendimiento y correcciones." },
                    sha256 = rawSha256.lowercase().ifEmpty { null }
                )
            }
        }

        private fun extractStringField(json: String, field: String): String {
            val raw = Regex(STRING_FIELD_REGEX_TEMPLATE.format(field))
                .find(json)?.groupValues?.get(1) ?: return ""
            return raw
                .replace("\\n", "\n")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\/", "/")
        }

        internal fun isNewerVersion(remote: UpdateInfo, currentVersionCode: Int): Boolean =
            remote.versionCode > currentVersionCode

        internal fun computeSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConnectionWithRedirects(MANIFEST_URL)
            try {
                if (conn.responseCode !in 200..299) {
                    return@withContext UpdateCheckResult.OfflineOrError
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val remote = parseManifestJson(body) ?: return@withContext UpdateCheckResult.OfflineOrError
                if (isNewerVersion(remote, currentVersionCode)) {
                    UpdateCheckResult.Available(remote)
                } else {
                    UpdateCheckResult.UpToDate
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            UpdateCheckResult.OfflineOrError
        }
    }

    suspend fun downloadApk(
        info: UpdateInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isTrustedUpdateUrl(info.apkUrl)) {
                error("Origen de actualización no confiable")
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Remove older cached APKs to keep storage lean
            updatesDir.listFiles()?.forEach { it.delete() }

            val safeVersion = info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(updatesDir, "platitalk-v$safeVersion.apk")
            val tempFile = File(updatesDir, "platitalk-v$safeVersion.apk.part")

            val conn = openConnectionWithRedirects(info.apkUrl, readTimeoutMs = 30_000)
            try {
                if (conn.responseCode !in 200..299) {
                    error("El servidor respondió HTTP ${conn.responseCode}")
                }
                val totalBytes = conn.contentLengthLong
                if (totalBytes > MAX_APK_BYTES) {
                    error("El archivo APK excede el tamaño máximo permitido")
                }
                var downloaded = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read = input.read(buffer)
                        while (read >= 0) {
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                error("El archivo APK excede el tamaño máximo permitido")
                            }
                            output.write(buffer, 0, read)
                            val fraction = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            onProgress(fraction, downloaded, totalBytes)
                            read = input.read(buffer)
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            // Basic integrity check: APK is a ZIP archive starting with 'P' 'K'
            if (!tempFile.exists() || tempFile.length() < 100_000L || !hasZipMagicHeader(tempFile)) {
                tempFile.delete()
                error("El archivo descargado no es un APK válido")
            }

            // Cryptographic integrity check when manifest provides SHA-256
            val expectedSha = info.sha256
            if (!expectedSha.isNullOrBlank()) {
                val actualSha = computeSha256(tempFile)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    tempFile.delete()
                    error("La verificación de integridad (SHA-256) del APK falló")
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createInstallApkIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun hasZipMagicHeader(file: File): Boolean {
        val header = ByteArray(2)
        val count = file.inputStream().use { it.read(header) }
        return count == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
    }

    private fun openConnectionWithRedirects(
        urlString: String,
        readTimeoutMs: Int = READ_TIMEOUT_MS
    ): HttpURLConnection {
        var currentUrl = urlString
        repeat(MAX_REDIRECTS) {
            if (!isTrustedUpdateUrl(currentUrl)) {
                error("Se bloqueó una redirección hacia un origen no confiable")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "Platitalk/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) error("Redirección sin destino")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("Demasiadas redirecciones al conectar con el servidor")
    }
}
