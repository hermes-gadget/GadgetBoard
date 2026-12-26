// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/** Transparent helper for requesting microphone access from the IME service. */
class DictationPermissionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            finish()
            return
        }
        val launcher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }
        // On rotation the activity result registry reattaches to the existing prompt.
        if (savedInstanceState == null) launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}
