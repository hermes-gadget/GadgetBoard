// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.os.Build
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.common.LocaleUtils
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.common.splitOnWhitespace
import helium314.keyboard.latin.dictionary.DictionaryInfoUtils
import helium314.keyboard.latin.dictionary.MissingDictionaryDialog
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.settings.initPreview
import helium314.keyboard.latin.utils.previewDark
import java.util.Locale

@Composable
fun LanguageScreen(
    onClickBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val sortedSubtypes = remember { getSortedSubtypes(ctx) }
    val revision = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val enabledSubtypes = remember(revision) { SubtypeSettings.getEnabledSubtypes(true).toList() }
    SearchScreen(
        onClickBack = onClickBack,
        title = { Text(stringResource(R.string.personal_languages)) },
        filteredItems = { term ->
            sortedSubtypes.filter { subtype ->
                subtype.displayName().replace("(", "")
                    .splitOnWhitespace().any { it.startsWith(term, true) }
            }
        },
        itemContent = { SubtypeRow(it, enabledSubtypes) }
    )
}

@Composable
private fun SubtypeRow(subtype: InputMethodSubtype, enabled: List<InputMethodSubtype>) {
    val ctx = LocalContext.current
    var missing by remember(subtype) { mutableStateOf(false) }
    val checked = subtype in enabled
    val canToggle = !checked || enabled.size > 1
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().toggleable(
            value = checked,
            enabled = canToggle,
            role = Role.Switch,
            onValueChange = { add ->
                if (add) {
                    // Persist the implicit default too, so adding a language cannot remove it.
                    if (SubtypeSettings.getEnabledSubtypes().isEmpty())
                        enabled.forEach { SubtypeSettings.addEnabledSubtype(ctx.prefs(), it) }
                    SubtypeSettings.addEnabledSubtype(ctx.prefs(), subtype)
                    missing = !dictsAvailable(subtype.locale(), ctx)
                } else {
                    val current = SubtypeSettings.getSelectedSubtype(ctx.prefs())
                    SubtypeSettings.removeEnabledSubtype(ctx, subtype)
                    if (current == subtype)
                        SubtypeSettings.setSelectedSubtype(ctx.prefs(), enabled.first { it != subtype })
                }
            }
        ).padding(vertical = 6.dp, horizontal = 16.dp)
    ) {
        Text(subtype.displayName(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        // The sole enabled language is locked on. Keep it distinct from the off switches.
        Switch(
            checked = checked, onCheckedChange = null, enabled = canToggle,
            colors = SwitchDefaults.colors(
                disabledCheckedTrackColor = MaterialTheme.colorScheme.primary,
                disabledCheckedThumbColor = MaterialTheme.colorScheme.onPrimary
            )
        )
    }
    if (missing) MissingDictionaryDialog({ missing = false }, subtype.locale())
}

private fun dictsAvailable(locale: Locale, context: Context): Boolean {
    if (locale.language == SubtypeLocaleUtils.NO_LANGUAGE) return true // incorrect, but we don't want to show the dialog for "no language"
    val (dicts, hasInternal) = getUserAndInternalDictionaries(context, locale)
    return hasInternal || dicts.isNotEmpty()
}

// sorting by display name is still slow, even with the cache... but probably good enough
private fun getSortedSubtypes(context: Context): List<InputMethodSubtype> {
    val availableSubtypes = SubtypeSettings.getAllAvailableSubtypes()
    val availableLocales = availableSubtypes.mapTo(HashSet()) { it.locale() }
    val systemLocales = SubtypeSettings.getSystemLocales().map {
        LocaleUtils.getBestMatch(it, availableLocales) { st -> st }
    }
    val enabledSubtypes = SubtypeSettings.getEnabledSubtypes(true)
    val localesWithDictionary = DictionaryInfoUtils.getCacheDirectories(context).mapNotNull { dir ->
        if (dir.list()?.any { it.endsWith(DictionaryInfoUtils.USER_DICTIONARY_SUFFIX) } == true)
            dir.name.constructLocale()
        else null
    }

    val defaultAdditionalSubtypes = Defaults.PREF_ADDITIONAL_SUBTYPES.split(Separators.SETS).map {
        it.substringBefore(Separators.SET) to (it.substringAfter(Separators.SET) + ",AsciiCapable,EmojiCapable,isAdditionalSubtype")
    }
    fun isDefaultSubtype(subtype: InputMethodSubtype): Boolean =
        defaultAdditionalSubtypes.any { it.first == subtype.locale().language && it.second == subtype.extraValue }

    val subtypeSortComparator = compareBy<InputMethodSubtype>(
        { it !in enabledSubtypes },
        { it.locale() !in localesWithDictionary },
        { it.locale() !in systemLocales },
        { !(SubtypeSettings.isAdditionalSubtype(it) && !isDefaultSubtype(it) ) },
        {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) it.languageTag == SubtypeLocaleUtils.NO_LANGUAGE
            else it.locale == SubtypeLocaleUtils.NO_LANGUAGE
        },
        { it.displayName() }
    )
    return availableSubtypes.sortedWith(subtypeSortComparator)
        .filter { it in enabledSubtypes || !SubtypeSettings.isAdditionalSubtype(it) }
        .distinctBy { if (it in enabledSubtypes) it else it.locale() }
}

@Preview
@Composable
private fun Preview() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            LanguageScreen { }
        }
    }
}
