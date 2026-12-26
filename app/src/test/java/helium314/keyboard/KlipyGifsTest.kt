// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.view.inputmethod.EditorInfo
import androidx.core.view.inputmethod.EditorInfoCompat
import helium314.keyboard.compat.EditorInfoCompatUtils
import helium314.keyboard.keyboard.gif.KlipyGifs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
class KlipyGifsTest {
    @Test fun onlyOfferGifsToCompatibleEditors() {
        val info = EditorInfo()
        assertEquals(false, EditorInfoCompatUtils.acceptsGif(null))
        assertEquals(false, EditorInfoCompatUtils.acceptsGif(info))
        for (mime in listOf("image/gif", "image/*", "*/*")) {
            EditorInfoCompat.setContentMimeTypes(info, arrayOf("text/plain", mime))
            assertEquals(true, EditorInfoCompatUtils.acceptsGif(info), mime)
        }
        EditorInfoCompat.setContentMimeTypes(info, arrayOf("image/png", "video/*"))
        assertEquals(false, EditorInfoCompatUtils.acceptsGif(info))
    }

    @Test fun parsesGifItemsAndSkipsAds() {
        val body = """
            {"result":true,"data":{"data":[
              {"id":1,"slug":"cat-one","title":"Cat","type":"gif",
               "file":{"hd":{"gif":{"url":"https://x/hd.gif","width":400,"height":300,"size":10}},
                       "md":{"gif":{"url":"https://x/md.gif","width":200,"height":150,"size":5},
                             "jpg":{"url":"https://x/md.jpg","width":200,"height":150,"size":1}},
                       "sm":{"jpg":{"url":"https://x/sm.jpg","width":100,"height":75,"size":1}},
                       "xs":{"jpg":{"url":"https://x/xs.jpg","width":50,"height":38,"size":1}}}},
              {"id":2,"slug":"ad","type":"ad","content":"https://ad"},
              {"id":3,"slug":"no-file","title":"Empty","type":"gif"}
            ]}}
        """.trimIndent()
        val results = KlipyGifs.parse(body)
        assertEquals(1, results.size)
        assertEquals("cat-one", results[0].slug)
        assertEquals("Cat", results[0].title)
        assertEquals("https://x/sm.jpg", results[0].previewUrl)
        assertEquals("https://x/md.gif", results[0].gifUrl)
    }

    @Test fun rejectsUnsuccessfulResponse() {
        assertFailsWith<IOException> { KlipyGifs.parse("""{"result":false}""") }
    }
}
