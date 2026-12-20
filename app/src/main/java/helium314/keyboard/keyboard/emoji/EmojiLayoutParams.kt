/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */
package helium314.keyboard.keyboard.emoji

import android.content.res.Resources
import android.view.View
import android.widget.LinearLayout
import androidx.viewpager2.widget.ViewPager2
import helium314.keyboard.keyboard.PhoneGeometry
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ResourceUtils
import kotlin.math.roundToInt

/** Use the measured frame to keep the editor still while switching to the picker. */
internal class EmojiLayoutParams(res: Resources, sourceHeight: Int = 0) {
    val totalHeight: Int
    val emojiKeyboardHeight: Int

    init {
        val sv = Settings.getValues()
        val density = res.displayMetrics.density
        // A restored panel may open before any alphabet keyboard has been laid out.
        totalHeight = if (sourceHeight > 0) sourceHeight else {
            val actions = if (sv.mIsFloatingKeyboard || res.configuration.screenHeightDp < 600) 0
                else (PhoneGeometry.ACCESSORY_CONTENT_DP * density).roundToInt()
            ResourceUtils.getKeyboardHeight(res, sv) +
                res.getDimensionPixelSize(R.dimen.config_suggestions_strip_height) + actions
        }
        val searchHeight = (SEARCH_HEIGHT_DP * density).roundToInt()
        val bottomRowKeyboardHeight = res.getDimensionPixelSize(R.dimen.config_emoji_bottom_bar_height)
        emojiKeyboardHeight = (totalHeight - searchHeight - bottomRowKeyboardHeight)
            .coerceAtLeast((80f * density).roundToInt())
    }

    fun setEmojiListProperties(vp: ViewPager2) {
        val lp = vp.layoutParams as LinearLayout.LayoutParams
        lp.height = 0
        lp.weight = 1f
        lp.bottomMargin = 0
        vp.layoutParams = lp
    }

    fun setCategoryPageIdViewProperties(v: View) {
        v.visibility = View.GONE
        val lp = v.layoutParams as LinearLayout.LayoutParams
        lp.height = 0
        v.layoutParams = lp
    }

    companion object {
        const val SEARCH_HEIGHT_DP = 46f
    }
}
