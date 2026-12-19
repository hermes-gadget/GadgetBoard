// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import helium314.keyboard.latin.R
import helium314.keyboard.latin.tools.ToolExchange.Action
import helium314.keyboard.latin.tools.ToolExchange.Result
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Non-exported bridge to a system picker or one explicitly chosen text processor. */
class ToolActivity : ComponentActivity() {
    private val requestId get() = intent.getStringExtra("request")
    private var delivered = false

    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { response ->
        val request = ToolExchange.get(requestId)
        if (request == null || response.resultCode != RESULT_OK) {
            finish()
        } else if (request.action == Action.TRANSLATE && Build.VERSION.SDK_INT >= 23) {
            val text = runCatching {
                response.data?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            }.getOrNull()
            deliver(if (text.isNullOrBlank() || text.length > 16384)
                Result(error = R.string.typing_translation_error) else Result(text = text))
        } else {
            val uri = response.data?.data
            if (uri == null) {
                deliver(Result(error = R.string.typing_image_error))
                return@registerForActivityResult
            }
            lifecycleScope.launch {
                var file: KeyboardMedia? = null
                try {
                    val result = withContext(Dispatchers.IO) {
                        worker.withLock {
                            val image = KeyboardMedia.read(applicationContext, uri)
                            file = image
                            if (request.action == Action.SCAN)
                                Result(text = TextScanner.read(applicationContext, image))
                            else Result(image = image)
                        }
                    }
                    if (deliver(result) && result.image != null) file = null
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    deliver(Result(error = R.string.typing_image_error))
                } catch (_: LinkageError) {
                    deliver(Result(error = R.string.typing_scan_unavailable))
                } finally {
                    file?.file?.delete()
                }
            }
        }
    }

    private fun deliver(result: Result): Boolean {
        val request = ToolExchange.get(requestId)
        delivered = request != null && !isFinishing && !isDestroyed
        if (delivered) request?.result = result
        finish()
        return delivered
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val request = ToolExchange.get(requestId)
        if (request == null || state != null) {
            finish()
            return
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(ProgressBar(this@ToolActivity))
            addView(TextView(this@ToolActivity).apply {
                setText(if (request.action == Action.TRANSLATE) request.action.title else R.string.typing_loading)
            })
            addView(Button(this@ToolActivity).apply {
                setText(android.R.string.cancel)
                setOnClickListener { finish() }
            })
        })
        val action = if (request.action == Action.TRANSLATE) {
            if (Build.VERSION.SDK_INT < 23 || request.processor == null || request.source == null) {
                finish()
                return
            }
            Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").setComponent(request.processor)
                .putExtra(Intent.EXTRA_PROCESS_TEXT, request.source)
                .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/gif", "image/jpeg", "image/png", "image/webp"))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            launcher.launch(action)
        } catch (_: RuntimeException) {
            deliver(Result(error = if (request.action == Action.TRANSLATE)
                R.string.typing_translation_error else R.string.typing_missing_picker))
        }
    }

    override fun onDestroy() {
        if (!delivered) requestId?.let { ToolExchange.cancel(it) }
        super.onDestroy()
    }

    private companion object {
        val worker = Mutex()
    }
}
