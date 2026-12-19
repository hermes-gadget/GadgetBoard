// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.content.ClipDescription
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.view.inputmethod.EditorInfo
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import java.io.File
import java.util.UUID

/** Stage only the chosen file, never a filesystem path supplied by another app. */
internal data class KeyboardMedia(val file: File, val type: String) {
    fun insert(ime: LatinIME): Boolean {
        val editor = ime.currentInputEditorInfo ?: return false
        if (!supports(editor, type) || !file.isFile) return false
        val uri = FileProvider.getUriForFile(ime, ime.getString(R.string.clipboard_provider_authority), file)
        val content = InputContentInfoCompat(uri, ClipDescription(file.name, arrayOf(type)), null)
        val connection = ime.currentInputConnection ?: return false
        val accepted = runCatching {
            InputConnectionCompat.commitContent(connection, editor, content,
                InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
        }.getOrDefault(false)
        if (accepted) {
            // Give the recipient time to stream the image, then revoke the grant and delete it.
            scheduleRemoval(ime.applicationContext, file, uri)
        }
        return accepted
    }

    companion object {
        private const val LIMIT = 12 * 1024 * 1024
        private const val LIFETIME = 10 * 60 * 1000L
        private val extensions = mapOf("image/png" to "png", "image/gif" to "gif",
            "image/jpeg" to "jpg", "image/webp" to "webp")

        fun supports(editor: EditorInfo, type: String): Boolean = EditorInfoCompat.getContentMimeTypes(editor)
            .any { ClipDescription.compareMimeTypes(type, it) }

        fun supportsAny(editor: EditorInfo) = extensions.keys.any { supports(editor, it) }

        private fun folder(context: Context) = File(context.cacheDir, "typing-media")

        fun purge(context: Context) {
            val cutoff = System.currentTimeMillis() - LIFETIME
            folder(context).listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        }

        private fun scheduleRemoval(context: Context, file: File, uri: Uri) {
            android.os.Handler(context.mainLooper).postDelayed({
                context.revokeUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                file.delete()
            }, LIFETIME)
        }

        fun read(context: Context, uri: Uri): KeyboardMedia {
            require(uri.scheme == "content")
            require(uri.authority != context.getString(R.string.clipboard_provider_authority))
            val dir = folder(context).apply { mkdirs() }
            val temporary = File.createTempFile("picked-", ".part", dir)
            try {
                context.contentResolver.openInputStream(uri)!!.use { input ->
                    temporary.outputStream().use { output ->
                        val bytes = ByteArray(16384)
                        var size = 0
                        while (true) {
                            val count = input.read(bytes)
                            if (count < 0) break
                            size += count
                            require(size <= LIMIT)
                            output.write(bytes, 0, count)
                        }
                    }
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temporary.path, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
                    bounds.outWidth.toLong() * bounds.outHeight <= 64_000_000)
                val type = requireNotNull(bounds.outMimeType)
                val filename = "${UUID.randomUUID()}.${extensions.getValue(type)}"
                val target = File(dir, filename)
                check(temporary.renameTo(target))
                return KeyboardMedia(target, type)
            } finally {
                temporary.delete()
            }
        }

        /** Render platform emoji glyphs using local fonts. No sticker service or remote assets. */
        fun makeSticker(context: Context, first: String, second: String): KeyboardMedia {
            val target = File(folder(context).apply { mkdirs() }, "${UUID.randomUUID()}.png")
            val image = createBitmap(512, 512)
            try {
                val canvas = Canvas(image)
                val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textAlign = Paint.Align.CENTER
                }
                fun stamp(emoji: String, x: Float, y: Float, r: Float, angle: Float) {
                    canvas.withRotation(angle, x, y) {
                        pen.color = Color.WHITE
                        drawCircle(x, y, r, pen)
                        pen.textSize = r * 1.5f
                        pen.color = Color.BLACK
                        drawText(emoji, x, y - (pen.ascent() + pen.descent()) / 2, pen)
                    }
                }
                stamp(first, 203f, 212f, 184f, -12f)
                stamp(second, 347f, 352f, 144f, 13f)
                target.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                return KeyboardMedia(target, "image/png")
            } catch (e: Exception) {
                target.delete()
                throw e
            } finally {
                image.recycle()
            }
        }
    }
}
