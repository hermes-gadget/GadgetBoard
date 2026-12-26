// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.debug

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputContentInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

@SuppressLint("NewApi") // debug-only test editor; run on the API 34 emulator
class GifTestEditorActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val padding = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        status = TextView(this).apply {
            text = "Waiting for a GIF…"
            setTextIsSelectable(true)
        }
        val editor = TestEditor(this)
        root.addView(status, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.addView(editor, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        editor.requestFocus()
    }

    private fun onCommitted(description: String, bytes: ByteArray?) {
        val head = bytes?.take(6)?.joinToString("") { it.toInt().toChar().toString() }
        val summary = "COMMIT mime=$description bytes=${bytes?.size} head=$head"
        Log.i(TAG, summary)
        runOnUiThread { status.text = summary }
    }

    inner class TestEditor(context: android.content.Context) : EditText(context) {
        init {
            hint = "GIF test field"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
        }

        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
            val base = super.onCreateInputConnection(outAttrs) ?: return null
            outAttrs.contentMimeTypes = arrayOf("image/gif")
            return object : InputConnectionWrapper(base, true) {
                override fun commitContent(inputContentInfo: InputContentInfo, flags: Int, opts: Bundle?): Boolean {
                    val bytes = try {
                        context.contentResolver.openInputStream(inputContentInfo.contentUri)?.use { it.readBytes() }
                    } catch (e: Exception) {
                        Log.w(TAG, "reading committed GIF failed", e)
                        null
                    }
                    onCommitted(inputContentInfo.description.getMimeType(0) ?: "?", bytes)
                    return true
                }
            }
        }
    }

    companion object {
        private const val TAG = "GifTestEditor"
    }
}
