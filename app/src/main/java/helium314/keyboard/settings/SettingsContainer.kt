// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.screens.createAboutSettings
import helium314.keyboard.settings.screens.createAdvancedSettings
import helium314.keyboard.settings.screens.createCorrectionSettings
import helium314.keyboard.settings.screens.createGestureTypingSettings
import helium314.keyboard.settings.screens.createPreferencesSettings

internal val preferencesItems = listOf(
    R.string.settings_category_additional_keys,
    Settings.PREF_SHOW_NUMBER_ROW,
    Settings.PREF_SHOW_EMOJI_KEY,
    Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY,
    Settings.PREF_SHOW_HINTS,
    R.string.settings_category_input,
    Settings.PREF_POPUP_ON,
    Settings.PREF_VIBRATE_ON,
    Settings.PREF_SOUND_ON,
    Settings.PREF_KEY_LONGPRESS_TIMEOUT,
    R.string.settings_category_clipboard_history,
    Settings.PREF_ENABLE_CLIPBOARD_HISTORY,
    Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME,
    Settings.PREF_SUGGEST_CLIPBOARD_CONTENT,
    Settings.PREF_ALWAYS_INCOGNITO_MODE,
)

internal val textCorrectionItems = listOf(
    SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY,
    R.string.settings_category_correction,
    Settings.PREF_AUTO_CORRECTION,
    Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT,
    Settings.PREF_AUTO_CAP,
    Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD,
    Settings.PREF_BLOCK_POTENTIALLY_OFFENSIVE,
    R.string.settings_category_suggestions,
    Settings.PREF_SHOW_SUGGESTIONS,
    Settings.PREF_BIGRAM_PREDICTIONS,
    Settings.PREF_SUGGEST_EMOJIS,
    Settings.PREF_INLINE_EMOJI_SEARCH,
    Settings.PREF_KEY_USE_PERSONALIZED_DICTS,
)

internal val gestureTypingItems = listOf(
    Settings.PREF_GESTURE_INPUT,
    Settings.PREF_GESTURE_PREVIEW_TRAIL,
    Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT,
    Settings.PREF_SPACE_HORIZONTAL_SWIPE,
    Settings.PREF_SPACE_VERTICAL_SWIPE,
    Settings.PREF_DELETE_SWIPE,
)

internal val aboutItems = listOf(
    SettingsWithoutKey.APP,
    SettingsWithoutKey.VERSION,
    SettingsWithoutKey.LICENSE,
)

class SettingsContainer(context: Context) {
    private val list = createSettings(context)
    private val map: Map<String, Setting> = HashMap<String, Setting>(list.size).apply {
        list.forEach {
            if (put(it.key, it) != null)
                throw IllegalArgumentException("key $it added twice")
        }
    }

    operator fun get(key: Any): Setting? = map[key]

    private val searchable = (preferencesItems + textCorrectionItems + gestureTypingItems + aboutItems)
        .filterIsInstance<String>().map { map.getValue(it) }

    fun filter(searchTerm: String): List<Setting> {
        val term = searchTerm.lowercase()
        val results = mutableSetOf<Setting>()
        searchable.forEach { setting -> if (setting.title.lowercase().startsWith(term)) results.add(setting) }
        searchable.forEach { setting -> if (setting.title.lowercase().split(' ').any { it.startsWith(term) }) results.add(setting) }
        searchable.forEach { setting ->
            if (setting.description?.lowercase()?.split(' ')?.any { it.startsWith(term) } == true)
                results.add(setting)
        }
        return results.toList()
    }
}

@Immutable
class Setting(
    context: Context,
    val key: String,
    @StringRes titleId: Int,
    @StringRes descriptionId: Int? = null,
    private val content: @Composable (Setting) -> Unit
) {
    val title = context.getString(titleId)
    val description = descriptionId?.let { context.getString(it) }

    @Composable
    fun Preference() {
        content(this)
    }
}

// intentionally not putting individual debug settings in here so user knows the context
private fun createSettings(context: Context) = createAboutSettings(context) +
        createCorrectionSettings(context) + createPreferencesSettings(context) +
        createAdvancedSettings(context) +
        createGestureTypingSettings(context)

object SettingsWithoutKey {
    const val EDIT_PERSONAL_DICTIONARY = "edit_personal_dictionary"
    const val APP = "app"
    const val VERSION = "version"
    const val LICENSE = "license"
    const val HIDDEN_FEATURES = "hidden_features"
    const val GITHUB = "github"
    const val GITHUB_WIKI = "github_wiki"
    const val COMMUNITY_LINKS = "community_links"
    const val SAVE_LOG = "save_log"
    const val BACKUP_RESTORE = "backup_restore"
    const val DEBUG_SETTINGS = "screen_debug"
    const val LOAD_GESTURE_LIB = "load_gesture_library"
    const val BACKGROUND_IMAGE = "background_image"
    const val BACKGROUND_IMAGE_LANDSCAPE = "background_image_landscape"
    const val CUSTOM_FONT = "custom_font"
    const val CUSTOM_EMOJI_FONT = "custom_emoji_font"
}
