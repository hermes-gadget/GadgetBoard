// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.content.ComponentName
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import java.security.MessageDigest
import java.util.UUID

/** One explicit request per process. Nothing from the editor is saved across process death. */
internal object ToolExchange {
    enum class Action(val title: Int) {
        IMAGE(R.string.typing_media), SCAN(R.string.typing_scan), TRANSLATE(R.string.typing_translate)
    }

    data class Target(val app: String, val uid: Int, val field: Int, val contextDigest: List<Byte>,
                      val hasSelection: Boolean) {
        fun matches(ime: LatinIME) = this == capture(ime)

        companion object {
            fun capture(ime: LatinIME): Target? {
                if (!allowed()) return null
                val editor = ime.currentInputEditorInfo ?: return null
                val uid = ime.currentInputBinding?.uid ?: return null
                val connection = ime.currentInputConnection ?: return null
                val before = connection.getTextBeforeCursor(40, 0) ?: return null
                val selected = connection.getSelectedText(0).orEmpty()
                val after = connection.getTextAfterCursor(40, 0) ?: return null
                if (selected.length > MAX_SELECTION) return null
                val digest = MessageDigest.getInstance("SHA-256")
                for (text in listOf(before, selected, after)) {
                    digest.update(text.length.toString().toByteArray())
                    digest.update(':'.code.toByte())
                    digest.update(text.toString().toByteArray())
                }
                return Target(editor.packageName ?: return null, uid, editor.fieldId,
                    digest.digest().asList(), selected.isNotEmpty())
            }
        }
    }

    data class Result(val text: String? = null, val image: KeyboardMedia? = null, val error: Int? = null) {
        fun discard() { image?.file?.delete() }
    }

    class Request(val target: Target, val action: Action, val processor: ComponentName? = null,
                  val source: String? = null) {
        val id = UUID.randomUUID().toString()
        val expires = SystemClock.elapsedRealtime() + 5 * 60_000
        var result: Result? = null
    }

    private var pending: Request? = null
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    const val MAX_SELECTION = 4096

    fun allowed() = Settings.getValues().run {
        !mIsLocked && !mIncognitoModeEnabled && !mInputAttributes.mIsPasswordField &&
            mInputAttributes.mIsGeneralTextInput && !mInputAttributes.mNoLearning
    }

    fun start(ime: LatinIME, request: Request): Boolean {
        if (!request.target.matches(ime)) return false
        pending?.let { cancel(it.id) }
        pending = request
        val id = request.id
        // The timer must not hold a reference to the editor, selected text or result.
        handler.postDelayed({ cancel(id) }, 5 * 60_000)
        val intent = Intent(ime, ToolActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            .putExtra("request", id)
        return runCatching { ime.startActivity(intent) }.onFailure { cancel(id) }.isSuccess
    }

    fun get(id: String?): Request? = pending?.takeIf {
        it.id == id && it.expires > SystemClock.elapsedRealtime()
    }

    fun cancel(id: String) {
        if (pending?.id != id) return
        pending?.result?.discard()
        pending = null
    }

    fun takeReady(): Request? {
        val request = pending ?: return null
        if (request.result == null) return null
        if (request.expires <= SystemClock.elapsedRealtime()) {
            cancel(request.id)
            return null
        }
        pending = null
        return request
    }
}
