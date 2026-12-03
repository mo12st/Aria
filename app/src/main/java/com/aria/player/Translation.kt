package com.aria.player

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Pluggable translation engine. Add another implementation to support a different provider. */
interface TranslationProvider {
    val name: String
    /** Returns one translated string per input line, or null if source and target are the same language. */
    suspend fun translate(lines: List<String>, targetTag: String, report: (TransState) -> Unit): List<String>?
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}

class TransException(val kind: Int, msg: String) : Exception(msg)

/** On-device translation with Google ML Kit. Models (about 30 MB per language) download once, then work offline. */
object MlKitProvider : TranslationProvider {
    override val name = "ML Kit (on-device)"

    private suspend fun detect(lines: List<String>): String {
        val text = lines.filter { it.isNotBlank() }.joinToString("\n").take(900)
        if (text.isBlank()) throw TransException(3, "No text")
        val list = LanguageIdentification.getClient(com.google.mlkit.nl.languageid.LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.25f).build()).identifyPossibleLanguages(text).await()
        val best = list.firstOrNull { it.languageTag != "und" } ?: throw TransException(3, "Could not detect the language")
        return best.languageTag
    }

    private suspend fun hasModel(code: String): Boolean =
        try { RemoteModelManager.getInstance().isModelDownloaded(TranslateRemoteModel.Builder(code).build()).await() } catch (_: Exception) { false }

    override suspend fun translate(lines: List<String>, targetTag: String, report: (TransState) -> Unit): List<String>? {
        report(TransState.Working(0, 0, 0))
        val tag = detect(lines)
        val src = TranslateLanguage.fromLanguageTag(tag) ?: throw TransException(2, tag)
        val dst = TranslateLanguage.fromLanguageTag(targetTag) ?: throw TransException(2, targetTag)
        if (src == dst) return null
        val tr = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(dst).build())
        try {
            if (!hasModel(src) || !hasModel(dst)) report(TransState.Working(1, 0, 0))
            try {
                tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            } catch (e: Exception) {
                throw TransException(1, e.message ?: "download failed")
            }
            val out = ArrayList<String>(lines.size)
            val total = lines.count { it.isNotBlank() }
            var done = 0
            // Translate stanza by stanza so each request has context. If the line count changes, fall back to line by line for that stanza.
            val groups = ArrayList<MutableList<Int>>()
            var cur = ArrayList<Int>()
            lines.forEachIndexed { i, l -> if (l.isBlank()) { if (cur.isNotEmpty()) { groups.add(cur); cur = ArrayList() } } else cur.add(i) }
            if (cur.isNotEmpty()) groups.add(cur)
            val res = Array(lines.size) { "" }
            for (g in groups) {
                val joined = g.joinToString("\n") { lines[it].replace("\n", " ") }
                val parts = try { tr.translate(joined).await().split("\n").map { it.trim() } } catch (e: Exception) { emptyList() }
                if (parts.size == g.size && parts.none { it.isBlank() }) g.forEachIndexed { k, i -> res[i] = parts[k] }
                else g.forEach { i -> res[i] = tr.translate(lines[i]).await() }
                done += g.size
                report(TransState.Working(2, done, total))
            }
            return res.toList()
        } finally { tr.close() }
    }
}

/** Online translation with MyMemory (api.mymemory.translated.net). Text is sent to that service. Free anonymous quota: 5000 characters per day. */
object MyMemoryProvider : TranslationProvider {
    override val name = "MyMemory (online)"

    private fun get(q: String, pair: String): JSONObject {
        val url = java.net.URL("https://api.mymemory.translated.net/get?q=" + java.net.URLEncoder.encode(q, "UTF-8") + "&langpair=" + java.net.URLEncoder.encode(pair, "UTF-8"))
        val c = url.openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "Bocchi/0.3.0 (local music player)")
        try {
            val body = (if (c.responseCode in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
            return JSONObject(body)
        } finally { c.disconnect() }
    }

    private fun clean(s: String) = android.text.Html.fromHtml(s, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim()

    override suspend fun translate(lines: List<String>, targetTag: String, report: (TransState) -> Unit): List<String>? {
        report(TransState.Working(0, 0, 0))
        val text = lines.filter { it.isNotBlank() }.joinToString("\n").take(900)
        if (text.isBlank()) throw TransException(3, "No text")
        val list = LanguageIdentification.getClient(com.google.mlkit.nl.languageid.LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.25f).build()).identifyPossibleLanguages(text).await()
        val src = (list.firstOrNull { it.languageTag != "und" } ?: throw TransException(3, "Could not detect the language")).languageTag
        if (src == targetTag) return null
        val pair = "$src|$targetTag"
        // Batch lines into requests of at most 450 UTF-8 bytes (API limit is 500) so each request carries context.
        val idx = lines.indices.filter { lines[it].isNotBlank() }
        val batches = ArrayList<List<Int>>()
        var cur = ArrayList<Int>(); var bytes = 0
        for (i in idx) {
            val b = lines[i].toByteArray().size + 1
            if (cur.isNotEmpty() && bytes + b > 450) { batches.add(cur); cur = ArrayList(); bytes = 0 }
            cur.add(i); bytes += b
        }
        if (cur.isNotEmpty()) batches.add(cur)
        val res = Array(lines.size) { "" }
        var done = 0
        suspend fun one(q: String): String {
            val o = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { try { get(q, pair) } catch (e: java.io.IOException) { throw TransException(5, e.message ?: "network") } }
            val st = o.optString("responseStatus")
            if (st == "429" || o.optBoolean("quotaFinished") || o.optString("responseDetails").contains("QUOTA", true)) throw TransException(4, "daily quota")
            val txt = o.optJSONObject("responseData")?.optString("translatedText") ?: ""
            if (txt.contains("MYMEMORY WARNING", true) || txt.contains("USED ALL AVAILABLE", true)) throw TransException(4, "daily quota")
            if (st != "200") throw TransException(0, o.optString("responseDetails", "error " + st))
            return clean(o.getJSONObject("responseData").getString("translatedText"))
        }
        for (b in batches) {
            val joined = b.joinToString("\n") { lines[it].replace("\n", " ") }
            val parts = one(joined).split("\n").map { it.trim() }
            if (parts.size == b.size && parts.none { it.isBlank() }) b.forEachIndexed { k, i -> res[i] = parts[k] }
            else b.forEach { i -> res[i] = one(lines[i]) }
            done += b.size
            report(TransState.Working(2, done, idx.size))
        }
        return res.toList()
    }
}

sealed class TransState {
    object Off : TransState()
    class Working(val stage: Int, val done: Int, val total: Int) : TransState() // 0 detecting, 1 downloading model, 2 translating
    object Same : TransState()
    class Error(val kind: Int, val msg: String) : TransState() // 1 model download, 2 unsupported language, 3 language not detected, 0 other
    class Ready(val lines: List<String>, val engine: String) : TransState()
}

object Translator {
    fun clearCache(ctx: Context) { File(ctx.filesDir, "translations").listFiles()?.forEach { it.delete() } }

    fun provider(id: Int): TranslationProvider = when (id) { 1 -> MyMemoryProvider; 2 -> GeminiProvider; else -> MlKitProvider }

    val targets = listOf(
        "ar" to "العربية", "en" to "English", "fr" to "Français", "es" to "Español",
        "de" to "Deutsch", "tr" to "Türkçe", "it" to "Italiano", "pt" to "Português", "ru" to "Русский",
    )

    private fun file(ctx: Context, s: Song, tag: String) = File(File(ctx.filesDir, "translations").apply { mkdirs() }, "${s.id}_$tag.json")

    suspend fun get(ctx: Context, s: Song, lyrics: Lyrics, tag: String, providerId: Int, report: (TransState) -> Unit): TransState {
        val provider = provider(providerId)
        val texts = lyrics.lines.map { it.text }
        val hash = texts.joinToString("\n").hashCode()
        val f = file(ctx, s, tag)
        try {
            if (f.exists()) {
                val o = JSONObject(f.readText())
                if (o.optInt("hash") == hash && o.optString("provider") == provider.name) {
                    val a = o.getJSONArray("lines")
                    if (a.length() == texts.size) return TransState.Ready(List(a.length()) { a.getString(it) }, o.optString("provider"))
                }
            }
        } catch (_: Exception) {}
        return try {
            val out = provider.translate(texts, tag, report) ?: return TransState.Same
            f.writeText(JSONObject().put("hash", hash).put("provider", provider.name).put("lines", JSONArray(out)).toString())
            TransState.Ready(out, provider.name)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: TransException) {
            TransState.Error(e.kind, e.message ?: "")
        } catch (e: Exception) {
            TransState.Error(0, e.message ?: "Translation failed")
        }
    }
}
