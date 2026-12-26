// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.inputmethod.CursorAnchorInfo
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.InputView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputConnection
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import kotlin.math.ceil
import kotlin.math.roundToInt

/** A non-interactive drawing in our own IME window. Never puts speculative text in the editor. */
internal class InlineCompletion(private val host: InputView, private val connection: RichInputConnection) {
    private var anchor: CursorAnchorInfo? = null
    private var prefix = ""
    private var ending = ""
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xff808080.toInt() }
    private val preview = object : View(host.context) {
        override fun onDraw(canvas: Canvas) = canvas.drawText(ending, 0f, -paint.ascent(), paint)
    }
    private val draw = Runnable { drawIfCurrent() }

    fun clear() {
        cancel()
        anchor = null
        prefix = ""
        ending = ""
    }

    private fun cancel() {
        host.removeCallbacks(draw)
        host.overlay.remove(preview)
    }

    private fun allowed(): Boolean {
        val sv = Settings.getValues()
        return sv.mSuggestionsEnabled && !sv.mIncognitoModeEnabled && !sv.mIsFloatingKeyboard &&
            sv.mInputAttributes.mIsGeneralTextInput && !connection.hasSlowInputConnection()
    }

    fun cursor(info: CursorAnchorInfo?) {
        cancel()
        anchor = info?.takeIf { allowed() && it.selectionStart >= 0 && it.selectionStart == it.selectionEnd &&
            it.insertionMarkerFlags and CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION != 0 &&
            it.insertionMarkerFlags and CursorAnchorInfo.FLAG_IS_RTL == 0 }
        schedule()
    }

    fun update(words: SuggestedWords) {
        cancel()
        prefix = ""
        ending = ""
        if (words.inputStyle != InputStyle.TYPING || words.willAutoCorrect || words.isObsoleteSuggestions || !allowed()) return
        val typed = words.typedWordInfoOrNull?.word ?: return
        val candidate = words.drop(1).take(2).firstOrNull {
            it.sourceDict.mDictType == Dictionary.TYPE_MAIN && !it.isPossiblyOffensive &&
                isCompletion(typed, it)
        } ?: return
        prefix = typed
        ending = candidate.word.drop(prefix.length)
        schedule()
    }

    private fun schedule() {
        if (ending.isEmpty() || anchor == null) return
        // Draw only after the editor and strip agree and the user has paused.
        host.postDelayed(draw, 140L)
    }

    private fun drawIfCurrent() {
        val position = anchor ?: return
        if (!host.isShown || !allowed() || connection.hasSelection() ||
            connection.expectedSelectionEnd != position.selectionEnd ||
            position.composingText?.toString() != prefix ||
            position.composingTextStart + prefix.length != position.selectionEnd ||
            connection.getTextBeforeCursor(prefix.length, 0)?.toString() != prefix ||
            connection.getTextAfterCursor(1, 0)?.isEmpty() != true) return
        val x = position.insertionMarkerHorizontal
        val coords = floatArrayOf(x, position.insertionMarkerTop, x, position.insertionMarkerBaseline,
            x, position.insertionMarkerBottom)
        position.matrix.mapPoints(coords)
        if (coords.any { !it.isFinite() }) return
        val origin = IntArray(2)
        host.getLocationOnScreen(origin)
        val density = host.resources.displayMetrics.density
        val line = coords[5] - coords[1]
        if (line !in 10f*density..52f*density || coords[3] !in coords[1]..coords[5]) return
        // Compose reports the bottom of its cursor rectangle as the baseline.
        // Centre the glyphs inside that line box instead of drawing below the word.
        val lineBox = coords[3] == coords[5]
        paint.textSize = if (lineBox) line * 2f / 3f else line * .82f
        val baseline = if (lineBox) (coords[1] + coords[5] - paint.ascent() - paint.descent()) / 2f
            else coords[3]
        val left = (coords[0] - origin[0] + density).roundToInt()
        val top = (baseline - origin[1] + paint.ascent()).roundToInt()
        val right = left + ceil(paint.measureText(ending)).toInt() + 2
        val bottom = top + ceil(paint.descent() - paint.ascent()).toInt() + 1
        if (left < 0 || top < 0 || right > host.width - 8*density ||
            bottom > host.findViewById<View>(R.id.main_keyboard_frame).top) return
        preview.layout(left, top, right, bottom)
        host.overlay.add(preview)
        preview.invalidate()
    }

    companion object {
        // LatinIME's native typing engine also tags prefix extensions as ordinary corrections.
        internal fun isCompletion(typed: String, candidate: SuggestedWordInfo): Boolean =
            (candidate.kind == SuggestedWordInfo.KIND_COMPLETION ||
                candidate.kind == SuggestedWordInfo.KIND_CORRECTION) &&
                suffix(typed, candidate.word) != null

        internal fun suffix(typed: String, candidate: String): String? =
            if (typed.length in 3..32 && candidate.length - typed.length in 2..16 &&
                candidate.startsWith(typed) && candidate.all { it in 'a'..'z' || it in 'A'..'Z' })
                candidate.drop(typed.length)
            else null
    }
}
