package com.qalam.booxplanner.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.qalam.booxplanner.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String = ""
) {
    fun isNewerThan(currentCode: Int, currentName: String): Boolean {
        if (versionCode > 0) return versionCode > currentCode
        return compareSemVer(versionName, currentName) > 0
    }

    companion object {
        fun compareSemVer(a: String, b: String): Int {
            val pa = a.trim().removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val pb = b.trim().removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(pa.size, pb.size)
            for (i in 0 until maxLen) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}

/**
 * In-app self-updater supporting:
 * 1. Direct JSON update manifest URL: {"versionCode": 3, "versionName": "1.2.0", "apkUrl": "https://...", "changelog": "..."}
 * 2. GitHub Releases API URL (https://api.github.com/repos/<owner>/<repo>/releases/latest) — automatically picks the .apk asset.
 * 3. Direct APK download URL (ending with .apk).
 * 4. Local APK file installation via Storage Access Framework + FileProvider (preserves all SQLite data in-place).
 */
class AppUpdater {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkForUpdate(updateUrl: String): Result<UpdateReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = updateUrl.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Please enter a valid http(s) Update URL (JSON manifest, GitHub release API, or direct .apk link)."
            }

            // Direct .apk URL shortcut
            if (trimmed.substringBefore('?').endsWith(".apk", ignoreCase = true)) {
                return@runCatching UpdateReleaseInfo(
                    versionCode = BuildConfig.VERSION_CODE + 1,
                    versionName = "Latest APK",
                    apkUrl = trimmed,
                    changelog = "Direct APK download"
                )
            }

            val separator = if (trimmed.contains("?")) "&" else "?"
            val cacheBustedUrl = if (trimmed.contains("raw.githubusercontent.com", ignoreCase = true)) {
                "$trimmed${separator}_t=${System.currentTimeMillis()}"
            } else {
                trimmed
            }

            val req = Request.Builder()
                .url(cacheBustedUrl)
                .header("Accept", "application/json, application/vnd.github+json")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .header("User-Agent", "QalamPlanner/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Update server returned HTTP ${resp.code}")
                }
                resp.body?.string().orEmpty()
            }
            parseReleaseJson(body)
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val outFile = File(updatesDir, "qalam_planner_update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl.trim())
                .header("User-Agent", "QalamPlanner/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("APK download failed (HTTP ${resp.code})")
                }
                val body = resp.body ?: throw IllegalStateException("Empty APK response body")
                val total = body.contentLength()
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read < 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
            require(outFile.exists() && outFile.length() > 100_000L) {
                "Downloaded file does not look like a valid APK."
            }
            outFile
        }
    }

    suspend fun copyLocalApkToCache(context: Context, sourceUri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val outFile = File(updatesDir, "qalam_planner_local_update.apk")
            if (outFile.exists()) outFile.delete()
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not open selected APK file.")
            require(outFile.exists() && outFile.length() > 100_000L) {
                "Selected file is not a valid APK."
            }
            outFile
        }
    }

    /**
     * Launches Android's system package installer for [apkFile].
     * Returns false if the user must first enable "Install unknown apps" permission (settings opened automatically).
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    companion object {
        fun parseReleaseJson(jsonStr: String): UpdateReleaseInfo {
            val obj = JSONObject(jsonStr.trim())

            // Format 1: Custom JSON manifest { versionCode, versionName, apkUrl, changelog }
            if (obj.has("apkUrl") || obj.has("apk_url")) {
                val url = obj.optString("apkUrl", "").ifBlank { obj.optString("apk_url", "") }.trim()
                require(url.isNotBlank()) { "Update manifest is missing apkUrl." }
                return UpdateReleaseInfo(
                    versionCode = obj.optInt("versionCode", obj.optInt("version_code", 0)),
                    versionName = obj.optString("versionName", obj.optString("version_name", "New Version")),
                    apkUrl = url,
                    changelog = obj.optString("changelog", obj.optString("notes", "")).trim()
                )
            }

            // Format 2: GitHub Releases API (/releases/latest)
            if (obj.has("tag_name") && obj.has("assets")) {
                val tag = obj.optString("tag_name", "").trim()
                val body = obj.optString("body", "").trim()
                val assets = obj.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "")
                        val dl = a.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                            apkUrl = dl
                            break
                        }
                    }
                }
                require(apkUrl.isNotBlank()) { "No .apk asset found in GitHub release $tag." }
                return UpdateReleaseInfo(
                    versionCode = 0,
                    versionName = tag.removePrefix("v").removePrefix("V"),
                    apkUrl = apkUrl,
                    changelog = body
                )
            }

            throw IllegalStateException("Unrecognized update JSON format.")
        }
    }
}
