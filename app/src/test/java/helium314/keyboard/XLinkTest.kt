package helium314.keyboard

import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.common.Links
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.dictionary.getKnownDictionariesForLocale
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class XLinkTest { // Without the X, SubtypeTests fail with ClassCastException. WTF?
    @Test fun knownDictionaries() {
        val context = ApplicationProvider.getApplicationContext<App>()
        val entries = context.assets.open("dictionaries_in_dict_repo.txt").bufferedReader().useLines {
            lines -> lines.filter { it.isNotBlank() }.toList()
        }
        val locales = entries.map {
            val locale = if (it.startsWith("cldr,")) it.substringAfter(',')
                else it.substringAfter('_').substringBefore("__")
            locale.constructLocale()
        }.distinct()
        val urls = locales.flatMap { getKnownDictionariesForLocale(it, context) }.map { it.second }.toSet()
        val prefix = Links.DICTIONARY_URL + Links.DICTIONARY_DOWNLOAD_SUFFIX
        val paths = entries.map {
            if (it.startsWith("cldr,")) Links.DICTIONARY_EMOJI_CLDR_SUFFIX + "emoji_" + it.substringAfter(',') + ".dict"
            else Links.DICTIONARY_NORMAL_SUFFIX + it + ".dict"
        }.toSet()
        assertEquals(paths.map { prefix + it }.toSet(), urls)
        if (BuildConfig.BUILD_TYPE == "runTests") return

        // A single tree lookup covers all paths without rate-limiting hundreds of requests.
        val api = Links.DICTIONARY_URL.replace("codeberg.org/", "codeberg.org/api/v1/repos/")
        val tree = JSONObject(fetch("$api/git/trees/main?recursive=true", withBody = true))
        assertTrue(!tree.getBoolean("truncated"), "Incomplete dictionary listing")
        val files = tree.getJSONArray("tree")
        val remote = (0 until files.length()).map { files.getJSONObject(it).getString("path") }.toSet()
        assertEquals(emptySet(), paths - remote)
    }

    @Test fun readmeLinks() {
        val file = File("../README.md")
        val linkRegex = "(?:https?:\\/\\/.)?(?:www\\.)?[-a-zA-Z0-9@%._\\+~#=]{2,256}\\.[a-z]{2,6}\\b(?:[-a-zA-Z0-9@:%_\\+.~#?&\\/\\/=]*)".toRegex()
        val links = linkRegex.findAll(file.readText())
        links.forEach {
            if (it.value.contains("heli", true))
                checkLink(it.value.trim('.'))
        }
    }

    @Test fun layoutsLinks() {
        val file = File("../layouts.md")
        val linkRegex = "(?:https?:\\/\\/.)?(?:www\\.)?[-a-zA-Z0-9@%._\\+~#=]{2,256}\\.[a-z]{2,6}\\b(?:[-a-zA-Z0-9@:%_\\+.~#?&\\/\\/=]*)".toRegex()
        val links = linkRegex.findAll(file.readText())
        links.forEach {
            if (it.value.contains("heli", true))
                checkLink(it.value)
        }
    }

    @Test fun layoutsLinksInternal() {
        val file = File("../layouts.md")
        val internalLinkRegex = "app/src/\\b(?:[-a-zA-Z0-9@:%_\\+.~#?&\\/\\/=]*)".toRegex()
        val links = internalLinkRegex.findAll(file.readText())
        links.forEach {
            checkLink(it.value.replace("app/src", Links.GITHUB + "/blob/main/app/src"))
        }
    }

    @Test fun otherLinks() {
        listOf(Links.LICENSE, Links.LAYOUT_WIKI_URL, Links.WIKI_URL, Links.CUSTOM_LAYOUTS, Links.CUSTOM_COLORS).forEach {
            checkLink(it)
        }
    }

    private fun checkLink(link: String) {
        // Hosted runners can receive bot challenges on otherwise valid sites.
        // Debug runs still check each live URL, including the wiki contents.
        if (BuildConfig.BUILD_TYPE == "runTests") {
            val uri = java.net.URI(link)
            assertTrue(uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank(), link)
            return
        }
        val isWiki = link.contains("wiki/")
        val body = fetch(link, withBody = isWiki)
        if (isWiki) assertTrue("Create new page" !in body, link)
    }

    private fun fetch(link: String, withBody: Boolean): String {
        for (attempt in 0..2) {
            val connection = URL(link).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10000
                connection.readTimeout = 20000
                if (!withBody) connection.requestMethod = "HEAD"
                val status = connection.responseCode
                if (status == 429 || status in 500..599)
                    throw IOException("HTTP $status at $link")
                assertEquals(200, status, link)
                return if (withBody) connection.inputStream.bufferedReader().use { it.readText() } else ""
            } catch (error: IOException) {
                if (attempt == 2) throw IOException("Cannot verify $link", error)
            } finally {
                connection.disconnect()
            }
            Thread.sleep(1000L shl attempt)
        }
        error("Cannot verify $link")
    }
}
