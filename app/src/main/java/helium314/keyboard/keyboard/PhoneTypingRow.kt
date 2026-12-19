// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.content.res.Configuration
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import helium314.keyboard.accessibility.languageSwitchDescription
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.createToolbarKey
import helium314.keyboard.latin.utils.dpToPx
import kotlin.math.roundToInt

/** Measurements from the full-width 390 point keyboard. Keep special-purpose fields intact. */
internal fun KeyboardId.usesPhoneRow(context: Context): Boolean {
    val config = context.resources.configuration
    return config.orientation == Configuration.ORIENTATION_PORTRAIT &&
        config.smallestScreenWidthDp < 600 && config.screenHeightDp >= 600 &&
        !oneHandedModeEnabled && !isSplitLayout && !Settings.getValues().mIsFloatingKeyboard &&
        !isPasswordInput && !deviceLocked && !numberRowEnabled &&
        mode in listOf(KeyboardMode.TEXT, KeyboardMode.IM) && element.isAlphaOrSymbol &&
        subtype.locale.language == "en" && subtype.mainLayoutName == "qwerty"
}

/** Accessory actions beneath the spacebar. They do not participate in the letter hit boxes. */
class PhoneTypingRow(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    private val target get() = minOf(56.dpToPx(resources), (current?.width ?: width) / 6)
    private val colour get() = Settings.getValues().mColors
    private var current: KeyboardId? = null
    private var onPress: ((Int) -> Unit)? = null
    private var hasVoice = false
    private var multipleLanguages = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
    }

    fun bind(ime: LatinIME, id: KeyboardId) {
        isVisible = id.usesPhoneRow(context)
        if (!isVisible) {
            onPress = null
            current = null
            return
        }
        val voice = Settings.getValues().mShowsVoiceInputKey
        val languages = SubtypeSettings.getEnabledSubtypes(true).size > 1
        if (current == id && voice == hasVoice && languages == multipleLanguages) return
        current = id
        hasVoice = voice
        multipleLanguages = languages
        onPress = { code ->
            ime.hapticAndAudioFeedback(code, 0, HapticEvent.KEY_PRESS)
            ime.onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        }
        removeAllViews()
        val margin = (id.width * .108f - target/2f).roundToInt().coerceAtLeast(0)
        setPadding(margin, 0, margin, 0)
        addAction(createToolbarKey(context, ToolbarKey.EMOJI), KeyCode.EMOJI)
        spacer()
        punctuation(',', R.string.personal_comma)
        if (languages) {
            val description = id.languageSwitchDescription(context)
            val globe = ImageButton(context, null, R.attr.suggestionWordStyle).apply {
                setImageDrawable(KeyboardIconsSet.instance.getNewDrawable(KeyboardIconsSet.NAME_LANGUAGE_SWITCH_KEY, context))
                contentDescription = description
            }
            addAction(globe, KeyCode.LANGUAGE_SWITCH)
        }
        punctuation('.', R.string.personal_period)
        spacer()
        if (voice) addAction(createToolbarKey(context, ToolbarKey.VOICE), KeyCode.VOICE_INPUT)
        else addAction(createToolbarKey(context, ToolbarKey.DPAD), KeyCode.DPAD)
        requestLayout()
    }

    private fun spacer() = addView(View(context), LayoutParams(0, 1, 1f))

    private fun punctuation(mark: Char, description: Int) {
        val key = TextView(context, null, R.attr.suggestionWordStyle).apply {
            gravity = Gravity.CENTER
            text = mark.toString()
            contentDescription = context.getString(description)
            includeFontPadding = false
            textSize = 23f
            setTextColor(colour.get(ColorType.TOOL_BAR_KEY))
        }
        addAction(key, mark.code)
    }

    private fun addAction(view: View, code: Int) {
        if (view is ImageButton) colour.setColor(view, ColorType.TOOL_BAR_KEY)
        view.background = null
        view.setPadding(0, 0, 0, 0)
        if (view is ImageButton) view.scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
        view.setOnClickListener { onPress?.invoke(code) }
        addView(view, LayoutParams(target, LayoutParams.MATCH_PARENT))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Account for Android's own controls. Keep the accessories wide and use the
        // full accessibility target for larger text or spoken navigation.
        val nav = ViewCompat.getRootWindowInsets(this)?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom
            ?: 24.dpToPx(resources)
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as android.view.accessibility.AccessibilityManager
        val enlarged = resources.configuration.fontScale > 1.2f || manager.isTouchExplorationEnabled
        val height = PhoneGeometry.accessoryHeight(current?.width ?: MeasureSpec.getSize(widthMeasureSpec),
            resources.displayMetrics.density, nav, enlarged)
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }
}
