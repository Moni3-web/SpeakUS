package com.speakus

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Repo {
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

    private fun read(ctx: Context, name: String): String =
        ctx.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    fun loadTopics(ctx: Context): List<Topic> = parseTopics(read(ctx, "topics.json"))

    fun loadSounds(ctx: Context): List<SoundLesson> = parseSounds(read(ctx, "sounds.json"))

    fun parseTopics(text: String): List<Topic> {
        val arr = JSONObject(text).getJSONArray("topics")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val turnsArr = o.getJSONArray("turns")
            val turns = (0 until turnsArr.length()).map { j ->
                val t = turnsArr.getJSONObject(j)
                val optArr = t.getJSONArray("options")
                Turn(
                    t.getString("bot"),
                    (0 until optArr.length()).map { k ->
                        val op = optArr.getJSONObject(k)
                        Option(op.getString("say"), op.getString("reply"))
                    }
                )
            }
            Topic(
                o.getString("id"), o.getString("title"), o.getString("titleBn"),
                o.getString("emoji"), o.getJSONArray("keywords").strings(), turns,
                o.getString("closing")
            )
        }
    }

    fun parseSounds(text: String): List<SoundLesson> {
        val arr = JSONObject(text).getJSONArray("sounds")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val pairsArr = o.getJSONArray("pairs")
            SoundLesson(
                o.getString("id"), o.getString("symbol"), o.getString("title"),
                o.getString("bnCompare"), o.getString("howTo"), o.getString("mistake"),
                o.getJSONArray("words").strings(),
                (0 until pairsArr.length()).map { p ->
                    val pa = pairsArr.getJSONArray(p)
                    Pair(pa.getString(0), pa.getString(1))
                }
            )
        }
    }
}
