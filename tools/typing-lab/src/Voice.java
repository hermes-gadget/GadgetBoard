// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.InputConnection;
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
                if (insert) {
                    // commitText is asynchronous across processes. Get the editor's
                    // acknowledgement before Android invalidates this connection.
                    InputConnection editor = getCurrentInputConnection();
                    String phrase = "Hello, world! ";
                    if (editor == null || !editor.commitText(phrase, 1)
                            || !phrase.equals(String.valueOf(editor.getTextBeforeCursor(phrase.length(), 0)))) {
                        action.setText("Editor did not accept test phrase");
                        return;
                    }
                }
                switchToPreviousInputMethod();
            });
            strip.addView(action, new LinearLayout.LayoutParams(0, 160, 1f));
        }
        return strip;
    }
}
