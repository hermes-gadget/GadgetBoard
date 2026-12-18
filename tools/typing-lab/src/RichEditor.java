// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ClipDescription;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.view.inputmethod.InputContentInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import java.io.InputStream;
import java.io.OutputStream;

/** Two isolated recipient packages. One consumes framework content, one uses a raw IME grant. */
public final class RichEditor extends Activity {
    private EditText field;
    private final String[] types = { "image/png", "image/webp", "image/jpeg", "image/gif" };

    private void receive(Uri uri, String description) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
            if (bounds.outWidth <= 0 || !description.equals(bounds.outMimeType)) throw new IllegalStateException();
            field.setText("Received " + description + " " + bounds.outWidth + "x" + bounds.outHeight);
        } catch (Exception error) {
            field.setText("Unreadable media");
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (getIntent().getBooleanExtra("seed", false)) seed();
        boolean custom = getPackageName().endsWith("writer");
        field = new EditText(this) {
            @Override public InputConnection onCreateInputConnection(EditorInfo out) {
                InputConnection original = super.onCreateInputConnection(out);
                if (!custom || original == null) return original;
                out.contentMimeTypes = types;
                return new InputConnectionWrapper(original, false) {
                    @Override public boolean commitContent(InputContentInfo item, int flags, Bundle opts) {
                        if ((flags & InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) == 0) return false;
                        item.requestPermission();
                        try {
                            receive(item.getContentUri(), item.getDescription().getMimeType(0));
                            return true;
                        } finally {
                            item.releasePermission();
                        }
                    }
                };
            }
        };
        if (!custom) field.setOnReceiveContentListener(types, (view, payload) -> {
            ClipData data = payload.getClip();
            if (data.getItemCount() != 1 || data.getItemAt(0).getUri() == null) return payload;
            receive(data.getItemAt(0).getUri(), data.getDescription().getMimeType(0));
            return null;
        });
        field.setId(12345);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT |
                InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setHint("Synthetic " + (custom ? "document" : "chat"));
        field.setGravity(Gravity.START | Gravity.TOP);
        field.setTextSize(20);
        field.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        setContentView(field);
        field.requestFocus();
        if (getIntent().getBooleanExtra("selection", false)) {
            field.setText("good morning");
            field.selectAll();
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
        if (focus) field.post(() -> getSystemService(InputMethodManager.class)
                .showSoftInput(field, InputMethodManager.SHOW_IMPLICIT));
    }

    private void seed() {
        for (String type : new String[]{"gif", "png"}) {
            ContentValues metadata = new ContentValues();
            metadata.put(MediaStore.MediaColumns.DISPLAY_NAME, "Lab." + type);
            metadata.put(MediaStore.MediaColumns.MIME_TYPE, "image/" + type);
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, metadata);
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if ("gif".equals(type)) {
                    out.write(Base64.decode("R0lGODlhAQABAIABAAAAAP///yH5BAEAAAEALAAAAAABAAEAAAICRAEAOw==", 0));
                } else {
                    Bitmap image = Bitmap.createBitmap(1200, 230, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(image);
                    canvas.drawColor(Color.WHITE);
                    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    paint.setTextSize(110);
                    canvas.drawText("London bridge", 80, 160, paint);
                    image.compress(Bitmap.CompressFormat.PNG, 100, out);
                    image.recycle();
                }
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        }
    }
}
