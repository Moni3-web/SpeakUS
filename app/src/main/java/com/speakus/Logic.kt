package com.speakus

/** Pure conversation logic (no Android dependencies). */
object Logic {
    const val PASS = 0.5

    data class Match(val option: Option, val heard: String, val score: Double)

    /** Best (recognizer alternative, option) pair by word-overlap score. */
    fun bestOption(alts: List<String>, options: List<Option>): Match? {
        var best: Match? = null
        for (a in alts) {
            for (o in options) {
                val s = Matcher.score(a, o.say)
                val b = best
                if (b == null || s > b.score) best = Match(o, a, s)
            }
        }
        return best
    }

    /** Finds the topic whose keywords appear most often in what the user said. */
    fun findTopic(alts: List<String>, topics: List<Topic>): Topic? {
        val raw = alts.flatMap { Matcher.tokens(it) }
        if (raw.isEmpty()) return null
        val heard = HashSet<String>()
        for (w in raw) {
            heard.add(w)
            if (w.length > 3 && w.endsWith("s")) heard.add(w.dropLast(1))
        }
        var best: Topic? = null
        var bestHits = 0
        for (t in topics) {
            val hits = t.keywords.count { it in heard }
            if (hits > bestHits) {
                best = t
                bestHits = hits
            }
        }
        return best
    }
}
