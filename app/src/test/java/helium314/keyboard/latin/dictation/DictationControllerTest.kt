// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import helium314.keyboard.latin.R
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSpeechRecognizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DictationControllerTest {
    private class RecordingListener : DictationController.Listener {
        val events = mutableListOf<String>()
        override fun onDictationListening(listening: Boolean) { events += "listening:$listening" }
        override fun onDictationPartial(text: String) { events += "partial:$text" }
        override fun onDictationResult(text: String) { events += "result:$text" }
        override fun onDictationError(messageRes: Int) { events += "error:$messageRes" }
    }

    private val listener = RecordingListener()
    private val controller = DictationController(RuntimeEnvironment.getApplication(), listener)

    @After fun resetRecognizer() = ShadowSpeechRecognizer.reset()

    private fun latestShadow(): ShadowSpeechRecognizer {
        val recognizer = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        assertNotNull(recognizer)
        return shadowOf(recognizer)
    }

    private fun results(vararg texts: String): Bundle = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(*texts))
    }

    @Test fun startRequestsPartialResultsAndTheActiveLanguage() {
        assertTrue(controller.start("en-GB"))
        assertTrue(controller.isListening)
        assertEquals(listOf("listening:true"), listener.events)
        val intent = latestShadow().lastRecognizerIntent
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals("en-GB", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
    }

    @Test fun secondStartIsIgnoredWhileListening() {
        assertTrue(controller.start("en-GB"))
        assertFalse(controller.start("en-GB"))
        assertEquals(listOf("listening:true"), listener.events)
    }

    @Test fun partialThenFinalDeliverTextAndEndListening() {
        assertTrue(controller.start("en-GB"))
        latestShadow().triggerOnPartialResults(results("hello"))
        latestShadow().triggerOnResults(results("hello world"))
        assertFalse(controller.isListening)
        assertEquals(listOf("listening:true", "partial:hello", "listening:false",
            "result:hello world"), listener.events)
    }

    @Test fun cancelEndsListeningAndLaterResultsAreIgnored() {
        assertTrue(controller.start("en-GB"))
        controller.cancel()
        assertFalse(controller.isListening)
        latestShadow().triggerOnResults(results("too late"))
        assertEquals(listOf("listening:true", "listening:false"), listener.events)
    }

    @Test fun errorIsMappedAndEndsListening() {
        assertTrue(controller.start("en-GB"))
        latestShadow().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH)
        assertFalse(controller.isListening)
        assertEquals(listOf("listening:true", "listening:false",
            "error:${R.string.voice_dictation_failed}"), listener.events)
    }

    @Test fun cancelWhenIdleIsANoOp() {
        controller.cancel()
        controller.cancel()
        assertFalse(controller.isListening)
        assertTrue(listener.events.isEmpty())
    }
}
