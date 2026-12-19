package com.speakus

/** Pure word-matching helpers (no Android dependencies, so they can be unit tested). */
object Matcher {
    fun tokens(s: String): List<String> =
        s.lowercase().replace("'", "").replace("\u2019", "")
            .split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    private fun counts(l: List<String>): Map<String, Int> = l.groupingBy { it }.eachCount()

    /** F1 score of word overlap between what was heard and the target sentence, 0.0..1.0 */
    fun score(heard: String, target: String): Double {
        val h = tokens(heard)
        val t = tokens(target)
        if (h.isEmpty() || t.isEmpty()) return 0.0
        val hc = counts(h)
        val tc = counts(t)
        var overlap = 0
        for ((w, n) in tc) overlap += minOf(n, hc[w] ?: 0)
        if (overlap == 0) return 0.0
        val p = overlap.toDouble() / h.size
        val r = overlap.toDouble() / t.size
        return 2 * p * r / (p + r)
    }

    /** Words of the target sentence that were not found in what was heard. */
    fun missedWords(heard: String, target: String): List<String> {
        val hc = counts(tokens(heard)).toMutableMap()
        val missed = mutableListOf<String>()
        for (w in tokens(target)) {
            val n = hc[w] ?: 0
            if (n > 0) hc[w] = n - 1 else missed.add(w)
        }
        return missed
    }
}
