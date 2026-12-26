// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.graphics.PointF;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.InputDevice;
import android.view.MotionEvent;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class Replay extends Instrumentation {
    Editor editor;
    Keyboard keys;
    private Bundle options;
    UiAutomation ui;
    private String ime;
    private String mode = "";

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        options = args;
        start();
    }

    void delay(long ms) { if (ms > 0) SystemClock.sleep(ms); }

    private String selected() {
        return Settings.Secure.getString(getContext().getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        int code = Activity.RESULT_CANCELED;
        try (BufferedReader input = new BufferedReader(new InputStreamReader(
                getContext().openFileInput("cases.jsonl"), "UTF-8"))) {
            ime = selected();
            if (!options.getString("ime").equals(ime)) throw new IllegalStateException("Wrong IME");
            editor = (Editor) startActivitySync(new Intent(getTargetContext(), Editor.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            ui = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
            AccessibilityServiceInfo info = ui.getServiceInfo();
            info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                    | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
            ui.setServiceInfo(info);
            delay(1600);
            String line;
            while ((line = input.readLine()) != null) {
                JSONObject test = new JSONObject(line);
                JSONObject result = runCase(test);
                Bundle progress = new Bundle();
                progress.putString("sample", result.toString());
                sendStatus(1, progress);
            }
            code = Activity.RESULT_OK;
        } catch (Exception e) {
            report.putString("failure", android.util.Log.getStackTraceString(e));
        } finally {
            if (editor != null) runOnMainSync(editor::finish);
            finish(code, report);
        }
    }

    private void checkKeyboard() {
        if (!ime.equals(selected()) || !editor.focused) throw new IllegalStateException("Focus or IME changed");
        if (keys != null && keys.top == editor.keyboardTop && keys.width == editor.screenWidth) return;
        for (int i = 0; i < 8; i++) {
            delay(300);
            try {
                keys = new Keyboard(ui, editor, mode.equals("password"));
                return;
            } catch (IllegalStateException e) {
                if (i == 7) throw e;
            }
        }
    }

    void send(long start, int action, PointF p) {
        if (!editor.focused || keys.top != editor.keyboardTop || keys.width != editor.screenWidth)
            throw new IllegalStateException("Editor moved during stroke");
        MotionEvent ev = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, p.x, p.y, 0);
        ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            if (!ui.injectInputEvent(ev, false)) throw new IllegalStateException("Injection rejected");
        } finally { ev.recycle(); }
    }

    private long pressed, released;
    private boolean symbols;

    private void switchPage() {
        // 123 and ABC occupy the same lower-left corner on the phone layout.
        tapPoint(new PointF(keys.width * .09f, keys.first + 3 * keys.pitch));
        symbols = !symbols;
        delay(90);
    }

    void tap(char c) {
        // GadgetBoard 5.1 moved punctuation off the letter keyboard. Gboard
        // and earlier builds have their own dedicated full-stop key.
        if (c != '<' && ime.startsWith("helium314.keyboard.personal/")) {
            boolean onSymbols = (c == '.' || c == ',') && !keys.hasPunctuation(c);
            if (symbols != onSymbols) switchPage();
        }
        tapPoint(keys.key(c));
    }

    private void tapPoint(PointF p) {
        pressed = SystemClock.uptimeMillis();
        send(pressed, MotionEvent.ACTION_DOWN, p);
        delay(10);
        released = SystemClock.uptimeMillis();
        send(pressed, MotionEvent.ACTION_UP, p);
        delay(42);
    }

    // The study's letter coordinates use Q as the origin. Map the entire trace
    // to the visible grid, without moving individual taps towards their targets.
    private void replayTouches(String text, JSONArray points, JSONArray grid) throws Exception {
        float q = (float) grid.getDouble(0), first = (float) grid.getDouble(2);
        float step = ((float) grid.getDouble(1) - q) / 9;
        float pitch = ((float) grid.getDouble(3) - first) / 2;
        PointF space = new PointF((float) grid.getDouble(4), (float) grid.getDouble(5));
        if (!text.matches("[a-z ]+") || points.length() != text.length()
                || !(step > .08f * keys.width && step < .11f * keys.width)
                || !(Math.abs(first - keys.first) < .25f * keys.pitch
                && Math.abs(pitch - keys.pitch) < .15f * keys.pitch)
                || !(Math.abs(space.x - keys.width / 2f) < keys.width / 8f
                && Math.abs(space.y - keys.first - 3 * keys.pitch) < .4f * keys.pitch))
            throw new IllegalStateException("Touch study layout changed");
        for (int i = 0; i < text.length(); i++) {
            JSONArray point = points.getJSONArray(i);
            if (i > 0) delay(pressed + Math.max(85, Math.min(450, point.getInt(2))) - SystemClock.uptimeMillis());
            if (text.charAt(i) == ' ') {
                tapPoint(space);
            } else {
                float x = q + step * (point.getInt(0) / 1000f);
                float y = first + pitch * (point.getInt(1) / 1000f);
                // Keep outliers inside the three letter rows of the test IME.
                tapPoint(new PointF(Math.max(1f, Math.min(keys.width - 1f, x)),
                        Math.max(first - .48f * pitch, Math.min(first + 2.48f * pitch, y))));
            }
        }
    }

    long stroke(String word, int duration, String variation) {
        List<PointF> path = new ArrayList<>();
        for (int i = 0; i < word.length(); ++i) {
            PointF a = keys.key(word.charAt(i));
            if (i > 0) {
                PointF b = path.get(path.size()-1);
                int steps = Math.max(2, (int)Math.ceil(Math.hypot(b.x-a.x,b.y-a.y)*40/keys.width));
                for (int j = 1; j < steps; j++) path.add(new PointF(
                        b.x+(a.x-b.x)*j/steps, b.y+(a.y-b.y)*j/steps));
            }
            path.add(a);
        }
        long start = SystemClock.uptimeMillis();
        for (int i = 0; i < path.size(); ++i) {
            float t = (float)i / (path.size()-1);
            if (variation.equals("pause")) t = t * .75f + (t > .5f ? .25f : 0);
            delay(start + Math.round(t * duration) - SystemClock.uptimeMillis());
            PointF point = path.get(i);
            if (variation.equals("noise")) point.offset((float)Math.sin(17*t)*keys.width*.012f,
                    (float)Math.cos(21*t)*keys.width*.012f);
            if (variation.equals("offset")) point.offset(.026f * keys.width, -.018f * keys.width);
            send(start, i == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_MOVE, point);
        }
        released = SystemClock.uptimeMillis();
        send(start, MotionEvent.ACTION_UP, path.get(path.size()-1));
        // IPC after ACTION_UP cannot change the duration seen by the keyboard.
        return released - start;
    }

    String content() {
        AtomicReference<String> text = new AtomicReference<>();
        runOnMainSync(() -> text.set(editor.text.getText().toString()));
        return text.get();
    }

    // One tap only. Record a late input connection independently of the final value.
    private void settle(JSONObject result, String timing) throws Exception {
        long deadline = released + 750;
        for (;;) {
            long now = SystemClock.uptimeMillis();
            long changed = editor.textChangedAt;
            if (changed >= released && now - changed >= 60) {
                result.put(timing, changed - released);
                return;
            }
            if (now >= deadline) return;
            delay(12);
        }
    }

    private JSONObject runCase(JSONObject test) throws Exception {
        JSONObject result = replayCase(test);
        // Observe any undo on the same page before preparing the next field.
        if (symbols) switchPage();
        return result;
    }

    private JSONObject replayCase(JSONObject test) throws Exception {
        String prefix = test.optString("prefix");
        String word = test.getString("typed");
        int duration = test.optInt("duration");
        JSONObject result = new JSONObject().put("id", test.getString("id"));
        int connection = editor.connections;
        runOnMainSync(() -> editor.reset(prefix, test.optString("mode"), test.optBoolean("learn")));
        // restartInput is asynchronous. A fast tap here could otherwise land on
        // the previous layout, especially when switching to a password field.
        long deadline = SystemClock.uptimeMillis() + 4500;
        while (editor.connections == connection) {
            if (SystemClock.uptimeMillis() >= deadline)
                throw new IllegalStateException("Editor did not open the requested connection");
            delay(15);
        }
        if (!mode.equals(test.optString("mode"))) {
            mode = test.optString("mode");
            keys = null; // The new field may use an entirely different bottom row.
        }
        if (keys == null || test.has("exercise")) {
            delay(keys == null ? 1100 : 490);
            ui.waitForIdle(115, 3000);
        } else {
            delay(duration > 0 ? 580 : 275);
        }
        checkKeyboard();
        result.put("geometry", new JSONArray(new int[]{keys.width,keys.top,keys.first,keys.pitch}));
        if (test.has("exercise")) {
            if (!ime.startsWith("helium314.keyboard.personal/")) throw new IllegalStateException("Wrong keyboard");
            return new Editing(this).exercise(test.getString("exercise"), result);
        }
        if (test.has("points")) {
            JSONArray grid = test.getJSONArray("grid");
            replayTouches(word, test.getJSONArray("points"), grid);
            result.put("grid", grid);
        } else if (duration > 0) {
            result.put("elapsed", stroke(word, duration, test.optString("variation")));
        } else {
            for (int i = 0; i < word.length(); i++) {
                tap(word.charAt(i));
                // Keep each key down for 10 ms with at least 85 ms between presses.
                // The last press uses the original polling interval for timing.
                if (i + 1 < word.length()) delay(pressed + 85 - SystemClock.uptimeMillis());
            }
        }
        // Measure from both edges of the last tap. The poll includes accessibility IPC.
        String typed = word.replace("^", "");
        if (duration == 0 && !mode.equals("password") && test.optBoolean("strip", true)) {
            do {
                long readStart = SystemClock.uptimeMillis();
                if (keys.suggestions().stream().anyMatch(typed::equalsIgnoreCase)) {
                    long observed = SystemClock.uptimeMillis();
                    result.put("strip_read_ms", observed - readStart);
                    result.put("visible_ms", observed - released);
                    result.put("press_to_strip_ms", observed - pressed);
                    break;
                }
                delay(12);
            } while (SystemClock.uptimeMillis() - released < 185);
        }
        delay(released + 270 - SystemClock.uptimeMillis());
        result.put("composing", content());
        if (duration == 0 && editor.textChangedAt >= pressed)
            result.put("press_to_editor_ms", editor.textChangedAt - pressed);
        if (duration > 0 && editor.textChangedAt >= released)
            result.put("release_ms", editor.textChangedAt - released);
        List<String> before = test.optBoolean("strip", true) ? keys.suggestions() : null;
        if (before != null) result.put("strip", new JSONArray(before));
        String end = test.optString("end", duration > 0 ? "" : " ");
        for (char c : end.toCharArray()) tap(c);
        if ("next".equals(test.optString("kind"))) {
            List<String> after = new ArrayList<>();
            long observed = 0;
            do {
                List<String> sample = keys.suggestions();
                if (!sample.equals(after)) {
                    observed = SystemClock.uptimeMillis();
                    after = sample;
                }
                delay(12);
            } while (SystemClock.uptimeMillis() - released < 300);
            // The final stable choices, never the last typed word or a blank placeholder.
            if (!after.isEmpty() && !after.equals(before))
                result.put("next_visible_ms", observed - released);
            result.put("after", new JSONArray(after));
        } else {
            delay(130);
        }
        if (!end.isEmpty()) settle(result, "commit_ms");
        result.put("committed", content());
        if (test.optBoolean("undo")) {
            tap('<');
            delay(130);
            settle(result, "undo_ms");
            result.put("restored", content());
        }
        return result;
    }
}
