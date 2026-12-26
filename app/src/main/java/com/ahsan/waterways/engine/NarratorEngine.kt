package com.ahsan.waterways.engine

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.UUID

/**
 * British-English spoken narrator for Drifter's Mode and Daytime Explorer's Mode.
 * Supports a dedicated Narrative Volume slider via TextToSpeech.Engine.KEY_PARAM_VOLUME.
 */
class NarratorEngine(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    @Volatile private var ready = false
    @Volatile private var narrativeVolume: Float = 0.85f

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.UK)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.ENGLISH
            }
            tts?.setSpeechRate(0.92f)
            tts?.setPitch(0.98f)
            ready = true
        }
    }

    fun setNarrativeVolume(volume: Float) {
        narrativeVolume = volume.coerceIn(0f, 1f)
    }

    fun speak(text: String, interrupt: Boolean = false) {
        if (!ready || narrativeVolume <= 0.01f || text.isBlank()) return
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, narrativeVolume)
        }
        val mode = if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, params, UUID.randomUUID().toString())
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        ready = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
