package com.aria.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    class UpToDate(val version: String) : UpdateState()
    class Available(val version: String, val notes: String, val apkUrl: String, val sha256: String?, val size: Long) : UpdateState()
    class Downloading(val version: String, val done: Long, val total: Long) : UpdateState()
    class Ready(val version: String, val file: File, val verified: Boolean) : UpdateState()
    class Error(val msg: String) : UpdateState()
}

/** In-app updater. Reads the public GitHub Releases API (no token), downloads the APK and hands it to the system installer. */
object Updater {
    private const val REPO = "mo12st/Aria"
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)

    fun currentVersion(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"

    private fun parts(v: String) = v.trim().removePrefix("v").split('.', '-').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
    fun isNewer(remote: String, local: String): Boolean {
        val a = parts(remote); val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        setRequestProperty("User-Agent", "Bocchi-updater")
        setRequestProperty("Accept", "application/vnd.github+json")
        connectTimeout = 15000; readTimeout = 30000
        instanceFollowRedirects = true
    }

    suspend fun check(ctx: Context) {
        state = UpdateState.Checking
        state = withContext(Dispatchers.IO) {
            try {
                // List releases and take the highest version tag (x.y.z). Other releases (plugin packs, etc.) are ignored.
                val c = open("https://api.github.com/repos/$REPO/releases?per_page=30")
                if (c.responseCode != 200) return@withContext UpdateState.Error("GitHub answered ${c.responseCode}")
                val arr = org.json.JSONArray(c.inputStream.bufferedReader().readText())
                val tagRe = Regex("^v?\\d+\\.\\d+\\.\\d+$")
                var j: JSONObject? = null
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    if (r.optBoolean("draft") || r.optBoolean("prerelease") || !tagRe.matches(r.optString("tag_name"))) continue
                    if (j == null || isNewer(r.getString("tag_name"), j.getString("tag_name"))) j = r
                }
                if (j == null) return@withContext UpdateState.UpToDate(currentVersion(ctx))
                val tag = j.getString("tag_name").removePrefix("v")
                val body = j.optString("body", "")
                val assets = j.getJSONArray("assets")
                var apk: JSONObject? = null; var shaUrl: String? = null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i); val n = a.getString("name")
                    if (n.endsWith(".apk")) apk = a else if (n.endsWith(".sha256")) shaUrl = a.getString("browser_download_url")
                }
                if (!isNewer(tag, currentVersion(ctx))) return@withContext UpdateState.UpToDate(currentVersion(ctx))
                if (apk == null) return@withContext UpdateState.Error("The release has no APK file")
                var sha: String? = Regex("SHA-?256:?\\s*([0-9a-fA-F]{64})").find(body)?.groupValues?.get(1)
                if (sha == null && shaUrl != null) {
                    sha = try { Regex("[0-9a-fA-F]{64}").find(open(shaUrl).inputStream.bufferedReader().readText())?.value } catch (_: Exception) { null }
                }
                UpdateState.Available(tag, body.replace(Regex("(?im)^\\s*SHA-?256:.*$"), "").trim(), apk.getString("browser_download_url"), sha?.lowercase(), apk.optLong("size"))
            } catch (e: Exception) {
                UpdateState.Error(e.message ?: "No connection")
            }
        }
    }

    suspend fun download(ctx: Context, a: UpdateState.Available) {
        state = UpdateState.Downloading(a.version, 0, a.size)
        state = withContext(Dispatchers.IO) {
            try {
                val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val f = File(dir, "Bocchi-${a.version}.apk")
                val c = open(a.apkUrl)
                if (c.responseCode != 200) return@withContext UpdateState.Error("Download failed (${c.responseCode})")
                val total = c.contentLengthLong.takeIf { it > 0 } ?: a.size
                val md = MessageDigest.getInstance("SHA-256")
                var done = 0L; var last = 0L
                c.inputStream.use { ins -> f.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf); if (n < 0) break
                        out.write(buf, 0, n); md.update(buf, 0, n); done += n
                        if (done - last > 512 * 1024) { last = done; state = UpdateState.Downloading(a.version, done, total) }
                    }
                } }
                val hex = md.digest().joinToString("") { "%02x".format(it) }
                if (a.sha256 != null && a.sha256 != hex) { f.delete(); return@withContext UpdateState.Error("Checksum mismatch. The file was discarded.") }
                UpdateState.Ready(a.version, f, a.sha256 != null)
            } catch (e: Exception) {
                UpdateState.Error(e.message ?: "Download failed")
            }
        }
    }

    /** Returns false when the user must first allow installs from this app (a system screen is opened). */
    fun install(ctx: Context, f: File): Boolean {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}
