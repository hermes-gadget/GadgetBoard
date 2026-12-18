// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.Defaults

/** The complete set of switches on the personal keyboard page. */
internal enum class PersonalControl(
    val key: String, val default: Boolean, @StringRes val title: Int,
    @StringRes val detail: Int? = null, val privacy: Boolean = false
) {
    Correction(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION,
        R.string.personal_correction, R.string.personal_undo),
    Glide(Settings.PREF_GESTURE_INPUT, Defaults.PREF_GESTURE_INPUT, R.string.personal_glide),
    Vibrate(Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON, R.string.personal_haptics),
    Private(Settings.PREF_ALWAYS_INCOGNITO_MODE, Defaults.PREF_ALWAYS_INCOGNITO_MODE,
        R.string.personal_private, R.string.personal_private_detail, true),
    Clipboard(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Defaults.PREF_ENABLE_CLIPBOARD_HISTORY,
        R.string.personal_clipboard, R.string.personal_clipboard_detail, true)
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
