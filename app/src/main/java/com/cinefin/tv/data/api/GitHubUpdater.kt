package com.cinefin.tv.data.api

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val version: String,
    val releaseNotes: String,
    val apkUrl: String?,
    val apkSizeBytes: Long,
    val isNewer: Boolean
)

object GitHubUpdater {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/bjlv00/cinefin-tv/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkLatestRelease(currentVersion: String): Result<AppReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(LATEST_RELEASE_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Cinefin-TV/$currentVersion")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("GitHub HTTP ${resp.code}")
                    }
                    val body = resp.body?.string() ?: throw IllegalStateException("Respuesta vacía")
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name").trim()
                    val remoteVer = tag.removePrefix("v").removePrefix("V").trim()
                    val notes = json.optString("body").trim()

                    var apkUrl: String? = null
                    var apkSize = 0L
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    AppReleaseInfo(
                        tagName = tag.ifBlank { "v$remoteVer" },
                        version = remoteVer,
                        releaseNotes = notes,
                        apkUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        isNewer = isVersionNewer(remoteVer, currentVersion)
                    )
                }
            }
        }

    fun isVersionNewer(remote: String, current: String): Boolean {
        val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        fileName: String = "cinefin-tv-update.apk",
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
            val target = File(updatesDir, fileName)

            val req = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "Cinefin-TV")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Descarga fallida (HTTP ${resp.code})")
                }
                val body = resp.body ?: throw IllegalStateException("Archivo vacío")
                val total = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                        output.flush()
                    }
                }
                withContext(Dispatchers.Main) { onProgress(100) }
                target
            }
        }
    }

    /**
     * Launches the Android package installer for the downloaded APK.
     * Returns false if unknown-sources permission must be granted first on Android 8+.
     */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settingsIntent) }
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}
