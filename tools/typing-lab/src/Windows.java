// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import org.json.JSONArray;

/** The shell dump only includes the foreground activity. Inspect our IME window separately. */
public final class Windows extends Instrumentation {
    private boolean exerciseKey;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        exerciseKey = "true".equals(args.getString("exerciseKey"));
        start();
    }

    static void inspect(AccessibilityNodeInfo node, JSONArray out) {
        if (node == null) return;
        Rect box = new Rect();
        node.getBoundsInScreen(box);
        if (node.isVisibleToUser() && !box.isEmpty() && !node.isPassword()) {
            CharSequence label = node.getContentDescription();
            if (label == null) label = node.getText();
            if (label != null || node.isScrollable()) {
                out.put(new JSONArray().put(label == null ? "" : label.toString())
                        .put(box.left).put(box.top).put(box.right).put(box.bottom)
                        .put(node.isScrollable()).put(node.isSelected()));
            }
        }
        for (int i = 0; i < node.getChildCount(); ++i) inspect(node.getChild(i), out);
    }

    // Exercise one virtual key through accessibility while TalkBack remains active.
    // Never dispatch clicks to a different foreground editor or keyboard.
    private static boolean exercise(AccessibilityNodeInfo node, Bundle result) {
        if (node == null) return false;
        if ("q".equalsIgnoreCase(String.valueOf(node.getContentDescription()))) {
            result.putString("focusStage", "key");
            if (!node.isVisibleToUser() || !node.isEnabled() || !node.isClickable()) return false;
            for (int i = 0; i < 3; ++i) {
                result.putString("focusStage", "request");
                if (!node.isAccessibilityFocused()
                        && !node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)) return false;
                SystemClock.sleep(75);
                result.putString("focusStage", "refresh");
                if (!node.refresh()) return false;
                if (!node.isAccessibilityFocused()) continue;
                result.putString("focusStage", "click");
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
            return false;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (exercise(node.getChild(i), result)) return true;
        }
        return false;
    }

    @Override public void onStart() {
        UiAutomation ui = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
        AccessibilityServiceInfo info = ui.getServiceInfo();
        info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
        ui.setServiceInfo(info);
        JSONArray nodes = new JSONArray();
        for (int attempt = 0; attempt < 6 && nodes.length() == 0; ++attempt) {
            SystemClock.sleep(150);
            for (AccessibilityWindowInfo window : ui.getWindows()) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null) continue;
                String owner = String.valueOf(root.getPackageName());
                if ("helium314.keyboard.personal".equals(owner) || "local.heliboard.lab.chat".equals(owner))
                    inspect(root, nodes);
            }
        }
        Bundle result = new Bundle();
        result.putString("keys", nodes.toString());
        if (exerciseKey) {
            // Accessibility focus can be inside the IME. Check the window with
            // input focus independently before trying to insert a letter.
            result.putString("focusStage", "editor");
            boolean testEditor = false;
            for (AccessibilityWindowInfo window : ui.getWindows()) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || !window.isFocused()) continue;
                AccessibilityNodeInfo editor = window.getRoot();
                testEditor = editor != null && "local.heliboard.lab.chat".contentEquals(editor.getPackageName());
                break;
            }
            boolean clicked = false;
            if (testEditor) {
                result.putString("focusStage", "keyboard");
                for (AccessibilityWindowInfo window : ui.getWindows()) {
                    if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root != null && "helium314.keyboard.personal".contentEquals(root.getPackageName())) {
                        clicked = exercise(root, result);
                        break;
                    }
                }
            }
            result.putString("focusClick", Boolean.toString(clicked));
        }
        finish(Activity.RESULT_OK, result);
    }
}
