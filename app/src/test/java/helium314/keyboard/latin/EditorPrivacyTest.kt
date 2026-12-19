// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.ClipData
import android.content.Context
import android.os.PersistableBundle
import android.text.InputType.*
import android.view.inputmethod.EditorInfo
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.dictionary.history.UserHistoryDictUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class EditorPrivacyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun settings(type: Int, options: Int = 0, privateMode: Boolean = false): SettingsValues {
        val info = EditorInfo().apply { inputType = type; imeOptions = options }
        val prefs = context.getSharedPreferences("editor-policy", Context.MODE_PRIVATE)
        prefs.edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, privateMode)
            .putBoolean(Settings.PREF_MORE_AUTO_CORRECTION, true)
            .putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, true).apply()
        return SettingsValues(context, prefs, context.resources, InputAttributes(info, false, context.packageName))
    }

    @Test fun editorRestrictionsTakePrecedenceOverKeyboardPreferences() {
        val plain = TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_AUTO_CORRECT
        assertTrue(settings(plain).mAutoCorrectEnabled)
        for (field in listOf(plain or TYPE_TEXT_VARIATION_PASSWORD, plain or TYPE_TEXT_VARIATION_WEB_PASSWORD,
            plain or TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, TYPE_CLASS_NUMBER or TYPE_NUMBER_VARIATION_PASSWORD,
            plain or TYPE_TEXT_FLAG_NO_SUGGESTIONS, plain or TYPE_TEXT_VARIATION_URI,
            plain or TYPE_TEXT_VARIATION_EMAIL_ADDRESS, plain or TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)) {
            val values = settings(field)
            assertFalse(values.mAutoCorrectEnabled, "inputType=$field")
            assertPrivate(values)
            if (!values.mInputAttributes.mShouldShowSuggestions) assertFalse(values.mSuggestionsEnabled)
        }
    }

    @Test fun privateTypingAndPrivateEditorsPauseLearningAndClipboardAccess() {
        for (type in listOf(TYPE_CLASS_NUMBER, TYPE_CLASS_TEXT)) {
            assertPrivate(settings(type, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
            assertPrivate(settings(type, privateMode = true))
        }
    }

    @Test fun restartingAnEditorRechecksLearningAndPrivateOptions() {
        val field = EditorInfo().apply {
            inputType = TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_AUTO_CORRECT
            packageName = "test.editor"
        }
        val ordinary = InputAttributes(field, false, context.packageName)
        assertTrue(ordinary.isSameInputType(field))
        field.imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        assertFalse(ordinary.isSameInputType(field))
        val restricted = InputAttributes(field, false, context.packageName)
        assertTrue(restricted.mNoLearning)
        assertTrue(restricted.isSameInputType(field))
        field.imeOptions = 0
        assertFalse(restricted.isSameInputType(field))
        assertTrue(ordinary.isSameInputType(field))
        field.privateImeOptions = "${context.packageName}.noMicrophoneKey"
        assertFalse(ordinary.isSameInputType(field))
        field.privateImeOptions = null
        field.packageName = "other.editor"
        assertFalse(ordinary.isSameInputType(field))
    }

    private fun assertPrivate(values: SettingsValues) {
        assertTrue(values.mIncognitoModeEnabled)
        assertFalse(values.mClipboardHistoryEnabled)
        assertFalse(values.mSuggestClipboardContent)
    }

    @Test fun sensitiveClipIsRejectedEvenInOrdinaryTextFields() {
        val clip = ClipData.newPlainText("", "test")
        assertTrue(ClipboardHistoryManager.canPreviewOrKeep(clip.description))
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        assertFalse(ClipboardHistoryManager.canPreviewOrKeep(clip.description))
        assertFalse(ClipboardHistoryManager.canPreviewOrKeep(null))
    }

    @Test fun clearingLearningInvalidatesDelayedWritesWithoutBlockingFutureLearning() {
        val beforeClear = UserHistoryDictUtils.generation
        val recorded = mutableListOf<String>()
        UserHistoryDictUtils.removeAllUserHistoryDictionaries(context)
        repeat(2) {
            UserHistoryDictUtils.recordIfCurrent(beforeClear) { recorded.add("pending") }
        }
        UserHistoryDictUtils.recordIfCurrent(UserHistoryDictUtils.generation) { recorded.add("new") }
        kotlin.test.assertEquals(listOf("new"), recorded)
    }
}
