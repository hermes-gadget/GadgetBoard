// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.util.AttributeSet
import android.view.WindowInsets
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import helium314.keyboard.latin.settings.Settings

// The IME's caption bar can extend above the gesture pill and take its own taps.
private val WindowInsetsCompat.controlsBottom: Int
    get() = getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.captionBar()).bottom

/**
 * All docked layouts share the navigation clearance, including the emoji picker.
 * Android can reserve the space outside the input view or draw its controls on top of it.
 * Only the unconsumed insets dispatched to the frame need space inside the keyboard.
 */
class KeyboardFrame(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {
    private var overlap = 0
    internal var phoneWidth = 0
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Android can replace the input view inside an existing IME window.
        // Request the unconsumed insets before its first layout. Waiting until
        // after layout briefly puts the last row underneath the system bar.
        requestApplyInsets()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val bottom = WindowInsetsCompat.toWindowInsetsCompat(insets, this).controlsBottom
        if (overlap != bottom) {
            overlap = bottom
            requestLayout()
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val navigationBottom = maxOf(overlap, ViewCompat.getRootWindowInsets(this)?.controlsBottom ?: 0)
        val bottom = if (Settings.getValues().mIsFloatingKeyboard) 0 else
            PhoneGeometry.bottomPadding(resources.displayMetrics.density, navigationBottom, overlap, phoneWidth)
        if (bottom != paddingBottom) setPadding(paddingLeft, paddingTop, paddingRight, bottom)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
