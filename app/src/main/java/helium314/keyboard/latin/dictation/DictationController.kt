// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import helium314.keyboard.latin.R

/** In-keyboard dictation backed by Android's speech recogniser. One session at a time. */
class DictationController(private val context: Context, private val listener: Listener) {
    interface Listener {
        fun onDictationListening(listening: Boolean)
        fun onDictationPartial(text: String)
        fun onDictationResult(text: String)
        fun onDictationError(messageRes: Int)
    }

    var isListening: Boolean = false
        private set
    private var recognizer: SpeechRecognizer? = null
    private var listenerToken: Any? = null

    fun start(languageTag: String): Boolean {
        if (isListening) return false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        val speech = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                return false
            }
        } catch (e: Exception) {
            return false
        }
        recognizer = speech
        val token = Any()
        listenerToken = token
        speech.setRecognitionListener(recognitionListener(token))
        isListening = true
        listener.onDictationListening(true)
        try {
            speech.startListening(intent)
        } catch (e: Exception) {
            release()
            listener.onDictationError(R.string.voice_dictation_unavailable)
            return false
        }
        return true
    }

    fun cancel() {
        if (!isListening && recognizer == null) return
        val speech = recognizer
        recognizer = null
        listenerToken = null
        isListening = false
        try { speech?.cancel() } catch (_: Exception) {}
        try { speech?.destroy() } catch (_: Exception) {}
        listener.onDictationListening(false)
    }

    private fun release() {
        val wasListening = isListening || recognizer != null
        val speech = recognizer
        recognizer = null
        listenerToken = null
        isListening = false
        try { speech?.destroy() } catch (_: Exception) {}
        if (wasListening) listener.onDictationListening(false)
    }

    private fun recognitionListener(token: Any) = object : RecognitionListener {
        private val active: Boolean get() = listenerToken === token && isListening

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onPartialResults(partialResults: Bundle?) {
            if (!active) return
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!text.isNullOrEmpty()) listener.onDictationPartial(text)
        }
        override fun onResults(results: Bundle?) {
            if (!active) return
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            release()
            listener.onDictationResult(text)
        }
        override fun onError(error: Int) {
            if (!active) return
            release()
            listener.onDictationError(errorMessage(error))
        }
    }

    private fun errorMessage(error: Int): Int = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_dictation_permission
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> R.string.voice_dictation_failed
        else -> R.string.voice_dictation_unavailable
    }
}
