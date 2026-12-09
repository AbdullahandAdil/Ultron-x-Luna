
package com.ultone.assistant.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeech.QUEUE_ADD
import com.ultone.assistant.data.AppPreferences
import com.ultone.assistant.data.Persona
import java.util.Locale

class StreamingSpeech(
    context: Context,
    private val persona: Persona
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isReleased = false

    private val pendingSentences = mutableListOf<String>()
    private val textBuffer = StringBuilder()

    init {
        tts = TextToSpeech(appContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS && !isReleased) {
            isReady = true
            configureVoice()

            pendingSentences.toList().forEach {
                speakSentence(it)
            }
            pendingSentences.clear()
        }
    }

    private fun configureVoice() {
        val voiceStyle =
            AppPreferences.getVoicePersonality(appContext)

        when (voiceStyle) {
            "Deep" -> {
                tts?.setPitch(0.78f)
                tts?.setSpeechRate(0.92f)
            }

            "Soft" -> {
                tts?.setPitch(1.10f)
                tts?.setSpeechRate(0.96f)
            }

            else -> {
                if (persona == Persona.ULTRON) {
                    tts?.setPitch(0.82f)
                    tts?.setSpeechRate(0.94f)
                } else {
                    tts?.setPitch(1.08f)
                    tts?.setSpeechRate(0.98f)
                }
            }
        }
    }

    fun addText(chunk: String) {
        if (isReleased || chunk.isEmpty()) return

        textBuffer.append(chunk)

        while (true) {
            val boundary = findSentenceBoundary()
            if (boundary == -1) break

            val sentence = textBuffer
                .substring(0, boundary + 1)
                .trim()

            textBuffer.delete(0, boundary + 1)

            if (sentence.isNotBlank()) {
                enqueue(sentence)
            }
        }
    }

    private fun findSentenceBoundary(): Int {
        for (i in textBuffer.indices) {
            when (textBuffer[i]) {
                '.', '?', '!', '।', '؟', '\n' -> {
                    return i
                }
            }
        }
        return -1
    }

    fun finish() {
        if (isReleased) return

        val remaining = textBuffer.toString().trim()
        textBuffer.clear()

        if (remaining.isNotBlank()) {
            enqueue(remaining)
        }
    }

    private fun enqueue(sentence: String) {
        if (isReleased) return

        if (isReady) {
            speakSentence(sentence)
        } else {
            pendingSentences.add(sentence)
        }
    }

    private fun speakSentence(sentence: String) {
        if (!isReady || isReleased) return

        configureLanguage(sentence)

        tts?.speak(
            sentence,
            QUEUE_ADD,
            null,
            "ultone_${System.nanoTime()}"
        )
    }

    private fun configureLanguage(text: String) {
        val language = when {
            Regex("[\\u0900-\\u097F]")
                .containsMatchIn(text) -> Locale("hi", "IN")

            Regex("[\\u0600-\\u06FF]")
                .containsMatchIn(text) -> Locale("ur", "PK")

            else -> Locale.getDefault()
        }

        val result = tts?.setLanguage(language)

        if (
            result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            tts?.setLanguage(Locale.getDefault())
        }
    }

    fun stop() {
        textBuffer.clear()
        pendingSentences.clear()
        tts?.stop()
    }

    fun release() {
        if (isReleased) return

        isReleased = true
        isReady = false
        pendingSentences.clear()
        textBuffer.clear()

        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
