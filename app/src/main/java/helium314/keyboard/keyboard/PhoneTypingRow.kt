// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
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

/** Actions beneath the spacebar, placed like the iPhone 14 iOS 26 keyboard:
 *  the emoji or language key on the left and a circular dictation button on the right. */
class PhoneTypingRow(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    private val target get() = minOf(56.dpToPx(resources), (current?.width ?: width) / 6)
    private val colour get() = Settings.getValues().mColors
    private var current: KeyboardId? = null
    private var onPress: ((Int) -> Unit)? = null
    private var hasVoice = false
    private var multipleLanguages = false
    private var onGif: (() -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
    }

    fun bind(ime: LatinIME, id: KeyboardId) {
        isVisible = id.usesPhoneRow(context)
        onGif = { ime.launchGifSearch() }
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
        val margin = (id.width * .108f - target / 2f).roundToInt().coerceAtLeast(0)
        setPadding(margin, 0, margin, 0)
        addLanguageOrEmojiKey(languages)
        spacer()
        addGifKey()
        spacer()
        if (voice) addMicKey() else spacer()
        requestLayout()
    }

    private fun addLanguageOrEmojiKey(languages: Boolean) {
        val view: View = if (languages) {
            ImageButton(context, null, R.attr.suggestionWordStyle).apply {
                setImageDrawable(KeyboardIconsSet.instance.getNewDrawable(KeyboardIconsSet.NAME_LANGUAGE_SWITCH_KEY, context))
                contentDescription = current?.languageSwitchDescription(context)
            }.also { addAction(it, KeyCode.LANGUAGE_SWITCH) }
        } else {
            addAction(createToolbarKey(context, ToolbarKey.EMOJI), KeyCode.EMOJI)
        }
        view.setOnLongClickListener {
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            true
        }
    }

    private fun addMicKey() {
        val mic = ImageButton(context, null, R.attr.suggestionWordStyle).apply {
            setImageDrawable(KeyboardIconsSet.instance.getNewDrawable(ToolbarKey.VOICE.name, context))
            setColorFilter(Color.WHITE)
            background = ContextCompat.getDrawable(context, R.drawable.ios_mic_background)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val pad = 11.dpToPx(resources)
            setPadding(pad, pad, pad, pad)
            contentDescription = context.getString(R.string.voice_dictation_description)
        }
        mic.setOnClickListener { onPress?.invoke(KeyCode.VOICE_INPUT) }
        val size = 46.dpToPx(resources)
        val lp = LayoutParams(size, size).apply { gravity = Gravity.CENTER_VERTICAL }
        addView(mic, lp)
    }

    private fun addGifKey() {
        val label = TextView(context).apply {
            setText(R.string.gif_search_key)
            contentDescription = context.getString(R.string.gif_search_title)
            setTextColor(colour.get(ColorType.KEY_TEXT))
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 15f * resources.displayMetrics.density)
            isAllCaps = false
        }
        label.setOnClickListener { onGif?.invoke() }
        addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    private fun spacer() = addView(View(context), LayoutParams(0, 1, 1f))

    private fun addAction(view: View, code: Int): View {
        if (view is ImageButton) colour.setColor(view, ColorType.TOOL_BAR_KEY)
        view.background = null
        view.setPadding(0, 0, 0, 0)
        if (view is ImageButton) view.scaleType = ImageView.ScaleType.CENTER_INSIDE
        view.setOnClickListener { onPress?.invoke(code) }
        addView(view, LayoutParams(target, LayoutParams.MATCH_PARENT))
        return view
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Account for Android's own controls. Keep the accessories wide and use the
        // full accessibility target for spoken navigation; font scale must not move the keys.
        val nav = ViewCompat.getRootWindowInsets(this)?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom
            ?: 24.dpToPx(resources)
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enlarged = manager.isTouchExplorationEnabled
        val height = PhoneGeometry.accessoryHeight(current?.width ?: MeasureSpec.getSize(widthMeasureSpec),
            resources.displayMetrics.density, nav, enlarged)
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }
}
