package com.chefai.app.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class ChefSpeaker(
    context: Context,
    private val onFinishedSpeaking: () -> Unit = {}
) {
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var ready = false
    private var rate = 1.0f
    private var engine: TextToSpeech? = null
    private var pendingMessage: Pair<String, Float>? = null

    init {
        runCatching {
            engine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ready = true
                    runCatching {
                        val tts = engine ?: return@runCatching
                        // Prefer device default English/locale so Indian/UK/global phones speak reliably offline
                        val preferred = listOf(Locale.getDefault(), Locale.ENGLISH, Locale.US)
                        for (loc in preferred) {
                            val res = tts.setLanguage(loc)
                            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                                break
                            }
                        }
                        tts.setSpeechRate(rate)
                        attachUtteranceCallbacks()
                    }
                    pendingMessage?.let { (msg, pitch) ->
                        pendingMessage = null
                        say(msg, pitch)
                    }
                }
            }
        }
    }

    private fun attachUtteranceCallbacks() {
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                onFinishedSpeaking()
            }

            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
            }
        })
    }

    fun updateRate(newRate: Float) {
        rate = newRate.coerceIn(0.6f, 1.6f)
        if (ready) runCatching { engine?.setSpeechRate(rate) }
    }

    fun say(message: String, pitch: Float = 1.0f) {
        if (message.isBlank()) return
        if (!ready) {
            pendingMessage = message to pitch
            return
        }
        runCatching {
            engine?.setPitch(pitch.coerceIn(0.75f, 1.3f))
            engine?.speak(message, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }
    }

    fun silence() {
        pendingMessage = null
        _isSpeaking.value = false
        runCatching { engine?.stop() }
    }

    fun release() {
        pendingMessage = null
        _isSpeaking.value = false
        runCatching {
            engine?.stop()
            engine?.shutdown()
        }
        engine = null
    }
}
