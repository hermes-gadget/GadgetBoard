// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isNotEmpty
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

/** Keep the same vertical grid when a field changes the keys or hides the actions. */
internal fun KeyboardId.usesPhoneGeometry(context: Context): Boolean {
    val config = context.resources.configuration
    return config.orientation == Configuration.ORIENTATION_PORTRAIT &&
        config.smallestScreenWidthDp < 600 && config.screenHeightDp >= 600 &&
        !oneHandedModeEnabled && !isSplitLayout && !Settings.getValues().mIsFloatingKeyboard &&
        (element.takesFunctionalKeys || element.isNumberLayout) && !numberRowEnabled
}

/** Only ordinary text inputs have the phone action keys and simplified bottom row. */
internal fun KeyboardId.usesPhoneRow(context: Context) =
        usesPhoneGeometry(context) && !isPasswordInput && !deviceLocked &&
        mode in listOf(KeyboardMode.TEXT, KeyboardMode.IM) && element.isAlphaOrSymbol &&
        subtype.locale.language == "en" && subtype.mainLayoutName == "qwerty"

/** Actions beneath the spacebar, placed like the iPhone 14 iOS 26 keyboard:
 *  an outlined emoji or language key on the left and an outlined dictation icon on the right. */
class PhoneTypingRow(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {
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
        // Keep the band under password and number layouts even when it has no icons.
        isVisible = id.usesPhoneGeometry(context)
        if (!id.usesPhoneRow(context)) {
            onPress = null
            current = null
            if (isNotEmpty()) {
                removeAllViews()
                setPadding(0, 0, 0, 0)
            }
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
        val margin = (id.width * .108f - target / 2f).roundToInt().coerceAtLeast(0)
        setPadding(margin, 0, margin, 0)
        addLanguageOrEmojiKey(languages)
        spacer()
        if (voice) addMicKey()
        requestLayout()
    }

    private fun addLanguageOrEmojiKey(languages: Boolean) {
        val view = if (languages) {
            outlinedButton(KeyboardIconsSet.instance.getNewDrawable(KeyboardIconsSet.NAME_LANGUAGE_SWITCH_KEY, context),
                current?.languageSwitchDescription(context)).also { addAction(it, KeyCode.LANGUAGE_SWITCH) }
        } else {
            outlinedButton(ContextCompat.getDrawable(context, R.drawable.ic_gadgetboard_emoji),
                context.getString(R.string.emoji)).also { addAction(it, KeyCode.EMOJI) }
        }
        view.setOnLongClickListener {
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            true
        }
    }

    private fun addMicKey() {
        val mic = outlinedButton(ContextCompat.getDrawable(context, R.drawable.ic_gadgetboard_mic),
            context.getString(R.string.voice_dictation_description))
        mic.setOnClickListener { onPress?.invoke(KeyCode.VOICE_INPUT) }
        addView(mic, LayoutParams(target, LayoutParams.MATCH_PARENT))
    }

    private fun outlinedButton(drawable: android.graphics.drawable.Drawable?, description: CharSequence?) =
        ImageButton(context, null, R.attr.suggestionWordStyle).apply {
            background = null
            setImageDrawable(drawable)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val horizontal = (target - 40.dpToPx(resources)).coerceAtLeast(0) / 2
            setPadding(horizontal, 0, horizontal, 0)
            contentDescription = description
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                defaultFocusHighlightEnabled = false
            colour.setColor(this, ColorType.TOOL_BAR_KEY)
        }

    private fun spacer() = addView(View(context), LayoutParams(0, 1, 1f))

    private fun addAction(view: View, code: Int): View {
        if (view is ImageButton) colour.setColor(view, ColorType.TOOL_BAR_KEY)
        view.background = null
        if (view is ImageButton) view.scaleType = ImageView.ScaleType.FIT_CENTER
        view.setOnClickListener { onPress?.invoke(code) }
        addView(view, LayoutParams(target, LayoutParams.MATCH_PARENT))
        return view
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Account for Android's own controls. Keep the accessories wide and use the
        // full accessibility target for spoken navigation. Font scale must not move the keys.
        val nav = (parent as? KeyboardFrame)?.navigationBottom ?: 0
        val accessibility = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val density = resources.displayMetrics.density
        val height = PhoneGeometry.accessoryHeight(current?.width ?: MeasureSpec.getSize(widthMeasureSpec),
            density, nav, accessibility.isTouchExplorationEnabled)
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }
}
