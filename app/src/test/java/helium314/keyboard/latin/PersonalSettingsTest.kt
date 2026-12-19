// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.core.content.edit
import helium314.keyboard.latin.common.actionForeground
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.KeyboardActionListener.SwipeAction
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.getPinnedToolbarKeys
import helium314.keyboard.settings.PersonalControl
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PersonalSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun actionLabelsHaveContrastOverLightDarkAndMidtoneAccents() {
        for (accent in listOf(0xffb3c5ff.toInt(), 0xffdce3ff.toInt(), Color.BLACK, Color.WHITE,
                Color.GRAY, Color.BLUE, Color.RED, Color.GREEN, 0xff757575.toInt())) {
            for (text in listOf(Color.WHITE, Color.BLACK, Color.GRAY, Color.DKGRAY)) {
                assertTrue(ColorUtils.calculateContrast(actionForeground(accent, text), accent) >= 4.5)
            }
        }
    }

    @Test fun englishStartsWithBritishSpelling() {
        val defaults = SubtypeSettings.getEnabledSubtypes(fallback = true)
        assertEquals(java.util.Locale.UK, defaults.first().locale())
    }

    @Test fun onlyFiveSwitchesOnTheKeyboardPage() {
        assertEquals(listOf(Settings.PREF_AUTO_CORRECTION, Settings.PREF_GESTURE_INPUT,
            Settings.PREF_VIBRATE_ON, Settings.PREF_ALWAYS_INCOGNITO_MODE,
            Settings.PREF_ENABLE_CLIPBOARD_HISTORY), PersonalControl.entries.map { it.key })
    }

    @Test fun upgradingRetiresObsoleteOverridesButPreservesLanguagesPrivacyAndSwitches() {
        val prefs = context.getSharedPreferences("personal-upgrade", Context.MODE_PRIVATE)
        prefs.edit {
            PersonalControl.entries.forEach { putBoolean(it.key, !it.default) }
            putString(Settings.PREF_ENABLED_SUBTYPES, "en_GB;es")
            putString(Settings.PREF_SELECTED_SUBTYPE, "es")
            putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false)
            putBoolean(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT, false)
            putInt(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, 2)
        }
        val choices = prefs.all
        prefs.edit {
            putBoolean(Settings.PREF_SHOW_NUMBER_ROW, true)
            putBoolean(Settings.PREF_SHOW_SUGGESTIONS, false)
            putBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, false)
            putString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, "NO_ACTION")
            putInt(Settings.PREF_DELETE_SWIPE, 0)
            putBoolean("inline_emoji_search", true)
            putBoolean("suggest_emojis", true)
        }
        retirePersonalControls(prefs)
        assertEquals(choices, prefs.all)
        retirePersonalControls(prefs)
        assertEquals(choices, prefs.all)
    }

    @Test fun defaultsKeepEditingAndUndoWithinReach() {
        val prefs = context.getSharedPreferences("empty", Context.MODE_PRIVATE)
        assertEquals(listOf(ToolbarKey.VOICE), getPinnedToolbarKeys(prefs))
        assertTrue(getEnabledToolbarKeys(prefs).containsAll(listOf(
            ToolbarKey.CLIPBOARD, ToolbarKey.SETTINGS, ToolbarKey.UNDO, ToolbarKey.REDO)))
        assertTrue(Defaults.PREF_BACKSPACE_REVERTS_AUTOCORRECT)
        assertTrue(Defaults.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER)
        assertTrue(Defaults.PREF_SHOW_EMOJI_KEY)
        assertEquals(SwipeAction.TOUCHPAD_MODE.name, Defaults.PREF_SPACE_VERTICAL_SWIPE)
        assertEquals(KeyboardTheme.STYLE_ROUNDED, Defaults.PREF_THEME_STYLE)
    }
}
