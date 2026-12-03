package com.aria.player

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Plugin packs are data only: a manifest.json (and for sprites, one PNG sheet) in a zip.
 * Nothing is executed. Types: "sprite" (animated sheet on the seek bar) and "trail" (colored bands behind the progress).
 */
class Pack(val id: String, val name: String, val type: String, val manifest: JSONObject, val dir: File)
class StorePack(val id: String, val name: String, val type: String, val description: String, val url: String, val sha256: String, val bytes: Long)

class SpriteSpec(val sheet: ImageBitmap, val frames: Int, val fps: Int, val fw: Int, val fh: Int)
class TrailSpec(val colors: List<Color>, val thickness: Float, val wave: Float)

object Plugins {
    private const val INDEX = "https://raw.githubusercontent.com/mo12st/Aria/main/plugins/index.json"
    var installed by mutableStateOf<List<Pack>>(emptyList()); private set
    var store by mutableStateOf<List<StorePack>>(emptyList()); private set
    var status by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set

    private fun root(c: Context) = File(c.filesDir, "plugins").apply { mkdirs() }

    fun reload(c: Context) {
        installed = (root(c).listFiles() ?: emptyArray()).mapNotNull { d ->
            try {
                val m = JSONObject(File(d, "manifest.json").readText())
                Pack(m.getString("id"), m.getString("name"), m.getString("type"), m, d)
            } catch (_: Exception) { null }
        }.sortedBy { it.name }
    }

    private fun get(url: String, max: Int): ByteArray {
        val u = URL(url)
        require(u.protocol == "https" && (u.host == "github.com" || u.host == "raw.githubusercontent.com" || u.host.endsWith(".githubusercontent.com")))
        val c = u.openConnection() as HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 25000
        c.setRequestProperty("User-Agent", "Bocchi")
        try {
            val out = ByteArrayOutputStream()
            c.inputStream.use { i -> val b = ByteArray(8192); while (true) { val n = i.read(b); if (n < 0) break; out.write(b, 0, n); if (out.size() > max) error("too big") } }
            return out.toByteArray()
        } finally { c.disconnect() }
    }

    suspend fun refreshStore() = withContext(Dispatchers.IO) {
        busy = true; status = ""
        try {
            val o = JSONObject(String(get(INDEX, 200_000)))
            val a = o.getJSONArray("packs")
            store = List(a.length()) { a.getJSONObject(it).let { p -> StorePack(p.getString("id"), p.getString("name"), p.getString("type"), p.optString("description"), p.getString("url"), p.getString("sha256"), p.optLong("bytes")) } }
        } catch (e: Exception) { status = "net" } finally { busy = false }
    }

    suspend fun install(c: Context, p: StorePack): Boolean = withContext(Dispatchers.IO) {
        busy = true; status = ""
        try {
            val bytes = get(p.url, 2_000_000)
            val h = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            if (!h.equals(p.sha256, true)) { status = "hash"; return@withContext false }
            var manifest: ByteArray? = null; var sheet: ByteArray? = null
            ZipInputStream(bytes.inputStream()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val n = e.name
                    if (n == "manifest.json") manifest = readCapped(z, 64_000) else if (n == "sheet.png") sheet = readCapped(z, 1_500_000)
                }
            }
            val m = JSONObject(String(manifest ?: error("no manifest")))
            require(m.getString("id") == p.id && m.getString("type") == p.type)
            if (p.type == "sprite") { require(sheet != null); require(BitmapFactory.decodeByteArray(sheet, 0, sheet!!.size) != null) }
            val d = File(root(c), p.id).apply { deleteRecursively(); mkdirs() }
            File(d, "manifest.json").writeBytes(manifest!!)
            sheet?.let { File(d, "sheet.png").writeBytes(it) }
            reload(c); true
        } catch (e: Exception) { status = "net"; false } finally { busy = false }
    }

    /** Zip-bomb guard: never inflate more than max bytes from one entry. */
    private fun readCapped(z: ZipInputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream(); val b = ByteArray(8192)
        while (true) { val n = z.read(b); if (n < 0) break; out.write(b, 0, n); if (out.size() > max) error("entry too large") }
        return out.toByteArray()
    }

    /** Imports a local theme manifest (JSON text). Returns null on success or an error code: "format", "type", "size". */
    fun importText(c: Context, text: String): String? {
        if (text.length > 16_000) return "size"
        return try {
            val m = JSONObject(text)
            if (m.optString("type") != "theme") return "type"
            val id = m.getString("id").lowercase().filter { it.isLetterOrDigit() || it == '-' }.take(40)
            val name = m.getString("name").take(40)
            if (id.isEmpty() || name.isBlank()) return "format"
            for (k in listOf("accent", "background", "surface", "surfaceVariant", "onBackground", "onSurfaceVariant")) if (m.has(k)) android.graphics.Color.parseColor(m.getString(k))
            m.put("id", id); m.put("name", name)
            File(root(c), id).apply { mkdirs() }.let { File(it, "manifest.json").writeText(m.toString()) }
            reload(c); null
        } catch (_: Exception) { "format" }
    }

    /** Colors of the enabled theme pack, or null. Missing keys fall back to the default scheme. */
    fun theme(enabled: Set<String>): Map<String, Color>? = installed.firstOrNull { it.type == "theme" && it.id in enabled }?.let { p ->
        try {
            val out = HashMap<String, Color>()
            for (k in listOf("accent", "background", "surface", "surfaceVariant", "onBackground", "onSurfaceVariant")) if (p.manifest.has(k)) out[k] = Color(android.graphics.Color.parseColor(p.manifest.getString(k)))
            out
        } catch (_: Exception) { null }
    }

    fun remove(c: Context, id: String) { File(root(c), id).deleteRecursively(); reload(c) }

    /** Active sprite from an enabled pack, or null. */
    fun sprite(enabled: Set<String>): SpriteSpec? = installed.firstOrNull { it.type == "sprite" && it.id in enabled }?.let { p ->
        try {
            val bm = BitmapFactory.decodeFile(File(p.dir, "sheet.png").path) ?: return null
            val m = p.manifest
            SpriteSpec(bm.asImageBitmap(), m.getInt("frames").coerceIn(1, 64), m.optInt("fps", 8).coerceIn(1, 30), m.getInt("frameWidth"), m.getInt("frameHeight"))
        } catch (_: Exception) { null }
    }

    fun trail(enabled: Set<String>): TrailSpec? = installed.firstOrNull { it.type == "trail" && it.id in enabled }?.let { p ->
        try {
            val m = p.manifest; val a = m.getJSONArray("colors")
            TrailSpec(List(a.length().coerceAtMost(12)) { Color(android.graphics.Color.parseColor(a.getString(it))) }, m.optDouble("thickness", 0.9).toFloat().coerceIn(0.2f, 1f), m.optDouble("wave", 0.1).toFloat().coerceIn(0f, 0.4f))
        } catch (_: Exception) { null }
    }
}
