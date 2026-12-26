/*
 * Copyright (C) 2019 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0
 */

package helium314.keyboard.latin.utils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.inline.InlineContentView;
import android.widget.inline.InlinePresentationSpec;

import androidx.annotation.RequiresApi;
import androidx.autofill.inline.UiVersions;
import androidx.autofill.inline.UiVersions.StylesBuilder;
import androidx.autofill.inline.common.ImageViewStyle;
import androidx.autofill.inline.common.TextViewStyle;
import androidx.autofill.inline.common.ViewStyle;
import androidx.autofill.inline.v1.InlineSuggestionUi;
import androidx.autofill.inline.v1.InlineSuggestionUi.Style;
import androidx.core.view.OneShotPreDrawListener;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import helium314.keyboard.latin.R;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.common.Colors;
import helium314.keyboard.latin.settings.Settings;

@SuppressLint("RestrictedApi")
@RequiresApi(api = Build.VERSION_CODES.R)
public class InlineAutofillUtils {

    public static InlineSuggestionsRequest createInlineSuggestionRequest(final Context context) {
        final Colors colors = Settings.getValues().mColors;
        final int chipBgDrawableId = androidx.autofill.R.drawable.autofill_inline_suggestion_chip_background;
        final int chipBgColor = colors.get(ColorType.AUTOFILL_BACKGROUND_CHIP);
        final int chipTextColor = colors.get(ColorType.KEY_TEXT);
        final int chipTextHintColor = colors.get(ColorType.KEY_HINT_TEXT);

        StylesBuilder stylesBuilder = UiVersions.newStylesBuilder();
        Style style = InlineSuggestionUi.newStyleBuilder()
                .setSingleIconChipStyle(
                        new ViewStyle.Builder()
                                .setBackground(Icon.createWithResource(context, chipBgDrawableId).setTint(chipBgColor))
                                .setPadding(0, 0, 0, 0)
                                .build())
                .setChipStyle(
                        new ViewStyle.Builder()
                                .setBackground(Icon.createWithResource(context, chipBgDrawableId).setTint(chipBgColor))
                                .build())
                .setStartIconStyle(new ImageViewStyle.Builder().setLayoutMargin(0, 0, 0, 0).build())
                .setTitleStyle(
                        new TextViewStyle.Builder()
                                .setTextColor(chipTextColor)
                                .setTextSize(12)
                                .build())
                .setSubtitleStyle(
                        new TextViewStyle.Builder()
                                .setTextColor(chipTextHintColor)
                                .setTextSize(10)
                                .build())
                .setEndIconStyle(new ImageViewStyle.Builder().setLayoutMargin(0, 0, 0, 0).build())
                .build();
        stylesBuilder.addStyle(style);
        Bundle stylesBundle = stylesBuilder.build();

        final var resources = context.getResources();
        final var display = resources.getDisplayMetrics();
        final int edge = resources.getDimensionPixelSize(R.dimen.config_suggestions_strip_height);
        final int height = Math.min(edge, Math.round(40 * display.density));
        final Size min = new Size(height, height);
        final Size max = new Size(Math.max(height, display.widthPixels - 2 * edge), height);

        // Three InlinePresentationSpec are required for some password managers
        final ArrayList<InlinePresentationSpec> presentationSpecs = new ArrayList<>();
        presentationSpecs.add(new InlinePresentationSpec.Builder(min, max).setStyle(stylesBundle).build());
        presentationSpecs.add(new InlinePresentationSpec.Builder(min, max).setStyle(stylesBundle).build());
        presentationSpecs.add(new InlinePresentationSpec.Builder(min, max).setStyle(stylesBundle).build());

        return new InlineSuggestionsRequest.Builder(presentationSpecs)
                .setMaxSuggestionCount(6)
                .build();
    }

    public static View createView(final List<InlineSuggestion> suggestions,
            final Context context, final Runnable onUnavailable) {
        final int edge = context.getResources().getDimensionPixelSize(R.dimen.config_suggestions_strip_height);
        final int full = ViewGroup.LayoutParams.MATCH_PARENT;
        final int wrap = ViewGroup.LayoutParams.WRAP_CONTENT;
        final LinearLayout row = new LinearLayout(context);
        // Balance the dismiss button so the account stays centred. A lone vault
        // launcher takes the centre position itself.
        final FrameLayout launcher = new FrameLayout(context);
        row.addView(launcher, edge, full);
        final FrameLayout account = new FrameLayout(context);
        final List<FrameLayout> choices = new ArrayList<>();
        final boolean pin = suggestions.size() > 1 && suggestions.stream().anyMatch(s -> s.getInfo().isPinned());
        final boolean multiple = suggestions.size() > (pin ? 2 : 1);
        // A swipe over a remote chip has to transfer touch ownership between
        // processes. Android can dismiss the entire response during that handoff.
        // Page by tap instead, keeping the provider's own tap targets intact.
        final ImageButton previous = multiple ? arrow(context, R.drawable.ic_arrow_left_rounded,
                R.string.previous_autofill, () -> changeAccount(account, choices, -1)) : null;
        final ImageButton next = multiple ? arrow(context, R.drawable.ic_arrow_right_rounded,
                R.string.next_autofill, () -> changeAccount(account, choices, 1)) : null;
        if (previous != null) row.addView(previous, edge, full);
        row.addView(account, new LinearLayout.LayoutParams(0, full, 1f));
        if (next != null) row.addView(next, edge, full);

        for (InlineSuggestion suggestion : suggestions) {
            final boolean pinned = pin && suggestion.getInfo().isPinned() && launcher.getChildCount() == 0;
            final FrameLayout slot = new FrameLayout(context);
            if (pinned) {
                launcher.addView(slot);
            } else {
                choices.add(slot);
                if (choices.size() == 1) account.addView(slot);
            }
            final InlinePresentationSpec spec = suggestion.getInfo().getInlinePresentationSpec();
            final Size requested;
            if (pinned) {
                requested = spec.getMinSize();
            } else if (multiple) {
                final int available = context.getResources().getDisplayMetrics().widthPixels - 4 * edge;
                requested = new Size(Math.max(spec.getMinSize().getWidth(),
                        Math.min(available, spec.getMaxSize().getWidth())), wrap);
            } else {
                requested = new Size(wrap, wrap);
            }
            inflateWhenVisible(slot, suggestion, requested, view -> {
                if (view != null) {
                    // The remote surface's actual size is supplied in LayoutParams.
                    final ViewGroup.LayoutParams measured = view.getLayoutParams();
                    slot.addView(view, new FrameLayout.LayoutParams(measured.width, measured.height, Gravity.CENTER));
                } else {
                    if (pinned) launcher.removeView(slot);
                    else {
                        choices.remove(slot);
                        account.removeView(slot);
                        if (account.getChildCount() == 0 && !choices.isEmpty()) account.addView(choices.get(0));
                    }
                    if (previous != null && next != null && choices.size() <= 1) {
                        previous.setVisibility(View.GONE);
                        next.setVisibility(View.GONE);
                    }
                    if (choices.isEmpty() && launcher.getChildCount() == 0) {
                        row.post(() -> {
                            if (row.isAttachedToWindow()) onUnavailable.run();
                        });
                    }
                }
            });
        }
        return row;
    }

    private static void inflateWhenVisible(FrameLayout slot, InlineSuggestion suggestion,
            Size size, Consumer<InlineContentView> callback) {
        // The framework callback has a weak reference to its owner. Keep it
        // reachable until this response is cleared, even during a collection.
        slot.setTag(suggestion);
        // Android can replace a response before the input view's first frame.
        // Avoid requesting remote surfaces for a row that never gets drawn.
        // Only the visible account and launcher need a renderer. If the user
        // pages away before draw, a later attachment can try again.
        slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                OneShotPreDrawListener.add(view, () -> {
                    view.removeOnAttachStateChangeListener(this);
                    final Context context = view.getContext();
                    suggestion.inflate(context, size, context.getMainExecutor(), callback);
                });
            }

            @Override public void onViewDetachedFromWindow(View view) {}
        });
    }

    private static void changeAccount(FrameLayout account, List<FrameLayout> choices, int step) {
        if (choices.size() < 2) return;
        final int index = choices.indexOf(account.getChildAt(0));
        // Detach the old remote surface before displaying the new one. Merely
        // hiding its parent can leave the previous login visible and tappable.
        account.removeAllViews();
        account.addView(choices.get(Math.floorMod(index + step, choices.size())));
    }

    private static ImageButton arrow(Context context, int icon, int description, Runnable action) {
        ImageButton button = new ImageButton(context);
        button.setImageResource(icon);
        button.setColorFilter(Settings.getValues().mColors.get(ColorType.KEY_TEXT));
        button.setBackground(null);
        button.setContentDescription(context.getString(description));
        button.setOnClickListener(v -> action.run());
        return button;
    }
}
