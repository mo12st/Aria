package com.aria.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Meaning-based lyrics translation with Google's Gemini API, using the user's own free API key (Google AI Studio free tier).
 * The whole song is sent in one request so the model sees the full context and can translate idiom and metaphor by meaning.
 * Only lyric text is sent. The key is stored on the phone in app-private storage and is sent only to Google.
 */
object GeminiProvider : TranslationProvider {
    override val name = "Gemini AI (your key)"
    const val MODEL = "gemini-flash-latest"
    private var sp: android.content.SharedPreferences? = null

    fun init(c: Context) { sp = c.getSharedPreferences("gemini", Context.MODE_PRIVATE) }
    fun hasKey() = !key().isNullOrBlank()
    private fun key(): String? = sp?.getString("key", null)
    fun setKey(k: String) { sp?.edit()?.putString("key", k.trim())?.apply() }
    fun clearKey() { sp?.edit()?.remove("key")?.apply() }

    fun languageName(tag: String) = Translator.targets.firstOrNull { it.first == tag }?.second?.let {
        mapOf("ar" to "Arabic", "en" to "English", "fr" to "French", "es" to "Spanish", "de" to "German", "tr" to "Turkish", "it" to "Italian", "pt" to "Portuguese", "ru" to "Russian")[tag] ?: it
    } ?: tag

    fun systemPrompt(target: String): String =
        "You are an expert lyricist and literary translator. Translate song lyrics into ${languageName(target)}. " +
        "Do NOT translate word by word. Understand the meaning, idioms, slang, metaphors and tone of each line in context of the whole song, " +
        "then write what a native ${languageName(target)} speaker and songwriter would naturally say to express the same meaning and feeling. " +
        "Keep each output line short and singable-sounding, keep the same line order, and never merge or split lines. " +
        "If a line is already in the target language, return it unchanged. Do not add notes. " +
        "Return only a JSON array of strings with exactly the same number of items as the input array."

    fun buildRequest(lines: List<String>, target: String): JSONObject = JSONObject()
        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt(target)))))
        .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", JSONArray(lines).toString())))))
        .put("generationConfig", JSONObject()
            .put("temperature", 0.4)
            .put("responseMimeType", "application/json")
            .put("responseSchema", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))))

    /** Returns the translated lines, or null when the reply is malformed or has the wrong number of lines. */
    fun parseResponse(body: String, expected: Int): List<String>? = try {
        val text = JSONObject(body).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        val a = JSONArray(text)
        if (a.length() != expected) null else List(a.length()) { a.getString(it).trim() }.takeIf { r -> r.none { it.isBlank() } }
    } catch (_: Exception) { null }

    private fun post(k: String, req: JSONObject): Pair<Int, String> {
        val u = java.net.URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent")
        val c = u.openConnection() as java.net.HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = 15000; c.readTimeout = 60000
        c.setRequestProperty("x-goog-api-key", k)
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("User-Agent", "Bocchi/0.3.0")
        try {
            c.outputStream.use { it.write(req.toString().toByteArray()) }
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            return code to body
        } finally { c.disconnect() }
    }

    override suspend fun translate(lines: List<String>, targetTag: String, report: (TransState) -> Unit): List<String>? {
        report(TransState.Working(0, 0, 0))
        val k = key()
        if (k.isNullOrBlank()) throw TransException(7, "no key")
        val idx = lines.indices.filter { lines[it].isNotBlank() }
        if (idx.isEmpty()) throw TransException(3, "No text")
        val input = idx.map { lines[it].replace("\n", " ") }
        report(TransState.Working(2, 0, idx.size))
        var out: List<String>? = null
        for (attempt in 0..1) {
            val (code, body) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try { post(k, buildRequest(input, targetTag)) } catch (e: java.io.IOException) { throw TransException(5, e.message ?: "network") }
            }
            when {
                code == 429 -> throw TransException(6, "quota")
                code == 400 && body.contains("API key", true) || code == 401 || code == 403 -> throw TransException(7, "key rejected")
                code !in 200..299 -> throw TransException(0, "HTTP $code")
            }
            out = parseResponse(body, input.size)
            if (out != null) break
        }
        val res = out ?: throw TransException(0, "The AI reply had the wrong number of lines")
        // Same language: if nothing changed, report Same.
        if (res.zip(input).all { (a, b) -> a == b }) return null
        val full = Array(lines.size) { "" }
        idx.forEachIndexed { n, i -> full[i] = res[n] }
        return full.toList()
    }
}
