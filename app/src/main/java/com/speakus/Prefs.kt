package com.speakus

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("speakus", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) = sp.edit().putString("apiKey", v).apply()

    var model: String
        get() = sp.getString("model", "gemini-flash-latest") ?: "gemini-flash-latest"
        set(v) = sp.edit().putString("model", v).apply()

    var useGemini: Boolean
        get() = sp.getBoolean("useGemini", true)
        set(v) = sp.edit().putBoolean("useGemini", v).apply()

    /** Off by default. Only when the learner agrees in Settings. */
    var shareStats: Boolean
        get() = sp.getBoolean("shareStats", false)
        set(v) = sp.edit().putBoolean("shareStats", v).apply()

    /** Random id (not linked to the person) so the server can keep one latest snapshot per phone. */
    val installId: String
        get() {
            var id = sp.getString("installId", null)
            if (id == null) {
                id = java.util.UUID.randomUUID().toString()
                sp.edit().putString("installId", id).apply()
            }
            return id
        }
}
