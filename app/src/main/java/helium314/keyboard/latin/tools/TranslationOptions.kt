// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.view.translation.TranslationCapability
import android.view.translation.TranslationContext
import android.view.translation.TranslationManager
import android.view.translation.TranslationRequest
import android.view.translation.TranslationRequestValue
import android.view.translation.TranslationResponse
import android.view.translation.TranslationResponseValue
import android.view.translation.TranslationSpec
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** Discovery uses language codes and MIME types only. The selection stays in the editor. */
internal class TranslationOptions private constructor(
    val local: List<Language>, val other: List<Processor>
) {
    class Processor(val label: String, val component: ComponentName)
    class Language(val label: String, val translate: suspend (String) -> String?)

    companion object {
        suspend fun find(context: Context, source: Locale) = withContext(Dispatchers.IO) {
            val local = if (Build.VERSION.SDK_INT >= 31) runCatching {
                OnDevice.languages(context, source)
            }.getOrDefault(emptyList()) else emptyList()
            val manager = context.packageManager
            val others = if (Build.VERSION.SDK_INT >= 23) manager.queryIntentActivities(
                Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain"), 0
            ).filter { it.activityInfo.exported && it.activityInfo.permission.isNullOrEmpty() }
                .map {
                    val info = it.activityInfo
                    Processor(it.loadLabel(manager).toString().lineSequence().first().take(64),
                        ComponentName(info.packageName, info.name))
                }.distinctBy { it.component }.sortedBy { it.label }
            else emptyList()
            TranslationOptions(local, others)
        }
    }

    @RequiresApi(31)
    private object OnDevice {
        fun languages(context: Context, source: Locale): List<Language> {
            val manager = context.getSystemService(TranslationManager::class.java) ?: return emptyList()
            val text = TranslationSpec.DATA_FORMAT_TEXT
            return manager.getOnDeviceTranslationCapabilities(text, text)
                .filter { it.state == TranslationCapability.STATE_ON_DEVICE &&
                    it.sourceSpec.locale.language == source.language }
                .distinctBy { it.targetSpec.locale.toLanguageTag() }
                .map { pair ->
                    val fromTo = TranslationContext.Builder(pair.sourceSpec, pair.targetSpec).build()
                    Language(pair.targetSpec.locale.toLocale().displayName) { selected ->
                        translate(context, manager, fromTo, selected)
                    }
                }.sortedBy { it.label }
        }

        private suspend fun translate(context: Context, manager: TranslationManager,
                                      fromTo: TranslationContext, text: String): String? =
            withTimeoutOrNull(12_000L) {
                suspendCancellableCoroutine { continuation ->
                    val executor = context.mainExecutor
                    manager.createOnDeviceTranslator(fromTo, executor) { translator ->
                        if (translator == null) {
                            if (continuation.isActive) continuation.resume(null)
                            return@createOnDeviceTranslator
                        }
                        val signal = CancellationSignal()
                        continuation.invokeOnCancellation {
                            signal.cancel()
                            executor.execute { if (!translator.isDestroyed) translator.destroy() }
                        }
                        if (!continuation.isActive) return@createOnDeviceTranslator
                        try {
                            val request = TranslationRequest.Builder().setTranslationRequestValues(
                                listOf(TranslationRequestValue.forText(text))).build()
                            translator.translate(request, signal, executor) { response ->
                                if (!response.isFinalResponse || !continuation.isActive) return@translate
                                val value = response.translationResponseValues[0]
                                val result = value?.text?.toString()?.takeIf {
                                    response.translationStatus == TranslationResponse.TRANSLATION_STATUS_SUCCESS &&
                                        value.statusCode == TranslationResponseValue.STATUS_SUCCESS &&
                                        it.isNotBlank() && it.length <= 16384
                                }
                                translator.destroy()
                                continuation.resume(result)
                            }
                        } catch (_: RuntimeException) {
                            translator.destroy()
                            if (continuation.isActive) continuation.resume(null)
                        }
                    }
                }
            }
    }
}
