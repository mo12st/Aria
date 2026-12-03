package com.aria.player

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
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
    suspend fun translate(lines: List<String>, targetTag: String): List<String>?
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}

/** On-device translation with Google ML Kit. Models (about 30 MB per language) download once, then work offline. */
object MlKitProvider : TranslationProvider {
    override val name = "ML Kit (on-device)"

    override suspend fun translate(lines: List<String>, targetTag: String): List<String>? {
        val sample = lines.filter { it.isNotBlank() }.take(14).joinToString(". ")
        val tag = LanguageIdentification.getClient().identifyLanguage(sample).await()
        if (tag == "und") throw IllegalStateException("Could not detect the language")
        val src = TranslateLanguage.fromLanguageTag(tag) ?: throw IllegalStateException("Unsupported source language: $tag")
        val dst = TranslateLanguage.fromLanguageTag(targetTag) ?: throw IllegalStateException("Unsupported target language")
        if (src == dst) return null
        val tr = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(dst).build())
        try {
            tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            return lines.map { if (it.isBlank()) "" else tr.translate(it).await() }
        } finally { tr.close() }
    }
}

sealed class TransState {
    object Off : TransState()
    object Loading : TransState()
    object Same : TransState()
    class Error(val msg: String) : TransState()
    class Ready(val lines: List<String>, val engine: String) : TransState()
}

object Translator {
    var provider: TranslationProvider = MlKitProvider

    val targets = listOf(
        "ar" to "العربية", "en" to "English", "fr" to "Français", "es" to "Español",
        "de" to "Deutsch", "tr" to "Türkçe", "it" to "Italiano", "pt" to "Português", "ru" to "Русский",
    )

    private fun file(ctx: Context, s: Song, tag: String) = File(File(ctx.filesDir, "translations").apply { mkdirs() }, "${s.id}_$tag.json")

    suspend fun get(ctx: Context, s: Song, lyrics: Lyrics, tag: String): TransState {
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
            val out = provider.translate(texts, tag) ?: return TransState.Same
            f.writeText(JSONObject().put("hash", hash).put("provider", provider.name).put("lines", JSONArray(out)).toString())
            TransState.Ready(out, provider.name)
        } catch (e: Exception) {
            TransState.Error(e.message ?: "Translation failed")
        }
    }
}
