// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebView;
import android.widget.EditText;

/** A synthetic chat or document in a process separate from the keyboard window probe. */
public final class RichEditor extends Activity {
    private EditText field;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (getIntent().getBooleanExtra("browser", false)) {
            WebView page = new WebView(this);
            page.getSettings().setBlockNetworkLoads(true);
            page.getSettings().setAllowFileAccess(false);
            page.getSettings().setAllowContentAccess(false);
            page.getSettings().setJavaScriptEnabled(false);
            page.loadData("<!doctype html><meta name='viewport' content='width=device-width'>"
                    + "<textarea aria-label='Message' spellcheck='true' autocorrect='on' "
                    + "autocapitalize='none' style='font-size:24px;width:320px;height:160px'>"
                    + "my </textarea>", "text/html", "UTF-8");
            setContentView(page);
            return;
        }
        boolean writer = getPackageName().endsWith("writer");
        field = new EditText(this);
        field.setId(12345);
        int flags = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT |
                InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        if (getIntent().getBooleanExtra("web", false)) flags |= InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT;
        field.setInputType(flags);
        if (getIntent().getBooleanExtra("gif", false)) {
            // Advertise rich input to the keyboard. No images leave the offline test.
            field.setOnReceiveContentListener(new String[] {"image/gif"}, (view, payload) -> payload);
        }
        field.setHint("Synthetic " + (writer ? "document" : "chat"));
        field.setGravity(Gravity.START | Gravity.TOP);
        field.setTextSize(20);
        field.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        setContentView(field);
        field.requestFocus();
        if (state != null) return;
        String text = getIntent().getStringExtra("text");
        if (text != null) {
            field.setText(text.replace('_', ' '));
            field.setSelection(getIntent().getIntExtra("cursor", text.length()));
        }
        String clip = getIntent().getStringExtra("clip");
        if (clip != null) {
            ClipData data = ClipData.newPlainText("Fixture", clip);
            if (getIntent().getBooleanExtra("sensitive", false)) {
                PersistableBundle extras = new PersistableBundle();
                extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
                data.getDescription().setExtras(extras);
            }
            getSystemService(ClipboardManager.class).setPrimaryClip(data);
        }
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && field != null) field.post(() -> getSystemService(InputMethodManager.class)
                .showSoftInput(field, InputMethodManager.SHOW_IMPLICIT));
    }
}
