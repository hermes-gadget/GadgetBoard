// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.provider.UserDictionary.Words
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.LocaleUtils.localizedDisplayName
import helium314.keyboard.latin.dictionary.history.UserHistoryDictUtils
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getSecondaryLocales
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.settings.DropDownField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun PersonalDictionaryScreen(onClickBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    var words by remember { mutableStateOf<List<SavedWord>?>(null) }
    var editing by remember { mutableStateOf<SavedWord?>(null) }
    var query by remember { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var unavailable by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(revision) {
        words = withContext(Dispatchers.IO) { runCatching { readWords(context.contentResolver) }.getOrNull() }
        unavailable = words == null
    }

    Scaffold(snackbarHost = { SnackbarHost(messages) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(onClickBack)
                Text(stringResource(R.string.personal_words), style = MaterialTheme.typography.titleLarge)
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    if (unavailable) Text(stringResource(R.string.personal_words_unavailable))
                    else if (words != null) {
                        if (words.isNullOrEmpty()) Text(stringResource(R.string.personal_words_empty),
                            Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.search_field_placeholder)) }, singleLine = true)
                    }
                }
                items(words.orEmpty().filter { it.matches(query) }, key = { it.id!! }) { entry ->
                    Row(Modifier.fillMaxWidth().clickable { editing = entry }.heightIn(min = 56.dp)
                        .padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.word, style = MaterialTheme.typography.bodyLarge)
                            Text(listOfNotNull(entry.shortcut, entry.locale.displayName(context)).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.user_dict_settings_edit_dialog_title))
                    }
                }
                item {
                    TextButton(onClick = { clearing = true }) { Text(stringResource(R.string.personal_clear_learning)) }
                }
            }
            Button(onClick = { editing = SavedWord() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                enabled = words != null) { Text(stringResource(R.string.user_dict_add_word_button)) }
        }
    }

    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text(stringResource(R.string.personal_clear_learning)) },
        text = { Text(stringResource(R.string.personal_clear_detail)) },
        dismissButton = { TextButton(onClick = { clearing = false }) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = {
            TextButton(onClick = {
                clearing = false
                scope.launch {
                    withContext(Dispatchers.IO) { UserHistoryDictUtils.removeAllUserHistoryDictionaries(context) }
                    messages.showSnackbar(context.getString(R.string.personal_cleared))
                }
            }) { Text(stringResource(R.string.delete)) }
        }
    )
    editing?.let { original ->
        EditWordDialog(original, words.orEmpty(), busy, onDismiss = { editing = null }) { replacement ->
            busy = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching { original.write(context.contentResolver, replacement) }.getOrDefault(false)
                }
                busy = false
                if (saved) {
                    editing = null
                    revision++
                } else {
                    editing = null
                    messages.showSnackbar(context.getString(R.string.personal_save_error))
                }
            }
        }
    }
}

@Composable
private fun EditWordDialog(
    original: SavedWord, words: List<SavedWord>, busy: Boolean, onDismiss: () -> Unit,
    save: (SavedWord?) -> Unit
) {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    var value by remember { mutableStateOf(original) }
    val conflict = words.any { value.conflictsWith(it) }
    val locales = remember {
        buildSet {
            add(null)
            add(original.locale)
            for (subtype in SubtypeSettings.getEnabledSubtypes(true)) {
                add(subtype.locale())
                addAll(getSecondaryLocales(subtype.extraValue))
            }
            addAll(SubtypeSettings.getSystemLocales())
        }.toList()
    }
    val dismiss = { if (!busy) onDismiss() }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(if (original.id == null) R.string.user_dict_add_word_button
            else R.string.user_dict_settings_edit_dialog_title)) },
        text = {
            LaunchedEffect(original) { if (original.id == null) focus.requestFocus() }
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value.word, { value = value.copy(word = it) },
                    Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, isError = conflict,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    label = { Text(stringResource(R.string.user_dict_settings_add_word_hint)) })
                OutlinedTextField(value.shortcut.orEmpty(), { value = value.copy(shortcut = it.ifBlank { null }) },
                    Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    label = { Text(stringResource(R.string.user_dict_settings_add_shortcut_hint)) })
                DropDownField(items = locales, selectedItem = value.locale, onSelected = { value = value.copy(locale = it) }) {
                    Text(it.displayName(context))
                }
                if (conflict) Text(stringResource(R.string.user_dict_word_already_present, value.locale.displayName(context)),
                    color = MaterialTheme.colorScheme.error)
                if (original.id != null) TextButton(onClick = { save(null) }, enabled = !busy) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = {
            TextButton(enabled = !busy && !conflict && value.word.isNotBlank(),
                onClick = { save(value.copy(word = value.word.trim(), shortcut = value.shortcut?.trim())) }) {
                Text(stringResource(R.string.save))
            }
        }
    )
}

private fun Locale?.displayName(context: Context) =
    this?.localizedDisplayName(context.resources) ?: context.getString(R.string.user_dict_settings_all_languages)

internal data class SavedWord(
    val id: Long? = null, val word: String = "", val shortcut: String? = null,
    val locale: Locale? = null, val frequency: Int = 250
) {
    fun matches(term: String) = word.contains(term, true) || shortcut?.contains(term, true) == true
    fun conflictsWith(other: SavedWord) = other.id != id && other.locale == locale && other.word == word.trim()

    // Update only the selected provider row. A failed edit must not delete the old spelling.
    fun write(resolver: ContentResolver, replacement: SavedWord?): Boolean {
        val where = "${Words._ID}=?"
        val args = arrayOf(id.toString())
        if (replacement == null)
            return id != null && resolver.delete(Words.CONTENT_URI, where, args) == 1
        val values = ContentValues().apply {
            put(Words.WORD, replacement.word)
            put(Words.FREQUENCY, frequency)
            put(Words.LOCALE, replacement.locale?.toString())
            put(Words.SHORTCUT, replacement.shortcut)
        }
        return if (id == null) resolver.insert(Words.CONTENT_URI, values) != null
        else resolver.update(Words.CONTENT_URI, values, where, args) == 1
    }
}

private fun readWords(resolver: ContentResolver): List<SavedWord>? {
    val columns = arrayOf(Words._ID, Words.WORD, Words.SHORTCUT, Words.LOCALE, Words.FREQUENCY)
    return resolver.query(Words.CONTENT_URI, columns, null, null, Words.WORD)?.use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val locale = cursor.getString(3)?.takeIf { it.isNotBlank() }?.let { Locale.forLanguageTag(it.replace('_', '-')) }
                add(SavedWord(cursor.getLong(0), cursor.getString(1), cursor.getString(2), locale, cursor.getInt(4)))
            }
        }
    }
}
