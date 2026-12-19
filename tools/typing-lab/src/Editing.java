// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.graphics.PointF;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.concurrent.atomic.AtomicInteger;

/** Physical input sequences, checking the actual editor via instrumentation. No app hooks. */
final class Editing {
    private final Replay replay;
    private final Keyboard keys;

    Editing(Replay r) {
        replay = r;
        keys = r.keys;
    }

    private void multi(long start, PointF first, boolean down) {
        MotionEvent.PointerProperties[] ids = new MotionEvent.PointerProperties[2];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[2];
        for (int i = 0; i < 2; i++) {
            ids[i] = new MotionEvent.PointerProperties();
            ids[i].id = i;
            ids[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            PointF p = i == 0 ? first : keys.key('q');
            coords[i].x = p.x;
            coords[i].y = p.y;
            coords[i].size = .1f;
            coords[i].pressure = 1;
        }
        int action = down ? MotionEvent.ACTION_POINTER_DOWN : MotionEvent.ACTION_POINTER_UP;
        MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(),
                action | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, ids, coords,
                0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            if (!replay.ui.injectInputEvent(event, true)) throw new IllegalStateException("Second touch failed");
        } finally { event.recycle(); }
    }

    private void drag(char key, boolean hold, boolean select, boolean cancel) {
        drag(key, hold, select, cancel, false);
    }

    private void drag(char key, boolean hold, boolean select, boolean cancel, boolean reverse) {
        PointF from = keys.key(key);
        long start = SystemClock.uptimeMillis();
        replay.send(start, MotionEvent.ACTION_DOWN, from);
        replay.delay(hold ? 660 : 24);
        if (select) {
            multi(start, from, true);
            replay.delay(60);
            multi(start, from, false);
        }
        PointF point = new PointF();
        for (int i = 1; i <= (reverse ? 36 : cancel ? 24 : 12); i++) {
            float distance = (i <= 12 ? i : 24 - i) / 12f;
            point.set(from.x - keys.width * (key == '<' ? .12f : .18f) * distance, from.y);
            replay.send(start, MotionEvent.ACTION_MOVE, point);
            replay.delay(16);
        }
        replay.send(start, MotionEvent.ACTION_UP, point);
        replay.delay(460);
    }

    private void press(PointF p, int ms) {
        long start = SystemClock.uptimeMillis();
        replay.send(start, MotionEvent.ACTION_DOWN, p);
        replay.delay(ms);
        replay.send(start, MotionEvent.ACTION_UP, p);
        replay.delay(260);
    }

    private boolean clickLabel(String label) throws Exception {
        // A loaded guest may finish drawing a button after the editor commit.
        // Poll the label only. Never retry a touch or change the expected text.
        long deadline = SystemClock.uptimeMillis() + 1200;
        do {
            if (clickIfVisible(label)) return true;
            replay.delay(55);
        } while (SystemClock.uptimeMillis() < deadline);
        return false;
    }

    private boolean clickIfVisible(String label) throws Exception {
        JSONArray nodes = new JSONArray();
        for (AccessibilityWindowInfo window : replay.ui.getWindows()) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root != null && "helium314.keyboard.personal".contentEquals(root.getPackageName()))
                Windows.inspect(root, nodes);
        }
        for (int i = 0; i < nodes.length(); ++i) {
            JSONArray node = nodes.getJSONArray(i);
            if (!node.getString(0).equalsIgnoreCase(label)) continue;
            press(new PointF((node.getInt(1) + node.getInt(3)) / 2f, (node.getInt(2) + node.getInt(4)) / 2f), 34);
            return true;
        }
        return false;
    }

    private void type(String text) {
        for (char c : text.toCharArray()) replay.tap(c);
        replay.delay(380);
    }

    JSONObject exercise(String exercise, JSONObject out) throws Exception {
        replay.delay(430);
        switch (exercise) {
            case "cursor": drag(' ', false, false, false); break;
            case "trackpad": drag(' ', true, false, false); break;
            case "select": drag(' ', true, true, false); break;
            case "select-cross":
                replay.runOnMainSync(() -> replay.editor.text.setSelection(10));
                replay.delay(450);
                replay.ui.waitForIdle(120, 3000);
                drag(' ', true, true, false, true);
                break;
            case "delete-private":
            case "delete-move":
            case "delete":
                drag('<', false, false, false);
                out.put("intermediate", replay.content());
                if (exercise.equals("delete-move")) {
                    replay.runOnMainSync(() -> replay.editor.text.setSelection(1));
                    replay.delay(450);
                }
                out.put("clicked", clickLabel("Undo swipe deletion"));
                break;
            case "cancel-delete": drag('<', false, false, true); break;
            case "double-space": type("ok  "); break;
            case "shift": type("^abc"); break;
            case "caps":
                type("^^ab");
                // Leave Caps Lock off for the following check.
                replay.tap('^');
                break;
            case "accent": press(keys.key('e'), 730); break;
            case "symbols":
                PointF switcher = new PointF(.12f * keys.width, keys.first + 3 * keys.pitch);
                press(switcher, 40);
                press(keys.key('q'), 40);
                press(switcher, 40);
                type("x");
                break;
            case "undo":
                type("freind.");
                out.put("intermediate", replay.content());
                replay.tap('<');
                replay.delay(170);
                out.put("restored", replay.content());
                type(" ");
                break;
            case "undo-chip":
                type("teh ");
                out.put("intermediate", replay.content());
                out.put("clicked", clickLabel("Undo correction. Restore teh"));
                break;
            case "completion":
                type("tomorr");
                out.put("intermediate", replay.content());
                out.put("strip", new JSONArray(keys.suggestions()));
                out.put("clicked", clickLabel("tomorrow"));
                break;
            case "completion-move":
                type("tomorr");
                replay.runOnMainSync(() -> replay.editor.text.setSelection(1));
                replay.delay(450);
                break;
            case "glide-tap":
                replay.stroke("hello", 315, "clean");
                replay.delay(500);
                type("world.");
                break;
            case "glide-delete":
                replay.stroke("world", 315, "clean");
                replay.delay(500);
                out.put("intermediate", replay.content());
                type("<");
                break;
            default: throw new IllegalArgumentException(exercise);
        }
        replay.delay(180);
        AtomicInteger start = new AtomicInteger(), end = new AtomicInteger();
        replay.runOnMainSync(() -> {
            start.set(replay.editor.text.getSelectionStart());
            end.set(replay.editor.text.getSelectionEnd());
        });
        return out.put("committed", replay.content()).put("start", start.get()).put("end", end.get());
    }
}
