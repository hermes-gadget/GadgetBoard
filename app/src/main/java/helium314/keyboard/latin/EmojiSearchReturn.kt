// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

/** Android may reconnect the editor before or after the search activity stops. */
internal class EmojiSearchReturn {
    data class Editor(val packageName: String, val fieldId: Int, val fieldName: String?,
                      val inputType: Int, val start: Int, val end: Int)
    data class Result(val emoji: String?, val closeKeyboard: Boolean)

    private var request = 0L
    private var origin: Editor? = null
    private var pending: Result? = null
    val active get() = origin != null

    fun begin(id: Long, editor: Editor) {
        request = id
        origin = editor
        pending = null
    }

    fun receive(id: Long, result: Result): Boolean {
        if (id != request || origin == null || pending != null) return false
        pending = result
        return true
    }

    fun take(editor: Editor?): Result? {
        // A null editor means search still owns the connection, or it is between fields.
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
