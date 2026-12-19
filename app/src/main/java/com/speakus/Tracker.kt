package com.speakus

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Keeps practice statistics ON THE PHONE ONLY.
 * Stored: counts of sounds and words (taken from the app's own practice sentences) that the learner found hard.
 * Never stored: voice recordings, what the learner said, name, phone number, location, account.
 */
class Tracker(ctx: Context) {
    private val sp = ctx.getSharedPreferences("speakus_stats", Context.MODE_PRIVATE)

    private fun load(): JSONObject = try {
        JSONObject(sp.getString("data", "{}") ?: "{}")
    } catch (e: Exception) {
        JSONObject()
    }

    private fun save(o: JSONObject) {
        sp.edit().putString("data", o.toString()).apply()
    }

    private fun bump(o: JSONObject, group: String, key: String) {
        val g = o.optJSONObject(group) ?: JSONObject().also { o.put(group, it) }
        g.put(key, g.optInt(key, 0) + 1)
    }

    fun recordSessionStart(topicId: String, aiMode: Boolean) {
        val o = load()
        o.put("sessions", o.optInt("sessions", 0) + 1)
        bump(o, "topics", topicId)
        if (aiMode) o.put("aiSessions", o.optInt("aiSessions", 0) + 1)
        save(o)
    }

    fun recordSessionComplete() {
        val o = load()
        o.put("completedSessions", o.optInt("completedSessions", 0) + 1)
        save(o)
    }

    fun recordAttempt(score: Double, missed: List<String>, sounds: List<String>) {
        val o = load()
        o.put("attempts", o.optInt("attempts", 0) + 1)
        o.put("scoreSumPct", o.optInt("scoreSumPct", 0) + (score * 100).toInt())
        for (w in missed.take(10)) bump(o, "missedWords", w)
        for (s in sounds) bump(o, "weakSounds", s)
        save(o)
    }

    fun recordNoMatch() {
        val o = load()
        o.put("noMatch", o.optInt("noMatch", 0) + 1)
        save(o)
    }

    fun snapshot(): JSONObject = load()

    fun clear() {
        sp.edit().clear().apply()
    }

    /** What would be uploaded if (and only if) the learner switched on "share anonymous statistics". */
    fun anonymousExport(installId: String, appVersion: String): JSONObject {
        val o = load()
        o.put("schema", 1)
        o.put("app", appVersion)
        o.put("installId", installId)
        return o
    }
}

/** Upload is OFF until ENDPOINT is set and the learner has agreed in Settings. */
object Uploader {
    const val ENDPOINT = ""

    fun upload(payload: JSONObject) {
        if (ENDPOINT.isBlank()) return
        Thread {
            try {
                val c = URL(ENDPOINT).openConnection() as HttpURLConnection
                try {
                    c.requestMethod = "POST"
                    c.connectTimeout = 6000
                    c.readTimeout = 8000
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                    c.responseCode
                } finally {
                    c.disconnect()
                }
            } catch (_: Exception) {
            }
        }.start()
    }
}
