// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.database

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.settings.Settings
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ClipboardExpiryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun time() = 1_700_000_000_000L + SystemClock.uptimeMillis()
    private val dao = run {
        // The app keeps its database handle for the lifetime of a process. Start
        // each test with a clean table, and tie wall time to the paused looper.
        assertNotNull(ClipboardDao.getInstance(context)).clear()
        ClipboardDao(Database.getInstance(context), ::time).apply { clear() }
    }

    @AfterTest fun reset() {
        dao.listener = null
        dao.clear()
    }

    private fun advance(minutes: Long) =
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(minutes, TimeUnit.MINUTES)

    private fun storedCount(): Int =
        Database.getInstance(context).readableDatabase.rawQuery("SELECT COUNT(*) FROM CLIPBOARD", null)
            .use { it.moveToFirst(); it.getInt(0) }

    @Test fun expiresWhileVisibleAndKeptItemsSurviveUntilUnpinned() {
        val removed = mutableListOf<Pair<Int, Int>>()
        dao.listener = object : ClipboardDao.Listener {
            override fun onClipInserted(position: Int) = Unit
            override fun onClipMoved(oldPosition: Int, newPosition: Int) = Unit
            override fun onClipsRemoved(position: Int, count: Int) { removed += position to count }
        }
        dao.addClip(time(), false, "keep")
        val keep = dao.getAt(0).id
        dao.togglePinned(keep)
        dao.addClip(time(), false, "expire")
        val temporary = dao.getAll().single { !it.isPinned }.id
        advance(9)
        assertEquals(2, dao.count())
        advance(1)
        assertNull(dao.get(temporary))
        assertEquals(1, storedCount())
        assertEquals(listOf(1 to 1), removed)
        assertTrue(dao.get(keep)!!.isPinned)
        dao.togglePinned(keep)
        advance(10)
        assertEquals(0, dao.count())
        assertEquals(0, storedCount())
        dao.listener = null
    }

    @Test fun stricterLegacyExpiryIsRespectedAndUnlimitedIsCapped() {
        val prefs = context.getSharedPreferences("clipboard-upgrade", Context.MODE_PRIVATE)
        val key = Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME
        for (minutes in listOf(121, 120, 0)) {
            prefs.edit { putInt(key, minutes) }
            assertEquals(10, ClipboardDao.retentionMinutes(prefs))
        }
        prefs.edit { putInt(key, 2) }
        val shorter = ClipboardDao(Database.getInstance(context), ::time, ClipboardDao.retentionMinutes(prefs))
        shorter.addClip(time() - 120_000, false, "already expired")
        shorter.addClip(time(), false, "current")
        advance(1)
        assertEquals(1, shorter.count())
        advance(1)
        assertEquals(0, shorter.count())
        assertEquals(0, storedCount())
    }

    @Test fun stalePrimaryCannotReappearAndRecopyRestartsTheTimer() {
        dao.addClip(time() - 600_000, false, "stale")
        assertEquals(0, dao.count())
        dao.addClip(time(), false, "again")
        advance(6)
        dao.addClip(time(), false, "again")
        advance(6)
        assertEquals(1, dao.count())
        advance(4)
        assertEquals(0, storedCount())
    }

    @Test fun clearsOnlyUnpinnedAndUnlinksCachedFiles() {
        val unpinned = File(ClipboardDao.clipFilesDir, "temporary.png").apply { writeText("fixture") }
        dao.insertNewEntry(time(), false, "picture", unpinned.name, listOf("image/png"), context)
        dao.addClip(time(), true, "pin")
        dao.clearNonPinned()
        assertFalse(unpinned.exists())
        assertEquals("pin", dao.getAt(0).text)
        assertEquals(1, storedCount())
        dao.clear()
        assertEquals(0, storedCount())
    }
}
