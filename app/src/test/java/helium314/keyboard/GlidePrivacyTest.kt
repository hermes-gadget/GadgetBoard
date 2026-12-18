// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.database.Database
import helium314.keyboard.latin.utils.ToolbarKey
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** No gesture recorder, research table or attachment provider in the personal build. */
@RunWith(RobolectricTestRunner::class)
class GlidePrivacyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun freshStorageHasNoGestureTable() {
        val tables = Database.getInstance(context).readableDatabase.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table'", null).use { rows ->
            buildList { while (rows.moveToNext()) add(rows.getString(0).uppercase()) }
        }
        assertTrue("CLIPBOARD" in tables)
        assertFalse("GESTURE_DATA" in tables)
    }

    @Test fun noGestureSharingProvider() {
        @Suppress("DEPRECATION")
        val providers = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS)
            .providers.orEmpty()
        assertTrue(providers.any { it.name.endsWith("ClipboardContentProvider") && !it.exported })
        assertFalse(providers.any { it.name.contains("Gesture") })
    }

    @Test fun noRecordingControl() {
        assertFalse(ToolbarKey.entries.any { it.name.contains("GATHERING") })
    }
}
