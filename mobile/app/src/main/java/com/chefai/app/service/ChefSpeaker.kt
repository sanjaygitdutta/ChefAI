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

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                engine?.language = Locale.US
                engine?.setSpeechRate(rate)
                attachUtteranceCallbacks()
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
        if (ready) engine?.setSpeechRate(rate)
    }

    fun say(message: String, pitch: Float = 1.0f) {
        if (!ready || message.isBlank()) return
        engine?.setPitch(pitch.coerceIn(0.75f, 1.3f))
        engine?.speak(message, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun silence() {
        _isSpeaking.value = false
        engine?.stop()
    }

    fun release() {
        _isSpeaking.value = false
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
