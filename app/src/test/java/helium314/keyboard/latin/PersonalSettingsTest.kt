// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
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
import helium314.keyboard.settings.SettingsContainer
import helium314.keyboard.settings.SettingsWithoutKey
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PersonalSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun englishStartsWithBritishSpelling() {
        val defaults = SubtypeSettings.getEnabledSubtypes(fallback = true)
        assertEquals(java.util.Locale.UK, defaults.first().locale())
    }

    @Test fun searchSurfacesOnlyThePersonalControls() {
        val keys = SettingsContainer(context).filter("").map { it.key }
        assertTrue(Settings.PREF_AUTO_CORRECTION in keys)
        assertTrue(Settings.PREF_GESTURE_INPUT in keys)
        assertTrue(Settings.PREF_ALWAYS_INCOGNITO_MODE in keys)
        assertTrue(SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY in keys)
        assertFalse(Settings.PREF_THEME_STYLE in keys)
        assertFalse(Settings.PREF_TOOLBAR_KEYS in keys)
        assertFalse(SettingsWithoutKey.LOAD_GESTURE_LIB in keys)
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
