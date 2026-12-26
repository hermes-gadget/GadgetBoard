// SPDX-License-Identifier: GPL-3.0-only
package local.gadgetboard.autofill;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.assist.AssistStructure;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.service.autofill.*;
import android.text.InputType;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillManager;
import android.view.autofill.AutofillValue;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.widget.RemoteViews;
import androidx.autofill.inline.v1.InlineSuggestionUi;

/** Disposable emulator fixture. Only serves the lab editor. Never reads or saves field contents. */
public final class Vault extends AutofillService {
    private static final ComponentName EDITOR =
            new ComponentName("local.heliboard.lab", "local.heliboard.lab.Editor");

    private static AssistStructure.ViewNode target(AssistStructure.ViewNode node) {
        if (node.isFocused() && node.getId() == android.R.id.input) return node;
        for (int i = 0; i < node.getChildCount(); ++i) {
            var found = target(node.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }

    @Override public void onFillRequest(FillRequest request, CancellationSignal cancellation, FillCallback reply) {
        var contexts = request.getFillContexts();
        AssistStructure form = contexts.get(contexts.size() - 1).getStructure();
        InlineSuggestionsRequest inline = request.getInlineSuggestionsRequest();
        if (!EDITOR.equals(form.getActivityComponent()) || inline == null || form.getWindowNodeCount() != 1) {
            reply.onSuccess(null);
            return;
        }
        var field = target(form.getWindowNodeAt(0).getRootViewNode());
        if (field == null || cancellation.isCanceled() || inline.getInlinePresentationSpecs().isEmpty()) {
            reply.onSuccess(null);
            return;
        }
        // Exercise one chip, a vault with a pinned launcher, multiple accounts,
        // and a lone pinned launcher. No real account or vault is involved.
        var response = new FillResponse.Builder();
        int variation = field.getInputType() & InputType.TYPE_MASK_VARIATION;
        boolean number = (field.getInputType() & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER;
        boolean web = variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
        boolean email = web || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
        AutofillId id = field.getAutofillId();
        int index = 0;
        if (email) {
            response.addDataset(choice(inline, index++, id, "Example account", "example", false));
            response.addDataset(choice(inline, index++, id, "Another account", "another", false));
            if (web) {
                response.addDataset(choice(inline, index++, id, "Additional account", "extra", false));
                response.addDataset(choice(inline, index++, id, "Fourth account", "fourth", false));
            }
        }
        if (!number) response.addDataset(choice(inline, index++, id, "Lab vault", "synthetic", false));
        if (number || email || variation == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            response.addDataset(choice(inline, index, id, "Open vault", "pinned", true));
        }
        reply.onSuccess(response.build());
    }

    private Dataset choice(InlineSuggestionsRequest inline, int index, AutofillId id,
                           String title, String result, boolean pinned) {
        var launch = new Intent(this, OpenVault.class).putExtra("target", id).putExtra("result", result);
        var action = PendingIntent.getActivity(this, index, launch,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        var content = InlineSuggestionUi.newContentBuilder(action)
                .setStartIcon(Icon.createWithResource(this, android.R.drawable.ic_lock_lock))
                .setContentDescription(title);
        if (!pinned) content.setTitle(title);
        if (!pinned && !result.equals("synthetic")) content.setSubtitle(result + "@example.test");
        var specs = inline.getInlinePresentationSpecs();
        var chip = new InlinePresentation(content.build().getSlice(), specs.get(Math.min(index, specs.size() - 1)), pinned);
        var fallback = new RemoteViews(getPackageName(), android.R.layout.simple_list_item_1);
        fallback.setTextViewText(android.R.id.text1, "Fallback menu");
        return new Dataset.Builder(fallback).setInlinePresentation(chip).setId(result)
                .setAuthentication(action.getIntentSender()).setValue(id, null).build();
    }

    /** Simulate a successful vault unlock using the Android authentication round trip. */
    public static final class OpenVault extends Activity {
        @Override public void onCreate(Bundle state) {
            super.onCreate(state);
            AutofillId target = getIntent().getParcelableExtra("target");
            var value = AutofillValue.forText(getIntent().getStringExtra("result"));
            var presentation = new RemoteViews(getPackageName(), android.R.layout.simple_list_item_1);
            var data = new Dataset.Builder(presentation).setValue(target, value).build();
            setResult(RESULT_OK, new Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, data));
            finish();
        }
    }

    @Override public void onSaveRequest(SaveRequest request, SaveCallback reply) {
        reply.onSuccess();
    }
}
