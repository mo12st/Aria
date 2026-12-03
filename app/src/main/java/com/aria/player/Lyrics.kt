package com.aria.player

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset

object LrcParser {
    private val TS = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")

    private val WT = Regex("<(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?>")

    private fun toMs(m: MatchResult): Long {
        val mm = m.groupValues[1].toLong(); val ss = m.groupValues[2].toLong()
        val fracStr = m.groupValues[3]
        val frac = if (fracStr.isEmpty()) 0L else (fracStr.padEnd(3, '0').take(3)).toLong()
        return mm * 60_000 + ss * 1000 + frac
    }

    /** Enhanced LRC: "<00:12.30>word <00:12.80>next" gives per-word times. */
    private fun splitWords(body: String): Pair<String, List<Pair<Long, String>>?> {
        val ms = WT.findAll(body).toList()
        if (ms.isEmpty()) return body to null
        val out = ArrayList<Pair<Long, String>>()
        for (k in ms.indices) {
            val end = if (k + 1 < ms.size) ms[k + 1].range.first else body.length
            val w = body.substring(ms[k].range.last + 1, end).trim()
            if (w.isNotEmpty()) out.add(toMs(ms[k]) to w)
        }
        return WT.replace(body, "").replace(Regex("\\s+"), " ").trim() to out.ifEmpty { null }
    }

    fun parse(raw: String, source: String): Lyrics? {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n').trim('\uFEFF', '\n')
        if (text.isBlank()) return null
        val timed = ArrayList<LyricLine>()
        for (line in text.split('\n')) {
            val stamps = TS.findAll(line).toList()
            if (stamps.isEmpty()) continue
            val rawBody = line.substring(stamps.last().range.last + 1).trim()
            val (body, words) = splitWords(rawBody)
            for (m in stamps) {
                timed.add(LyricLine(toMs(m), body, if (stamps.size == 1) words else null))
            }
        }
        if (timed.size >= 2) return Lyrics(timed.sortedBy { it.timeMs }, true, source)
        val plain = text.split('\n').map { it.trim() }
            .filter { !it.matches(Regex("\\[[a-zA-Z]+:.*]")) }
            .map { LyricLine(-1L, it) }
        if (plain.none { it.text.isNotBlank() }) return null
        return Lyrics(plain, false, source)
    }
}

object Id3 {
    /** Reads unsynchronised lyrics (USLT) from an ID3v2 tag. Returns null if none. */
    fun readUslt(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.openInputStream(uri)?.use { ins ->
            val head = ByteArray(10)
            if (ins.read(head) < 10 || head[0] != 'I'.code.toByte() || head[1] != 'D'.code.toByte() || head[2] != '3'.code.toByte()) return@use null
            val ver = head[3].toInt()
            val flags = head[5].toInt()
            val size = synchsafe(head, 6)
            if (size <= 0 || size > 16 * 1024 * 1024) return@use null
            val tag = ByteArray(size)
            var read = 0
            while (read < size) { val n = ins.read(tag, read, size - read); if (n <= 0) break; read += n }
            var pos = 0
            if (flags and 0x40 != 0 && size >= 4) {
                val ext = if (ver == 4) synchsafe(tag, 0) else (be32(tag, 0) + 4)
                pos = ext
            }
            while (pos + 10 <= read) {
                val id = String(tag, pos, 4, Charsets.ISO_8859_1)
                if (id[0] == '\u0000') break
                val fs = if (ver == 4) synchsafe(tag, pos + 4) else be32(tag, pos + 4)
                if (fs <= 0 || pos + 10 + fs > read) break
                if (id == "USLT") {
                    val r = decodeUslt(tag, pos + 10, fs)
                    if (!r.isNullOrBlank()) return@use r
                }
                pos += 10 + fs
            }
            null
        }
    } catch (_: Exception) { null }

    private fun synchsafe(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0x7F) shl 21) or ((b[o + 1].toInt() and 0x7F) shl 14) or ((b[o + 2].toInt() and 0x7F) shl 7) or (b[o + 3].toInt() and 0x7F)
    private fun be32(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)

    private fun decodeUslt(b: ByteArray, start: Int, len: Int): String? {
        if (len < 5) return null
        val enc = b[start].toInt()
        var p = start + 4
        val end = start + len
        val wide = enc == 1 || enc == 2
        // skip descriptor
        if (wide) {
            while (p + 1 < end && !(b[p].toInt() == 0 && b[p + 1].toInt() == 0)) p += 2
            p += 2
        } else {
            while (p < end && b[p].toInt() != 0) p++
            p += 1
        }
        if (p >= end) return null
        val cs: Charset = when (enc) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        return String(b, p, end - p, cs).trim('\u0000')
    }
}

data class LrcResult(val artist: String, val track: String, val album: String, val durationSec: Int, val synced: String?, val plain: String?)

object LrcLib {
    private const val BASE = "https://lrclib.net"
    private const val UA = "Bocchi/0.3.0 (https://github.com/mo12st/Aria)"

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", UA)
        c.connectTimeout = 10000; c.readTimeout = 15000
        return try {
            if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null
        } finally { c.disconnect() }
    }

    private fun q(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun parse(o: JSONObject) = LrcResult(
        o.optString("artistName"), o.optString("trackName"), o.optString("albumName"),
        o.optDouble("duration", 0.0).toInt(),
        o.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" },
        o.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" },
    )

    fun find(song: Song): LrcResult? = try {
        val dur = (song.durationMs / 1000).toInt()
        val exact = get("$BASE/api/get?artist_name=${q(song.artist)}&track_name=${q(song.title)}&album_name=${q(song.album)}&duration=$dur")
            ?.let { parse(JSONObject(it)) }
        if (exact != null && (exact.synced != null || exact.plain != null)) exact
        else {
            val res = search("${song.artist} ${song.title}")
            res.filter { Math.abs(it.durationSec - dur) <= 6 }.maxByOrNull { if (it.synced != null) 2 else 1 }
                ?: search(song.title).filter { Math.abs(it.durationSec - dur) <= 4 }.maxByOrNull { if (it.synced != null) 2 else 1 }
        }
    } catch (_: Exception) { null }

    fun search(query: String): List<LrcResult> = try {
        val arr = JSONArray(get("$BASE/api/search?q=${q(query)}") ?: "[]")
        (0 until minOf(arr.length(), 25)).map { parse(arr.getJSONObject(it)) }
            .filter { it.synced != null || it.plain != null }
    } catch (_: Exception) { emptyList() }
}

object LyricsRepo {
    private fun key(s: Song) = (s.artist + "|" + s.title).lowercase().hashCode().toString(16)
    private fun cacheDir(ctx: Context) = File(ctx.filesDir, "lyrics").apply { mkdirs() }
    private fun cacheFile(ctx: Context, s: Song) = File(cacheDir(ctx), key(s) + ".txt")

    fun save(ctx: Context, s: Song, raw: String) { cacheFile(ctx, s).writeText(raw) }
    fun clear(ctx: Context, s: Song) { cacheFile(ctx, s).delete() }

    /** Order: saved/downloaded cache, embedded tag, .lrc next to file, chosen lyrics folder, online (if allowed). */
    fun load(ctx: Context, s: Song, folderUri: String, online: Boolean): Lyrics? {
        val cf = cacheFile(ctx, s)
        if (cf.exists()) LrcParser.parse(cf.readText(), "saved")?.let { return it }
        Id3.readUslt(ctx, s.uri)?.let { LrcParser.parse(it, "embedded")?.let { l -> return l } }
        try {
            val base = File(s.path).let { File(it.parentFile, it.nameWithoutExtension + ".lrc") }
            if (base.exists() && base.canRead()) LrcParser.parse(base.readText(), "lrc file")?.let { return it }
        } catch (_: Exception) {}
        if (folderUri.isNotBlank()) {
            try {
                val dir = DocumentFile.fromTreeUri(ctx, Uri.parse(folderUri))
                val name = File(s.path).nameWithoutExtension
                val f = dir?.listFiles()?.firstOrNull { it.name.equals("$name.lrc", true) || it.name.equals("${s.artist} - ${s.title}.lrc", true) }
                if (f != null) ctx.contentResolver.openInputStream(f.uri)?.use { ins ->
                    LrcParser.parse(ins.bufferedReader().readText(), "lyrics folder")?.let { return it }
                }
            } catch (_: Exception) {}
        }
        if (online) {
            val r = LrcLib.find(s)
            val raw = r?.synced ?: r?.plain
            if (raw != null) { save(ctx, s, raw); return LrcParser.parse(raw, "LRCLIB") }
        }
        return null
    }
}
