// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.gif

import helium314.keyboard.latin.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GifResult(val slug: String, val title: String, val previewUrl: String, val gifUrl: String)

/** Minimal KLIPY GIF client: trending and keyword search, no ads and no tracking. */
object KlipyGifs {
    private const val BASE = "https://api.klipy.com/api/v1"

    val isConfigured: Boolean get() = BuildConfig.GIF_API_KEY.isNotBlank()

    suspend fun trending(page: Int = 1, perPage: Int = 24): List<GifResult> =
        fetch("gifs/trending?page=$page&per_page=$perPage")

    suspend fun search(query: String, page: Int = 1, perPage: Int = 24): List<GifResult> =
        fetch("gifs/search?page=$page&per_page=$perPage&q=${URLEncoder.encode(query, "UTF-8")}")

    private suspend fun fetch(path: String): List<GifResult> = withContext(Dispatchers.IO) {
        val key = BuildConfig.GIF_API_KEY.trim()
        if (key.isEmpty()) throw IOException("Klipy API key is missing")
        val connection = URL("$BASE/$key/$path").openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        try {
            val code = connection.responseCode
            if (code != 200) throw IOException("Klipy HTTP $code")
            parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    fun parse(body: String): List<GifResult> {
        val root = JSONObject(body)
        if (!root.optBoolean("result", false)) throw IOException("Klipy request failed")
        val data = root.optJSONObject("data")?.optJSONArray("data") ?: return emptyList()
        val results = ArrayList<GifResult>(data.length())
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            if (item.has("type") && item.optString("type") != "gif") continue
            val file = item.optJSONObject("file") ?: continue
            val preview = pickUrl(file, "jpg", listOf("sm", "md", "xs", "hd")) ?: continue
            val gif = pickUrl(file, "gif", listOf("md", "sm", "hd", "xs")) ?: continue
            results.add(GifResult(item.optString("slug"), item.optString("title"), preview, gif))
        }
        return results
    }

    private fun pickUrl(file: JSONObject, type: String, sizes: List<String>): String? {
        for (size in sizes) {
            val url = file.optJSONObject(size)?.optJSONObject(type)?.optString("url")
            if (!url.isNullOrBlank()) return url
        }
        return null
    }
}
