// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

/** A transport fixture. Never opens a microphone or claims to recognise speech. */
public final class Voice extends InputMethodService {
    @Override public View onCreateInputView() {
        LinearLayout strip = new LinearLayout(this);
        for (boolean insert : new boolean[]{false, true}) {
            Button action = new Button(this);
            action.setText(insert ? "Say test" : "Cancel");
            action.setOnClickListener(v -> {
                if (insert) getCurrentInputConnection().commitText("Hello, world! ", 1);
                switchToPreviousInputMethod();
            });
            strip.addView(action, new LinearLayout.LayoutParams(0, 160, 1f));
        }
        return strip;
    }
}
