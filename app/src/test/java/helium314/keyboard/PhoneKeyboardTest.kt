// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.CompletionInfo
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.view.children
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34, 36], qualifiers = "w393dp-h876dp-port-440dpi", shadows = [
    ShadowInputMethodService::class, ShadowInputMethodManager2::class,
    ShadowProximityInfo::class, PhoneKeyboardTest.VoiceInput::class
])
class PhoneKeyboardTest {
    // These checks exercise the strip with or without Android's dictation shortcut.
    @Implements(RichInputMethodManager::class)
    class VoiceInput {
        @Implementation fun isShortcutImeReady() = available

        companion object { var available = true }
    }

    init { ShadowInputMethodService.reset() }

    private val ime = Robolectric.setupService(LatinIME::class.java)
    private val switcher = KeyboardSwitcher.getInstance()
    private val root = switcher.onCreateInputView(ime, false)
    private val strip = root.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
    private val grid = strip.findViewById<View>(R.id.suggestions_strip_toolbar_key)
    private val words = strip.findViewById<ViewGroup>(R.id.suggestions_strip)
    private val pinned = strip.findViewById<ViewGroup>(R.id.pinned_keys)

    init {
        ime.updateSuggestionStripView(root)
        switcher.reloadMainKeyboard()
        // A normal Activity can add a 56 dp action bar inset to the keyboard view.
        val host = Robolectric.buildActivity(Activity::class.java)
        host.get().setTheme(android.R.style.Theme_Material_InputMethod)
        host.setup().get().setContentView(root)
        strip.setSuggestions(SuggestedWords.emptyInstance, false)
        measure()
    }

    @AfterTest fun resetEditor() {
        VoiceInput.available = true
        ShadowInputMethodService.reset()
    }

    private fun measure(): Int {
        shadowOf(Looper.getMainLooper()).idle()
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        root.viewTreeObserver.dispatchOnPreDraw()
        return root.measuredHeight
    }

    private fun checkPhoneInsets() {
        assertEquals(946, measure())
        val insets = InputMethodService.Insets()
        switcher.updateInsets(insets)
        // The gesture handle and dismiss button are drawn by Android below the last row.
        assertEquals(0, insets.visibleTopInsets)
        assertEquals(root.height - 176, insets.touchableRegion.bounds.bottom)
    }

    private fun checkShortcutSpacing() {
        val shortcuts = listOf(ToolbarKey.PASTE, ToolbarKey.AUTOCORRECT, ToolbarKey.SETTINGS)
        val buttons = listOf(grid) + shortcuts.map { words.findViewWithTag<View>(it) } +
            pinned.children.filter { it.isShown }
        val centres = buttons.map { button ->
            val location = IntArray(2)
            button.getLocationInWindow(location)
            location[0] + button.width / 2f
        }
        assertEquals(root.width - centres.first(), centres.last(), "Both end controls have the same inset")
        val spacing = centres.zipWithNext { left, right -> right - left }
        assertTrue(spacing.max() - spacing.min() <= 1, "Shortcut centres: $centres")
    }

    @Test fun toolsYieldToWordsUndoAndInlineAutofill() {
        val paste = words.findViewWithTag<View>(ToolbarKey.PASTE)
        val voice = pinned.findViewWithTag<View>(ToolbarKey.VOICE)
        assertTrue(grid.isShown, "Keyboard tools button")
        assertTrue(paste.isShown, "Paste shortcut")
        assertTrue(voice.isShown, "Dictation shortcut")
        assertEquals(grid.width, voice.width)
        checkPhoneInsets()
        checkShortcutSpacing()
        grid.performClick()
        assertFalse(voice.isShown || paste.isShown)
        assertTrue(strip.findViewWithTag<View>(ToolbarKey.COPY).isShown)
        grid.performClick()
        assertTrue(paste.isShown)

        val completions = SuggestedWords.getFromApplicationSpecifiedCompletions(
            arrayOf(CompletionInfo(1, 0, "one"), CompletionInfo(2, 1, "two"), CompletionInfo(3, 2, "three")))
        strip.setSuggestions(completions, false)
        assertEquals(setOf("one", "two", "three"), words.children.filterIsInstance<TextView>()
            .map { it.text.toString() }.toSet())
        assertFalse(paste.isShown)
        var restored = false
        strip.offerUndo("original") { restored = true }
        assertFalse(grid.isShown || voice.isShown)
        pinned.children.single { it.isShown }.performClick()
        assertTrue(restored && grid.isShown && voice.isShown)

        val inline = View(ime)
        strip.setExternalSuggestionView(inline)
        strip.setSuggestions(completions, false)
        checkPhoneInsets()
        assertTrue(inline.isShown)
        assertEquals(root.width - strip.height, inline.width)
        assertFalse(grid.isShown || voice.isShown)
        strip.clearExternalSuggestions()
        assertTrue(paste.isShown && grid.isShown && voice.isShown)
    }

    private fun changeField(type: Int) {
        val editor = ime.currentInputEditorInfo.apply { inputType = type }
        Settings.getInstance().loadSettings(ime, Settings.getValues().mLocale,
            InputAttributes(editor, false, ime.packageName))
        strip.updateKeys()
    }

    @Test fun missingDictationKeepsTheOtherShortcuts() {
        VoiceInput.available = false
        changeField(InputType.TYPE_CLASS_TEXT)
        assertTrue(grid.isShown && words.findViewWithTag<View>(ToolbarKey.PASTE).isShown)
        assertFalse(pinned.children.any { it.isShown })
        checkPhoneInsets()
        checkShortcutSpacing()

        VoiceInput.available = true
        changeField(InputType.TYPE_CLASS_TEXT)
        assertTrue(pinned.findViewWithTag<View>(ToolbarKey.VOICE).isShown)
    }

    @Test fun savedToolbarModesStillWork() {
        val prefs = ime.prefs()
        val previous = prefs.getString(Settings.PREF_TOOLBAR_MODE, null)
        val toolbar = strip.findViewById<View>(R.id.toolbar)
        try {
            prefs.edit { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.TOOLBAR_KEYS.name) }
            changeField(InputType.TYPE_CLASS_TEXT)
            assertTrue(toolbar.isShown)
            assertFalse(grid.isShown || words.isShown)
            strip.offerUndo("original") {}
            assertFalse(toolbar.isShown)
            strip.clearUndo()
            assertTrue(toolbar.isShown)

            prefs.edit { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.SUGGESTION_STRIP.name) }
            changeField(InputType.TYPE_CLASS_TEXT)
            assertTrue(words.isShown)
            assertFalse(toolbar.isShown || grid.isShown)
            assertEquals(0, words.childCount)
        } finally {
            prefs.edit { putString(Settings.PREF_TOOLBAR_MODE, previous) }
            changeField(InputType.TYPE_CLASS_TEXT)
        }
    }

    @Test fun privateFieldsDoNotInheritTheShortcuts() {
        for (type in listOf(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)) {
            changeField(type)
            assertFalse(grid.isShown || pinned.children.any { it.isShown })
            assertEquals(0, words.childCount)
        }
    }

    @Test fun shortcutsToggleAutocorrectAndPasteTheCurrentClip() {
        val correction = words.findViewWithTag<View>(ToolbarKey.AUTOCORRECT)
        val previous = Settings.getValues().mAutoCorrectionEnabledPerUserSettings
        correction.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(!previous, Settings.getValues().mAutoCorrectionEnabledPerUserSettings)
        assertEquals(!previous, correction.isActivated)
        correction.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(previous, correction.isActivated)

        val clipboard = ime.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("test", "GadgetBoard"))
        words.findViewWithTag<View>(ToolbarKey.PASTE).performClick()
        assertEquals("GadgetBoard", ShadowInputMethodService.text)
    }

    @Test fun bottomRowHandlesTapsAndKeepsThePickerLevel() {
        var down = 0L
        fun tap(code: Int) {
            val key = checkNotNull(switcher.keyboard?.getKey(code))
            down += 120L
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(down, down + 40L * action, action,
                    key.x + key.width / 2f, key.y + key.height / 2f, 0)
                switcher.mainKeyboardView!!.onTouchEvent(event)
                event.recycle()
            }
        }
        val provider = assertNotNull(switcher.mainKeyboardView!!.accessibilityNodeProvider)
        val emojiId = switcher.keyboard!!.sortedKeys.indexOfFirst { it.code == KeyCode.EMOJI }
        val emoji = assertNotNull(provider.createAccessibilityNodeInfo(emojiId))
        assertEquals(ime.getString(R.string.emoji), emoji.contentDescription)
        assertTrue(emoji.isVisibleToUser && emoji.isClickable && emoji.isLongClickable)
        tap(','.code)
        tap(' '.code)
        tap('.'.code)
        assertEquals(", .", ShadowInputMethodService.text)
        tap(KeyCode.SYMBOL_ALPHA)
        assertEquals(KeyboardElement.SYMBOLS, switcher.keyboard?.mId?.element)
        checkPhoneInsets()
        tap(KeyCode.SYMBOL_ALPHA)
        assertEquals(KeyboardElement.ALPHABET, switcher.keyboard?.mId?.element)
        tap(KeyCode.EMOJI)
        assertTrue(switcher.isShowingEmojiPalettes)
        checkPhoneInsets()
    }
}
