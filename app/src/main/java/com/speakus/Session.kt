package com.speakus

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ConvoState { IDLE, SPEAKING, LISTENING, THINKING }

fun isOnline(ctx: Context): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val n = cm.activeNetwork ?: return false
    val c = cm.getNetworkCapabilities(n) ?: return false
    return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** Holds the whole conversation: topic choice, scripted practice turns, optional Gemini mode with offline fallback. */
class Session(
    private val ctx: Context,
    private val voice: VoiceEngine,
    val topics: List<Topic>,
    private val prefs: Prefs,
    private val tracker: Tracker
) {
    var convo by mutableStateOf(ConvoState.IDLE)
    var botText by mutableStateOf("")
    var heardText by mutableStateOf("")
    var feedback by mutableStateOf<List<String>>(emptyList())
    var chips by mutableStateOf<List<Topic>>(emptyList())
    var options by mutableStateOf<List<Option>>(emptyList())
    var topic by mutableStateOf<Topic?>(null)
    var rms by mutableFloatStateOf(0f)
    var notice by mutableStateOf("")
    var aiMode by mutableStateOf(false)
    var finished by mutableStateOf(false)

    private var turnIndex = 0
    private var misses = 0
    private var gen = 0
    private val scores = mutableListOf<Double>()
    private val weak = linkedMapOf<String, Int>()
    private val history = mutableListOf<Pair<String, String>>()

    init {
        voice.onRms = { v -> rms = v }
    }

    // ---------- public controls ----------

    fun start() {
        stop()
        val g = gen
        topic = null
        finished = false
        options = emptyList()
        feedback = emptyList()
        heardText = ""
        notice = ""
        chips = emptyList()
        misses = 0
        say("Hello! What do you want to talk about? You can say a topic, like food or family.", g) { listenTopic(g) }
    }

    fun stop() {
        gen++
        voice.stopAll()
        convo = ConvoState.IDLE
        rms = 0f
    }

    fun micTap() {
        if (convo == ConvoState.LISTENING) {
            stop()
            return
        }
        stop()
        val g = gen
        misses = 0
        notice = ""
        val t = topic
        when {
            t == null && botText.isEmpty() -> start()
            t == null -> listenTopic(g)
            finished -> start()
            else -> listenAnswer(g)
        }
    }

    fun changeTopic() {
        stop()
        topic = null
        finished = false
        options = emptyList()
        feedback = emptyList()
        heardText = ""
        notice = ""
        botText = "Pick a topic:"
        chips = topics.shuffled().take(5)
    }

    fun showAllTopics() {
        chips = topics
    }

    fun pickTopic(t: Topic) {
        stop()
        beginTopic(t, gen)
    }

    /** Tap a sentence: the app says it, then listens so the learner can repeat it (shadowing). */
    fun hear(o: Option) {
        stop()
        val g = gen
        convo = ConvoState.SPEAKING
        voice.speak(o.say) { if (g == gen) listenAnswer(g) }
    }

    // ---------- internals ----------

    private fun say(text: String, g: Int, then: () -> Unit) {
        botText = text
        convo = ConvoState.SPEAKING
        voice.speak(text) { if (g == gen) then() }
    }

    private fun listenTopic(g: Int) {
        if (g != gen) return
        convo = ConvoState.LISTENING
        voice.listen(
            { alts -> if (g == gen) onTopicHeard(alts, g) },
            { e -> if (g == gen) onError(e, g) { listenTopic(g) } }
        )
    }

    private fun onTopicHeard(alts: List<String>, g: Int) {
        rms = 0f
        heardText = alts.firstOrNull() ?: ""
        val t = Logic.findTopic(alts, topics)
        if (t != null) {
            beginTopic(t, g)
        } else {
            misses++
            suggest(g)
        }
    }

    private fun suggest(g: Int) {
        val five = topics.shuffled().take(5)
        chips = five
        if (misses >= 3) {
            convo = ConvoState.IDLE
            botText = "Pick a topic:"
            notice = "Tap a topic below, or tap the mic and try again."
            return
        }
        val names = five.joinToString(", ") { it.title }
        say("I can talk about: $names. Which one do you like?", g) { listenTopic(g) }
    }

    private fun beginTopic(t: Topic, g: Int) {
        topic = t
        chips = emptyList()
        turnIndex = 0
        misses = 0
        scores.clear()
        weak.clear()
        history.clear()
        feedback = emptyList()
        finished = false
        aiMode = prefs.useGemini && prefs.apiKey.isNotBlank() && isOnline(ctx)
        notice = if (aiMode) "Online AI mode (Gemini)" else "Offline practice mode"
        tracker.recordSessionStart(t.id, aiMode)
        askTurn(g, true)
    }

    private fun askTurn(g: Int, intro: Boolean) {
        val t = topic ?: return
        val turn = t.turns[turnIndex]
        options = turn.options
        val text = if (intro) "Let's talk about ${t.title}. ${turn.bot}" else turn.bot
        say(text, g) { listenAnswer(g) }
    }

    private fun listenAnswer(g: Int) {
        if (g != gen) return
        convo = ConvoState.LISTENING
        voice.listen(
            { alts -> if (g == gen) onAnswer(alts, g) },
            { e -> if (g == gen) onError(e, g) { listenAnswer(g) } }
        )
    }

    private fun onAnswer(alts: List<String>, g: Int) {
        rms = 0f
        val heard = alts.firstOrNull() ?: ""
        heardText = heard
        if (aiMode) askGemini(heard, g) else scripted(alts, heard, g)
    }

    private fun scripted(alts: List<String>, heard: String, g: Int) {
        val t = topic ?: return
        val turn = t.turns[turnIndex]
        val m = Logic.bestOption(alts, turn.options)
        if (m == null || m.score < Logic.PASS) {
            misses++
            tracker.recordNoMatch()
            feedback = listOf(
                "I heard: \"$heard\"",
                "Try one of the sentences below. Tap a sentence to hear it first."
            )
            if (misses >= 3) {
                convo = ConvoState.IDLE
                notice = "Tap a sentence to hear it, then tap the mic and repeat it."
                return
            }
            say("Sorry, I did not get that. Try saying: ${turn.options[0].say}", g) { listenAnswer(g) }
            return
        }
        misses = 0
        heardText = m.heard
        val missed = Matcher.missedWords(m.heard, m.option.say)
        val pct = (m.score * 100).toInt()
        scores.add(m.score)
        val lines = mutableListOf<String>()
        lines.add(
            if (missed.isEmpty()) "✔ $pct% - every word was clear!"
            else "$pct% - words to practice: ${missed.joinToString(", ")}"
        )
        for (h in SoundTips.hintsFor(missed)) {
            lines.add("• ${h.sound}  ${h.tipBn}")
            weak[h.sound] = (weak[h.sound] ?: 0) + 1
        }
        feedback = lines
        tracker.recordAttempt(m.score, missed, SoundTips.hintsFor(missed).map { it.sound })
        turnIndex++
        say(m.option.reply, g) { nextOrFinish(g) }
    }

    private fun nextOrFinish(g: Int) {
        val t = topic ?: return
        if (turnIndex < t.turns.size) askTurn(g, false) else finish(g)
    }

    private fun finish(g: Int) {
        val t = topic ?: return
        finished = true
        options = emptyList()
        tracker.recordSessionComplete()
        if (prefs.shareStats && Uploader.ENDPOINT.isNotBlank() && isOnline(ctx)) {
            Uploader.upload(tracker.anonymousExport(prefs.installId, "0.1"))
        }
        val summary = mutableListOf<String>()
        if (scores.isNotEmpty()) {
            val avg = (scores.average() * 100).toInt()
            summary.add("Session complete! Average clarity: $avg%")
        } else {
            summary.add("Great conversation!")
        }
        if (weak.isNotEmpty()) {
            summary.add("Practice more: " + weak.entries.sortedByDescending { it.value }.take(3).joinToString(", ") { it.key })
        }
        feedback = feedback + summary
        say(t.closing, g) { convo = ConvoState.IDLE }
    }

    private fun askGemini(text: String, g: Int) {
        val t = topic ?: return
        convo = ConvoState.THINKING
        options = emptyList()
        history.add("user" to text)
        GeminiClient.chat(prefs.apiKey, prefs.model, t.title, history) { res ->
            if (g != gen) return@chat
            res.onSuccess { reply ->
                history.add("model" to reply)
                feedback = emptyList()
                say(reply, g) { listenAnswer(g) }
            }
            res.onFailure {
                aiMode = false
                notice = "Offline practice mode (connection problem)"
                history.clear()
                turnIndex = turnIndex.coerceIn(0, t.turns.size - 1)
                say("I lost the connection. Let's continue with practice sentences.", g) { askTurn(g, false) }
            }
        }
    }

    private fun onError(e: Int, g: Int, retry: () -> Unit) {
        rms = 0f
        when (e) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                misses++
                if (misses >= 3) {
                    convo = ConvoState.IDLE
                    notice = "I cannot hear you. Tap the mic to try again."
                    misses = 0
                } else {
                    say("I did not hear you. Please try again.", g) { retry() }
                }
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                convo = ConvoState.IDLE
                notice = "The speech service is busy. Tap the mic again."
            }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                convo = ConvoState.IDLE
                notice = "Microphone permission is needed."
            }
            12, 13, SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                convo = ConvoState.IDLE
                notice = "English (US) offline speech pack is missing. Open Google app settings > Voice > Offline speech recognition and download English (US). Menu names can differ by phone."
            }
            -1 -> {
                convo = ConvoState.IDLE
                notice = "Speech recognition is not available on this phone."
            }
            else -> {
                convo = ConvoState.IDLE
                notice = "Speech error ($e). Tap the mic to try again."
            }
        }
    }
}
