// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context

/** Reads plain-text clipboard content for the paste key. No history is kept. */
class ClipboardHistoryManager(private val context: Context) {
    fun onCreate() {}
    fun onDestroy() {}

    fun getPrimaryClipIfText(): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
            clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
        ) {
            return clip.getItemAt(0)?.coerceToText(context)?.toString()
        }
        return null
    }
}
