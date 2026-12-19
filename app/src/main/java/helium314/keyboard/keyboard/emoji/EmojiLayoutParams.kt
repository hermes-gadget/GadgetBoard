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
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ResourceUtils
import kotlin.math.roundToInt

/** Height of the picker: the key grid height plus the suggestion strip and accessory row it replaces. */
internal fun emojiPickerHeight(res: Resources): Int {
    val density = res.displayMetrics.density
    val strip = res.getDimensionPixelSize(R.dimen.config_suggestions_strip_height)
    return ResourceUtils.getKeyboardHeight(res, Settings.getValues()) + strip + (68f * density).roundToInt()
}

internal class EmojiLayoutParams(res: Resources) {
    val emojiKeyboardHeight: Int
    val bottomRowKeyboardHeight: Int

    init {
        val sv = Settings.getValues()
        val density = res.displayMetrics.density
        val totalHeight = emojiPickerHeight(res)
        // Top "Search Emoji" field plus the category/ABC/delete bar (46 dp + 24 dp home-indicator cushion).
        val searchHeight = (SEARCH_HEIGHT_DP * density).roundToInt()
        val bottomBarHeight = (BOTTOM_BAR_HEIGHT_DP * density).roundToInt()
        emojiKeyboardHeight = (totalHeight - searchHeight - bottomBarHeight).coerceAtLeast((80f * density).roundToInt())
        bottomRowKeyboardHeight = (BOTTOM_CONTENT_DP * density).roundToInt()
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
        const val BOTTOM_CONTENT_DP = 46f
        const val HOME_CUSHION_DP = 24f
        const val BOTTOM_BAR_HEIGHT_DP = BOTTOM_CONTENT_DP + HOME_CUSHION_DP
    }
}
