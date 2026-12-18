// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Fixed reply to exactly one synthetic phrase. Tests Android transport only. */
public final class Processor extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if ("good morning".contentEquals(getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))) {
            setResult(RESULT_OK, new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, "bonjour"));
        }
        finish();
    }
}
