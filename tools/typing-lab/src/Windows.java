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
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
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
        finish(Activity.RESULT_OK, result);
    }
}
