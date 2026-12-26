// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

/** Holds a chosen GIF until the original editor is focused again. */
internal class GifSearchReturn {
    data class Result(val path: String?)

    private var request = 0L
    private var origin: EmojiSearchReturn.Editor? = null
    private var pending: Result? = null
    val active get() = origin != null

    fun begin(id: Long, editor: EmojiSearchReturn.Editor) {
        request = id
        origin = editor
        pending = null
    }

    fun receive(id: Long, result: Result): Boolean {
        if (id != request || origin == null || pending != null) return false
        pending = result
        return true
    }

    fun take(editor: EmojiSearchReturn.Editor?): Result? {
        if (editor == null || origin == null) return null
        val result = pending
        val matches = editor == origin
        if (!matches || result != null) expire(request)
        return if (matches) result else null
    }

    fun expire(id: Long) {
        if (request != id) return
        origin = null
        pending = null
    }
}
