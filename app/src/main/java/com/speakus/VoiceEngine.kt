package com.speakus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Wraps Android's free built-in Text-to-Speech and Speech Recognition (offline when the language pack is installed). */
class VoiceEngine(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    var ttsReady = false
        private set
    private var currentId = ""
    private var pendingDone: (() -> Unit)? = null
    private var recognizer: SpeechRecognizer? = null
    var onRms: ((Float) -> Unit)? = null

    init {
        tts = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.US)
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setSpeechRate(0.9f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        fire(utteranceId)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        fire(utteranceId)
                    }
                })
            }
        }
    }

    private fun fire(id: String?) {
        main.post {
            if (id == currentId) {
                val cb = pendingDone
                pendingDone = null
                cb?.invoke()
            }
        }
    }

    fun speak(text: String, onDone: () -> Unit) {
        stopSpeaking()
        if (!ttsReady) {
            val id = "n" + System.nanoTime()
            currentId = id
            pendingDone = onDone
            main.postDelayed({ fire(id) }, 1500)
            return
        }
        val id = "u" + System.nanoTime()
        currentId = id
        pendingDone = onDone
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    private fun stopSpeaking() {
        currentId = ""
        pendingDone = null
        tts?.stop()
    }

    fun listen(cbResult: (List<String>) -> Unit, cbError: (Int) -> Unit) {
        stopListening()
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            cbError(-1)
            return
        }
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                onRms?.invoke(rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                cbError(error)
            }

            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
                if (list.isEmpty()) cbError(SpeechRecognizer.ERROR_NO_MATCH) else cbResult(list)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        r.startListening(intent)
    }

    fun stopListening() {
        val r = recognizer
        recognizer = null
        if (r != null) {
            main.post {
                try {
                    r.cancel()
                    r.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopAll() {
        stopSpeaking()
        stopListening()
    }

    fun shutdown() {
        stopAll()
        tts?.shutdown()
        tts = null
    }
}
