// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

public class Editor extends Activity {
    EditText text;
    volatile boolean focused;
    volatile int connections;
    volatile long textChangedAt;
    volatile int keyboardTop;
    volatile int screenWidth;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        text = new EditText(this) {
            @Override public InputConnection onCreateInputConnection(EditorInfo info) {
                InputConnection connection = super.onCreateInputConnection(info);
                if (connection != null) connections++;
                return connection;
            }
        };
        text.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void afterTextChanged(android.text.Editable s) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                textChangedAt = android.os.SystemClock.uptimeMillis();
            }
        });
        text.setTextSize(18);
        text.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        text.setHint("Keyboard test • synthetic input only");
        text.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        text.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            Rect frame = new Rect();
            text.getWindowVisibleDisplayFrame(frame);
            keyboardTop = frame.bottom;
            screenWidth = frame.width();
        });
        setContentView(text);
        text.requestFocus();
        reset("", "normal", false);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        focused = hasFocus;
        if (hasFocus) text.post(() -> getSystemService(InputMethodManager.class)
                .showSoftInput(text, InputMethodManager.SHOW_IMPLICIT));
    }

    void reset(String prefix, String mode, boolean learn) {
        int flags = InputType.TYPE_CLASS_TEXT;
        switch (mode) {
            case "web":
                flags |= InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT |
                        InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
                break;
            case "password": flags |= InputType.TYPE_TEXT_VARIATION_PASSWORD; break;
            case "email": flags |= InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; break;
            case "url": flags |= InputType.TYPE_TEXT_VARIATION_URI; break;
            case "literal": flags |= InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS; break;
            default: flags |= InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        }
        text.setRawInputType(flags);
        text.setImeOptions(EditorInfo.IME_ACTION_DONE |
                (learn ? 0 : EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING));
        text.setText(prefix);
        text.setSelection(prefix.length());
        getSystemService(InputMethodManager.class).restartInput(text);
    }
}
