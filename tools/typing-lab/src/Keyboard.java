// SPDX-License-Identifier: GPL-3.0-only
package local.heliboard.lab;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PointF;
import android.graphics.Rect;
import android.app.UiAutomation;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** English QWERTY in light mode. Detect glyph rows from the IME area only. */
final class Keyboard {
    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    final int width, top, first, pitch;
    private final UiAutomation ui;
    private final Map<Character, PointF> punctuation = new TreeMap<>();

    Keyboard(UiAutomation ui, Editor editor, boolean password) {
        this.ui = ui;
        width = editor.screenWidth;
        top = editor.keyboardTop;
        float dp = editor.getResources().getDisplayMetrics().density;
        Bitmap image = ui.takeScreenshot();
        if (image == null) throw new IllegalStateException("No calibration screenshot");
        int h = image.getHeight();
        int[] ink = new int[h + 1];
        try {
            if (width != image.getWidth() || top == 0 || h - top < 185 * dp)
                throw new IllegalStateException("Expected a full width keyboard");
            int[] pixels = new int[width];
            for (int y = top; y < h; ++y) {
                image.getPixels(pixels, 0, width, 0, y, width, 1);
                ink[y + 1] = ink[y];
                for (int x = width / 6; x < width * 5 / 6; ++x)
                    if (Color.green(pixels[x]) < 130) ++ink[y + 1];
            }
        } finally {
            image.recycle();
        }
        int best = 0, y0 = 0, dy = 0;
        int r = Math.round(10 * dp);
        for (int y = top + Math.round(48 * dp); y < top + (password ? 125 : 90) * dp; ++y) {
            for (int step = Math.round(40 * dp); step <= 74 * dp && y + 3 * step + r < h; ++step) {
                int score = 0;
                for (int row = 0; row < 3; ++row) {
                    int p = y + row * step;
                    int centre = ink[p + r] - ink[p - r];
                    int whole = ink[p + 2 * r] - ink[p - 2 * r];
                    score += 2 * centre - whole;
                }
                // A password layout can have a number row above QWERTY. The
                // fourth row from Q should be mostly Space, not more letters.
                if (password) {
                    int space = y + 3 * step;
                    score -= ink[space + r] - ink[space - r];
                }
                if (score > best) { best = score; y0 = y; dy = step; }
            }
        }
        if (best < width / 2) throw new IllegalStateException("No letters detected. Check light mode and IME.");
        first = y0;
        pitch = dy;
        for (AccessibilityWindowInfo window : ui.getWindows()) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD)
                readPunctuation(window.getRoot());
        }
    }

    private void readPunctuation(AccessibilityNodeInfo node) {
        if (node == null) return;
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (node.isVisibleToUser() && rect.centerY() > first + 2.5 * pitch && rect.width() < width / 4) {
            String label = String.valueOf(node.getText());
            String description = String.valueOf(node.getContentDescription());
            if (label.equals(".") || description.equals(".") || description.equalsIgnoreCase("full stop"))
                punctuation.put('.', new PointF(rect.centerX(), rect.centerY()));
            if (label.equals(",") || description.equals(",") || description.equalsIgnoreCase("comma"))
                punctuation.put(',', new PointF(rect.centerX(), rect.centerY()));
        }
        for (int i = 0; i < node.getChildCount(); ++i) readPunctuation(node.getChild(i));
    }

    boolean hasPunctuation(char c) {
        return punctuation.containsKey(c);
    }

    PointF key(char c) {
        if (punctuation.containsKey(c)) return punctuation.get(c);
        for (int i = 0; i < ROWS.length; ++i) {
            int j = ROWS[i].indexOf(Character.toLowerCase(c));
            float letterWidth = punctuation.containsKey('.') && punctuation.get('.').y > first + 3.6 * pitch
                    ? .097f : .1f;
            if (j >= 0) return new PointF(width * (0.5f + (j - (ROWS[i].length()-1)*0.5f) * letterWidth),
                    first + i * pitch);
        }
        switch (c) {
            case ' ': return new PointF(width * .54f, first + 3 * pitch);
            case '.': return new PointF(width * .80f, first + 3 * pitch);
            case ',': return new PointF(width * .195f, first + 3 * pitch);
            case '<': return new PointF(width * .925f, first + 2 * pitch);
            case '^': return new PointF(width * .075f, first + 2 * pitch);
            default: throw new IllegalArgumentException("No QWERTY key for " + c);
        }
    }

    private void collect(AccessibilityNodeInfo node, Map<Integer, String> words) {
        if (node == null) return;
        Rect box = new Rect();
        node.getBoundsInScreen(box);
        if (!box.isEmpty() && (box.top > first - pitch / 2 || box.bottom < top)) return;
        if (node.isVisibleToUser() && !box.isEmpty() && box.bottom <= first - pitch / 3
                && box.centerX() > width / 12 && box.centerX() < width * 11 / 12) {
            CharSequence label = node.getText();
            if (label == null && String.valueOf(node.getClassName()).endsWith("TextView"))
                label = node.getContentDescription();
            if (label != null && !label.toString().equalsIgnoreCase("No suggestion")
                    && label.toString().matches("[\\p{L}’' -]*\\p{L}[\\p{L}’' -]*"))
                words.put(box.centerX(), label.toString().trim());
        }
        for (int i = 0; i < node.getChildCount(); ++i) collect(node.getChild(i), words);
    }

    List<String> suggestions() {
        Map<Integer, String> words = new TreeMap<>();
        for (AccessibilityWindowInfo w : ui.getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) collect(w.getRoot(), words);
        }
        return new ArrayList<>(words.values());
    }
}
