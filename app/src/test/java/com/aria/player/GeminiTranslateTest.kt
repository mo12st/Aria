package com.aria.player

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GeminiTranslateTest {
    private fun reply(vararg lines: String) = JSONObject().put("candidates", JSONArray().put(JSONObject().put("content",
        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", JSONArray(lines.toList()).toString())))))).toString()

    @Test fun parsesMatchingLineCount() { assertEquals(listOf("a", "b"), GeminiProvider.parseResponse(reply("a", "b"), 2)) }
    @Test fun rejectsWrongCount() { assertNull(GeminiProvider.parseResponse(reply("a"), 2)) }
    @Test fun rejectsBlankLines() { assertNull(GeminiProvider.parseResponse(reply("a", " "), 2)) }
    @Test fun rejectsGarbage() { assertNull(GeminiProvider.parseResponse("{}", 1)); assertNull(GeminiProvider.parseResponse("not json", 1)) }
    @Test fun requestCarriesAllLinesAndMeaningInstruction() {
        val r = GeminiProvider.buildRequest(listOf("It's raining cats and dogs", "x"), "ar")
        val sys = r.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text")
        assertTrue(sys.contains("Arabic")); assertTrue(sys.contains("Do NOT translate word by word"))
        val user = r.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text")
        assertEquals(2, JSONArray(user).length())
        assertEquals("application/json", r.getJSONObject("generationConfig").getString("responseMimeType"))
    }
}
