package com.speakus

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Optional online mode. Uses the user's own free Gemini API key. Any failure falls back to offline practice. */
object GeminiClient {
    fun chat(
        apiKey: String,
        model: String,
        topicTitle: String,
        history: List<Pair<String, String>>,
        cb: (Result<String>) -> Unit
    ) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            val res = runCatching { request(apiKey, model, topicTitle, history) }
            main.post { cb(res) }
        }.start()
    }

    private fun request(apiKey: String, model: String, topicTitle: String, history: List<Pair<String, String>>): String {
        val system = "You are a friendly English conversation partner for a beginner learner from Bangladesh. " +
            "Topic: $topicTitle. Use only simple, common American English words. " +
            "Reply with one or two short sentences, then ask one easy follow-up question. " +
            "If the learner made a clear grammar mistake, start with a very short correction like: Better: \"I went to school.\" and then continue. " +
            "Never use Bengali, emojis or markdown."
        val contents = JSONArray()
        for ((role, text) in history) {
            contents.put(
                JSONObject().put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("maxOutputTokens", 400).put("temperature", 0.7))

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val c = url.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 6000
            c.readTimeout = 12000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("x-goog-api-key", apiKey)
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else (c.errorStream ?: c.inputStream)
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (code !in 200..299) throw IOException("HTTP $code")
            val parts = JSONObject(text).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
            val out = StringBuilder()
            for (i in 0 until parts.length()) out.append(parts.getJSONObject(i).optString("text", ""))
            val clean = out.toString().replace("*", "").trim()
            if (clean.isEmpty()) throw IOException("Empty reply")
            return clean
        } finally {
            c.disconnect()
        }
    }
}
