// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/** One worker per scan. No camera, storage permission, clipboard or service. */
internal object TextScanner {
    @Synchronized
    private fun model(context: Context): File {
        val root = File(context.noBackupFilesDir, "ocr-7d4322bd")
        val model = File(root, "tessdata/eng.traineddata")
        if (!model.isFile) {
            val folder = requireNotNull(model.parentFile)
            folder.mkdirs()
            val temp = File.createTempFile("ocr-", ".part", folder)
            try {
                context.assets.open("ocr/eng.traineddata").use { from ->
                    temp.outputStream().use { from.copyTo(it) }
                }
                check(temp.renameTo(model))
            } finally {
                temp.delete()
            }
        }
        return root
    }

    fun read(context: Context, media: KeyboardMedia): String {
        val bitmap = decode(media.file, 2200)
        try {
            val detector = TessBaseAPI()
            try {
                check(detector.init(model(context).absolutePath, "eng", TessBaseAPI.OEM_LSTM_ONLY))
                detector.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
                detector.setImage(bitmap)
                var text = detector.getUTF8Text().orEmpty().trim()
                if (text.isBlank()) {
                    detector.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
                    detector.setImage(bitmap)
                    text = detector.getUTF8Text().orEmpty().trim()
                }
                return text.also { require(it.isNotEmpty() && it.length <= 16384) }
            } finally {
                detector.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun decode(file: File, limit: Int): Bitmap {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        require(options.outWidth > 0 && options.outHeight > 0)
        options.inJustDecodeBounds = false
        options.inPreferredConfig = Bitmap.Config.ARGB_8888
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > limit) {
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        }
        val image = requireNotNull(BitmapFactory.decodeFile(file.path, options))
        val rotation = runCatching { ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
            .getOrDefault(1)
        val angle = when (rotation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return image
        }
        return Bitmap.createBitmap(image, 0, 0, image.width, image.height, Matrix().apply { setRotate(angle) }, true)
            .also { if (it !== image) image.recycle() }
    }
}
