package com.speakus

data class Hint(val sound: String, val tipBn: String)

/** Maps the spelling of a missed word to the Bengali-speaker sound tip that most likely applies. */
object SoundTips {
    private val rules: List<Pair<Regex, Hint>> = listOf(
        Regex("th") to Hint("/θ/ /ð/ (th)", "জিভের ডগা দুই দাঁতের মাঝে হালকা রাখুন এবং শুধু বাতাস ছাড়ুন। থ/দ-এর মতো ঠোকা শব্দ করবেন না।"),
        Regex("v") to Hint("/v/", "নিচের ঠোঁটে উপরের দাঁত ছুঁয়ে কাঁপুনিসহ বাতাস ছাড়ুন। ভ-এর মতো শ্বাসের ঝাপটা নয়।"),
        Regex("^w") to Hint("/w/", "দাঁত না ছুঁয়ে ঠোঁট গোল করুন, যেন 'উ' বলতে যাচ্ছেন। v-এর সঙ্গে গুলিয়ে ফেলবেন না।"),
        Regex("sh") to Hint("/ʃ/ (sh)", "ঠোঁট একটু গোল করে চওড়া 'শ' শব্দ করুন।"),
        Regex("^s(?!h)") to Hint("/s/", "ঠোঁট ছড়ানো রেখে দাঁতের পেছনে সরু 'স' হিসহিস করুন, 'শ' করবেন না।"),
        Regex("z") to Hint("/z/", "s-এর জায়গায় জিভ রেখে গলায় কাঁপুনিসহ ঘষা শব্দ করুন, জ-এর মতো ঠোকা নয়।"),
        Regex("r") to Hint("/r/", "জিভ কোথাও না ছুঁয়ে একটু পেছনে গুটিয়ে রাখুন। বাংলা র-এর মতো জিভ ঠুকবেন না।"),
        Regex("ee|ea") to Hint("/iː/ (ee, ea)", "লম্বা ও টান-টান 'ঈ' শব্দ করুন। ship-এর ছোট ঢিলে i-এর সঙ্গে আলাদা।")
    )

    fun hintsFor(words: List<String>): List<Hint> {
        val found = LinkedHashMap<String, Hint>()
        for (w in words) {
            for ((re, hint) in rules) {
                if (re.containsMatchIn(w) && !found.containsKey(hint.sound)) found[hint.sound] = hint
            }
        }
        return found.values.take(3)
    }
}
