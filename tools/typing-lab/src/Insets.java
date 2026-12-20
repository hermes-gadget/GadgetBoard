// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.WindowInsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Sample every animation callback while one focused editor switches input types. */
public class Insets extends Instrumentation {
    private int frames;
    private int minimum = Integer.MAX_VALUE;
    private int maximum;
    private int tolerance;
    private boolean watching;
    private String initialField;
    private int lastHeight = -1;
    private final StringBuilder changes = new StringBuilder();

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        initialField = args == null ? "normal" : args.getString("field", "normal");
        start();
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        int code = Activity.RESULT_CANCELED;
        CountDownLatch shown = new CountDownLatch(1);
        Editor editor = (Editor) startActivitySync(new Intent(getTargetContext(), Editor.class)
                .putExtra("field", initialField)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        try {
            // A cold launch may still be waiting for Android to show the IME.
            // Count from its first visible frame, including all later zeroes.
            runOnMainSync(() -> {
                tolerance = Math.round(editor.getResources().getDisplayMetrics().density * 2);
                watching = true;
                editor.text.postOnAnimation(new Runnable() {
                    @Override public void run() {
                        if (!watching) return;
                        WindowInsets insets = editor.text.getRootWindowInsets();
                        int bottom = insets == null ? 0 : insets.getInsets(WindowInsets.Type.ime()).bottom;
                        if (frames > 0 || bottom > 0) {
                            if (bottom != lastHeight && changes.length() < 1000) {
                                changes.append(" frame=").append(frames).append(" height=").append(bottom)
                                        .append(" nav=").append(insets == null ? 0
                                                : insets.getInsets(WindowInsets.Type.navigationBars()).bottom);
                                lastHeight = bottom;
                            }
                            minimum = Math.min(minimum, bottom);
                            maximum = Math.max(maximum, bottom);
                            frames++;
                            if (frames == 1) shown.countDown();
                        }
                        editor.text.postOnAnimation(this);
                    }
                });
            });
            if (!shown.await(8, TimeUnit.SECONDS))
                throw new IllegalStateException("No IME appeared for " + initialField);
            SystemClock.sleep(200);
            String[] fields = { "number", "normal", "password", "pin", "decimal", "web-password",
                    "signed", "phone", "visible-password", "date", "time", "datetime", "email",
                    "web-email", "url", "name", "address", "web", "literal", "message", "normal" };
            for (String field : fields) {
                int before = editor.connections;
                runOnMainSync(() -> editor.reset("", field, false));
                SystemClock.sleep(350);
                if (!editor.focused || before == editor.connections)
                    throw new IllegalStateException("No active input connection for " + field);
            }
            runOnMainSync(() -> watching = false);
            report.putString("measurement", "initial=" + initialField + " fields=" + fields.length + " frames=" + frames
                    + " minPx=" + minimum + " maxPx=" + maximum + " tolerancePx=" + tolerance);
            if (frames < fields.length || minimum == 0 || maximum - minimum > tolerance)
                throw new IllegalStateException("IME disappeared or changed height during restartInput" + changes);
            code = Activity.RESULT_OK;
        } catch (Exception e) {
            report.putString("failure", android.util.Log.getStackTraceString(e));
        } finally {
            runOnMainSync(() -> { watching = false; editor.finish(); });
            finish(code, report);
        }
    }
}
