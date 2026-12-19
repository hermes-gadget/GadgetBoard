// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.emoji.RecentEmojis
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import helium314.keyboard.latin.tools.ToolExchange.Action
import helium314.keyboard.latin.tools.ToolExchange.Request
import helium314.keyboard.latin.tools.ToolExchange.Target
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.view.ViewCompat
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.InputView
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.dpToPx
import helium314.keyboard.latin.utils.getCodeForToolbarKey
import android.widget.LinearLayout.LayoutParams as Row

/** An in-place keyboard page. No window focus change, editor recreation or extra settings level. */
class KeyboardTools(private val ime: LatinIME, private val host: InputView) {
    private val frame: View = host.findViewById(R.id.main_keyboard_frame)
    private val context = host.context
    private val panel = LinearLayout(context)
    private val preferences get() = Settings.getValues()
    private val colors get() = preferences.mColors
    private val Int.dp get() = dpToPx(host.resources)
    private var page = false
    private var work: Job? = null
    private var staged: ToolExchange.Result? = null
    private var oldAccessibility = frame.importantForAccessibility
    private val visible get() = panel.parent != null

    fun dismiss() {
        if (!visible) return
        staged?.discard()
        staged = null
        work?.cancel()
        work = null
        frame.importantForAccessibility = oldAccessibility
        host.setToolsVisible(false)
        host.removeView(panel)
        panel.removeAllViews()
    }

    fun back(): Boolean {
        if (!visible) return false
        if (page) open() else dismiss()
        return true
    }

    private fun show(title: Int, body: View, root: Boolean = false) {
        if (preferences.mIsLocked || !host.isAttachedToWindow || frame.height <= 0) return
        staged?.discard()
        staged = null
        work?.cancel()
        work = null
        page = !root
        if (!visible) {
            oldAccessibility = frame.importantForAccessibility
            frame.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            panel.orientation = LinearLayout.VERTICAL
            panel.isClickable = true
            panel.setPadding(5.dp, 0, 5.dp, 4.dp)
            panel.setBackgroundColor(colors.get(ColorType.MAIN_BACKGROUND) or 0xff000000.toInt())
            host.setToolsVisible(true)
            host.addView(panel, FrameLayout.LayoutParams(Row.MATCH_PARENT, frame.height, Gravity.BOTTOM))
        }
        panel.removeAllViews()
        ViewCompat.setAccessibilityPaneTitle(panel, context.getString(title))
        val heading = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            if (!root) addView(button("‹", 25f) { open() }.apply {
                contentDescription = context.getString(R.string.typing_tools)
            }, Row(48.dp, 48.dp))
            addView(label(context.getString(title), 17f).apply {
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(10.dp, 0, 6.dp, 0)
                ViewCompat.setAccessibilityHeading(this, true)
            }, Row(0, Row.WRAP_CONTENT, 1f))
            addView(button("×", 23f) { dismiss() }.apply {
                contentDescription = context.getString(R.string.typing_close)
            }, Row(48.dp, 48.dp))
        }
        panel.addView(heading, Row(Row.MATCH_PARENT, Row.WRAP_CONTENT))
        panel.addView(body, Row(Row.MATCH_PARENT, 0, 1f))
    }

    private fun label(value: String, size: Float) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(colors.get(ColorType.KEY_TEXT))
    }

    private fun button(value: String, size: Float = 14f, action: () -> Unit) = label(value, size).apply {
        gravity = Gravity.CENTER
        minHeight = 48.dp
        setPadding(4.dp, 5.dp, 4.dp, 5.dp)
        background = RippleDrawable(ColorStateList.valueOf(0x336888AA),
            GradientDrawable().apply {
                setColor(this@KeyboardTools.colors.get(ColorType.KEY_BACKGROUND))
                cornerRadius = 12.dp.toFloat()
            }, null)
        isFocusable = true
        setOnClickListener {
            ime.hapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, 0, HapticEvent.KEY_PRESS)
            action()
        }
    }

    private fun tile(title: Int, key: ToolbarKey, active: Boolean = false, action: (() -> Unit)? = null): View {
        val code = getCodeForToolbarKey(key)
        return button(context.getString(title), 13f) {
            if (action != null) action() else {
                dismiss()
                ime.onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
            }
        }.apply {
            val fg = if (active) ColorType.ACTION_KEY_BACKGROUND else ColorType.TOOL_BAR_KEY
            val icon = KeyboardIconsSet.instance.getNewDrawable(key.name, context)?.mutate()
            icon?.setTint(colors.get(fg))
            icon?.setBounds(0, 0, 22.dp, 22.dp)
            setCompoundDrawables(null, icon, null, null)
            compoundDrawablePadding = 3.dp
            isSelected = active
        }
    }

    private fun tool(title: Int, drawable: Int, action: () -> Unit) =
        button(context.getString(title), 13f, action).apply {
            val icon = ContextCompat.getDrawable(context, drawable)?.mutate()
            icon?.setTint(colors.get(ColorType.TOOL_BAR_KEY))
            icon?.setBounds(0, 0, 22.dp, 22.dp)
            setCompoundDrawables(null, icon, null, null)
            compoundDrawablePadding = 3.dp
        }

    private fun message(string: Int) = KeyboardSwitcher.getInstance().showToast(context.getString(string), true)

    private fun grid(tiles: List<View>, emoji: Boolean = false): View {
        val width = frame.width / host.resources.displayMetrics.density
        val columns = if (emoji) (width / 55f).toInt().coerceIn(2, 12) else (width / (84 * host.resources.configuration.fontScale.coerceAtLeast(1f))).toInt().coerceIn(2, 6)
        val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        tiles.chunked(columns).forEach { group ->
            val row = LinearLayout(context).apply { weightSum = columns.toFloat() }
            group.forEach { tile ->
                row.addView(tile, Row(0, Row.MATCH_PARENT, 1f).apply { setMargins(3.dp, 3.dp, 3.dp, 3.dp) })
            }
            rows.addView(row, Row(Row.MATCH_PARENT, Row.WRAP_CONTENT))
        }
        return ScrollView(context).apply { addView(rows) }
    }

    fun open() {
        val entries = buildList {
            if (preferences.mClipboardHistoryEnabled) add(tile(R.string.clipboard, ToolbarKey.CLIPBOARD))
            else add(tile(R.string.paste, ToolbarKey.PASTE))
            add(tile(R.string.emoji, ToolbarKey.EMOJI))
            if (!preferences.mInputAttributes.mIsPasswordField)
                add(tool(R.string.typing_favourites, R.drawable.ic_personal_favourites) { favourites() })
            add(tile(R.string.typing_arrows, ToolbarKey.DPAD))
            add(tile(R.string.typing_number_pad, ToolbarKey.NUMPAD))
            add(tile(R.string.typing_one_handed, ToolbarKey.ONE_HANDED, preferences.mOneHandedModeEnabled))
            add(tile(R.string.typing_split, ToolbarKey.SPLIT, preferences.mIsSplitKeyboardEnabled))
            add(tile(R.string.typing_floating, ToolbarKey.FLOATING, preferences.mIsFloatingKeyboard))
            if (preferences.mInputAttributes.mVoiceAllowed)
                add(tile(R.string.typing_dictate, ToolbarKey.VOICE) { voice() })
            if (preferences.mInputAttributes.mIsGeneralTextInput && !preferences.mInputAttributes.mIsPasswordField)
                add(tool(R.string.typing_handwrite, R.drawable.ic_personal_ink) { handwrite() })
            if (ToolExchange.allowed()) {
                add(tool(R.string.typing_media, R.drawable.ic_personal_media) { choosePicture(Action.IMAGE) })
                add(tool(R.string.typing_scan, R.drawable.ic_personal_scan) { choosePicture(Action.SCAN) })
                add(tool(R.string.typing_translate, R.drawable.ic_personal_translate) { translate() })
            }
            add(tile(R.string.undo, ToolbarKey.UNDO))
            add(tile(R.string.redo, ToolbarKey.REDO))
            add(tile(R.string.select_all, ToolbarKey.SELECT_ALL))
            add(tile(R.string.settings, ToolbarKey.SETTINGS))
        }
        show(if (preferences.mIncognitoModeEnabled) R.string.typing_private_tools else R.string.typing_tools,
            grid(entries), root = true)
    }

    private fun favourites(combine: Boolean = false, first: String? = null, second: String? = null) {
        val saved = RecentEmojis.favourites()
        val examples = listOf("😂", "❤️", "👍", "🙏", "🥰", "🎉", "😊", "🔥", "🤣", "😅", "🤔", "🥳",
            "🐶", "🌈", "🍕", "⚽", "🚀", "☕", "⭐", "🌻", "🐱", "🤗", "💪", "👋", "😎", "🍰", "💯")
        val recent = if (preferences.mIncognitoModeEnabled) emptyList() else RecentEmojis.get()
        val entries = (saved + recent + examples).distinct().filterNot { SupportedEmojis.isUnsupported(it) }
        val tiles = entries.map { emoji ->
            button(emoji, 22f) {
                when {
                    !combine -> {
                        dismiss()
                        if (!preferences.mIncognitoModeEnabled) RecentEmojis.add(emoji)
                        ime.onTextInput(emoji)
                    }
                    first == null || second != null -> favourites(true, emoji)
                    else -> favourites(true, first, emoji)
                }
            }.apply {
                isSelected = emoji in saved
                if (isSelected) (background as RippleDrawable).getDrawable(0).let {
                    (it as GradientDrawable).setStroke(2.dp, colors.get(ColorType.ACTION_KEY_BACKGROUND))
                }
                if (!combine && !preferences.mIncognitoModeEnabled) setOnLongClickListener {
                    RecentEmojis.toggleFavourite(emoji)
                    favourites()
                    true
                }
            }
        }
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            if (first != null && second != null) {
                val pair = first + second
                val row = LinearLayout(context)
                row.addView(button(context.getString(R.string.typing_insert_pair, pair)) {
                    dismiss()
                    ime.onTextInput(pair)
                }, Row(0, Row.WRAP_CONTENT, 1f))
                if (ime.currentInputEditorInfo?.let { KeyboardMedia.supports(it, "image/png") } == true) {
                    row.addView(button(context.getString(R.string.typing_sticker)) {
                        createSticker(first, second)
                    }, Row(0, Row.WRAP_CONTENT, 1f).apply { marginStart = 5.dp })
                }
                addView(row)
            } else if (combine) {
                addView(label((first ?: "") + " " + context.getString(R.string.typing_emoji_pair), 14f))
            } else {
                if (!preferences.mIncognitoModeEnabled)
                    addView(label(context.getString(R.string.typing_favourite_help), 14f).apply {
                        setPadding(6.dp, 0, 6.dp, 5.dp)
                    })
                addView(button(context.getString(R.string.typing_combine)) { favourites(true) })
            }
            addView(grid(tiles, true), Row(Row.MATCH_PARENT, 0, 1f))
        }
        show(if (combine) R.string.typing_combine else R.string.typing_favourites, form)
    }

    private fun createSticker(first: String, second: String) {
        if (work?.isActive == true) return
        work = CoroutineScope(Dispatchers.Main).launch {
            val item = withContext(Dispatchers.IO) {
                runCatching { KeyboardMedia.makeSticker(context, first, second) }.getOrNull()
            }
            if (item == null || !item.insert(ime)) {
                item?.file?.delete()
                message(R.string.personal_unsupported_content)
            } else dismiss()
        }
    }

    private fun sheet(title: Int, content: LinearLayout.() -> Unit) {
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10.dp, 4.dp, 10.dp, 4.dp)
            content()
        }
        show(title, ScrollView(context).apply { addView(form) })
    }

    private fun LinearLayout.explain(value: String) {
        addView(label(value, 16f).apply { setPadding(2.dp, 6.dp, 2.dp, 14.dp) })
    }

    private fun LinearLayout.option(value: String, action: () -> Unit) {
        addView(button(value, 15f, action), Row(Row.MATCH_PARENT, Row.WRAP_CONTENT).apply {
            bottomMargin = 6.dp
        })
    }

    private fun handwrite() {
        val choices = LinearLayout(context)
        var uppercase = false
        var offered: List<Char> = emptyList()
        lateinit var pad: InkPad
        fun LinearLayout.key(view: View, weight: Float = 1f) {
            addView(view, Row(0, Row.WRAP_CONTENT, weight).apply { setMargins(2.dp, 0, 2.dp, 0) })
        }
        fun offer(candidates: List<Char>) {
            offered = candidates
            choices.removeAllViews()
            for (candidate in candidates) {
                val value = (if (uppercase) candidate else candidate.lowercaseChar()).toString()
                choices.key(button(value, 21f) {
                    ime.onTextInput(value)
                    pad.clear()
                })
            }
        }
        pad = InkPad(context).apply {
            inkColor = colors.get(ColorType.KEY_TEXT)
            this.choices = ::offer
            background = GradientDrawable().apply {
                setColor(this@KeyboardTools.colors.get(ColorType.KEY_BACKGROUND))
                cornerRadius = 12.dp.toFloat()
            }
        }
        val controls = LinearLayout(context).apply {
            key(button("Aa", 16f) {
                uppercase = !uppercase
                getChildAt(0).isSelected = uppercase
                offer(offered)
            }.apply { contentDescription = context.getString(R.string.typing_switch_case) })
            key(button(context.getString(R.string.typing_clear_ink)) { pad.clear() })
            key(button(context.getString(R.string.spoken_description_space)) {
                ime.onTextInput(" ")
                pad.clear()
            }, 1.5f)
            key(button("⌫", 20f) {
                if (offered.isNotEmpty()) pad.clear()
                else ime.onCodeInput(KeyCode.DELETE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
            }.apply { contentDescription = context.getString(R.string.spoken_description_delete) })
        }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(choices, Row(Row.MATCH_PARENT, 48.dp))
            addView(pad, Row(Row.MATCH_PARENT, 0, 1f).apply { setMargins(2.dp, 3.dp, 2.dp, 3.dp) })
            addView(controls, Row(Row.MATCH_PARENT, Row.WRAP_CONTENT))
        }
        show(R.string.typing_handwrite, body)
    }

    private fun choosePicture(action: Action) {
        val target = Target.capture(ime) ?: return message(R.string.typing_no_target)
        val info = ime.currentInputEditorInfo ?: return
        if (action == Action.IMAGE && !KeyboardMedia.supportsAny(info))
            return message(R.string.personal_unsupported_content)
        sheet(action.title) {
            explain(if (action == Action.SCAN) context.getString(R.string.typing_scan_help)
                else context.getString(R.string.typing_media_help, target.app))
            option(context.getString(R.string.typing_pick)) { startRequest(Request(target, action)) }
        }
    }

    private fun startRequest(request: Request) {
        if (ToolExchange.start(ime, request)) dismiss()
        else message(R.string.typing_no_target)
    }

    /** A picker can temporarily disconnect the IME. Only review on return to the original field. */
    fun onEditorReady() {
        host.post {
            if (!host.isShown || frame.height <= 0 || !ime.isInputViewShown) return@post
            val request = ToolExchange.takeReady() ?: return@post
            val result = request.result ?: return@post
            if (request.target.matches(ime)) review(request.target, request.action, result)
            else {
                result.discard()
                message(R.string.typing_no_target)
            }
        }
    }

    private fun review(target: Target, action: Action, result: ToolExchange.Result) {
        result.error?.let { return message(it) }
        val image = result.image
        if (image != null && ime.currentInputEditorInfo?.let { KeyboardMedia.supports(it, image.type) } != true) {
            result.discard()
            return message(R.string.personal_unsupported_content)
        }
        sheet(action.title) {
            if (image == null) {
                explain(result.text.orEmpty())
            } else {
                explain(context.getString(R.string.typing_media_review, image.type, target.app))
            }
            val title = if (target.hasSelection && image == null) R.string.typing_replace else R.string.typing_insert
            option(context.getString(title)) {
                when {
                    !target.matches(ime) -> message(R.string.typing_no_target)
                    image != null -> {
                        if (image.insert(ime)) staged = null
                        else message(R.string.personal_unsupported_content)
                    }
                    result.text != null -> ime.onTextInput(result.text)
                }
                dismiss()
            }
            option(context.getString(R.string.typing_cancel)) { dismiss() }
        }
        if (visible) staged = result else result.discard()
    }

    private fun translate() {
        val length = ime.currentInputConnection?.getSelectedText(0)?.length ?: 0
        if (length == 0) return message(R.string.typing_no_selection)
        if (length > ToolExchange.MAX_SELECTION) return message(R.string.typing_selection_limit)
        val target = Target.capture(ime) ?: return message(R.string.typing_no_target)
        val language = preferences.mLocale
        val device = context.applicationContext
        sheet(R.string.typing_translate) { explain(context.getString(R.string.typing_check_languages)) }
        work = CoroutineScope(Dispatchers.Main).launch {
            val options = try {
                TranslationOptions.find(device, language)
            } catch (_: RuntimeException) {
                if (isActive) message(R.string.typing_translation_error)
                return@launch
            }
            if (!visible || !isActive) return@launch
            sheet(R.string.typing_translate) {
                val heading = if (options.local.isEmpty()) R.string.typing_no_languages else R.string.typing_local_languages
                explain(context.getString(heading, language.displayLanguage))
                for (pair in options.local) option(pair.label) { onDeviceTranslation(target, pair) }
                if (options.other.isNotEmpty()) explain(context.getString(R.string.typing_external_languages))
                for (provider in options.other) option(provider.label) {
                    sheet(R.string.typing_translate) {
                        explain(context.getString(R.string.typing_external_warning, provider.label, provider.component.packageName))
                        option(context.getString(R.string.typing_proceed)) {
                            val text = ime.currentInputConnection?.getSelectedText(0)?.toString()
                            if (!text.isNullOrEmpty() && text.length <= ToolExchange.MAX_SELECTION)
                                startRequest(Request(target, Action.TRANSLATE, provider.component, text))
                            else message(R.string.typing_no_target)
                        }
                        option(context.getString(R.string.typing_cancel)) { dismiss() }
                    }
                }
            }
        }
    }

    private fun onDeviceTranslation(target: Target, pair: TranslationOptions.Language) {
        if (!target.matches(ime)) return message(R.string.typing_no_target)
        val text = ime.currentInputConnection?.getSelectedText(0)?.toString() ?: return
        sheet(R.string.typing_translate) { explain(context.getString(R.string.typing_translating)) }
        work = CoroutineScope(Dispatchers.Main).launch {
            val translated = try { pair.translate(text) } catch (_: RuntimeException) { null }
            if (!visible || !isActive) return@launch
            when {
                !target.matches(ime) -> { dismiss(); message(R.string.typing_no_target) }
                translated == null -> { open(); message(R.string.typing_translation_error) }
                else -> review(target, Action.TRANSLATE, ToolExchange.Result(text = translated))
            }
        }
    }

    fun voice() {
        if (!preferences.mInputAttributes.mVoiceAllowed || preferences.mIsLocked) return
        val imm = RichInputMethodManager.getInstance()
        val provider = imm.voiceProvider()
        val explanation = if (provider == null) context.getString(R.string.typing_voice_offline)
            else context.getString(R.string.typing_voice_warning, provider.loadLabel(ime.packageManager))
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10.dp, 4.dp, 10.dp, 4.dp)
            addView(label(explanation, 16f).apply { setPadding(0, 6.dp, 0, 16.dp) })
            if (provider == null) {
                addView(button(context.getString(R.string.typing_system_keyboards)) {
                    dismiss()
                    ime.startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
            } else {
                addView(button(context.getString(R.string.typing_start_voice, provider.loadLabel(ime.packageManager))) {
                    if (imm.voiceProvider()?.id == provider.id) {
                        dismiss()
                        imm.switchToShortcutIme(ime, provider.id)
                    } else voice()
                })
            }
        }
        show(R.string.typing_dictate, ScrollView(context).apply { addView(form) })
    }
}
