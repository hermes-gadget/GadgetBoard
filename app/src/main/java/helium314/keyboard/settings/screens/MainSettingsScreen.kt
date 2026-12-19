// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.NextScreenIcon
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.PersonalControl
import helium314.keyboard.settings.SettingsActivity

@Composable
fun MainSettingsScreen(
    onClickLanguage: () -> Unit,
    onClickWords: () -> Unit,
    onClickBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val revision = (ctx.getActivity() as SettingsActivity).prefChanged.collectAsState().value
    val enabled = remember(revision) { SubtypeSettings.getEnabledSubtypes(true).joinToString { it.displayName() } }
    val privateMode = remember(revision) { prefs.getBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
    val scheme = MaterialTheme.colorScheme

    Surface(color = scheme.surfaceContainerLow) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 576.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onClickBack)
                    Text(stringResource(R.string.english_ime_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                }
                KeyboardSetup()
                Group(R.string.personal_typing) {
                    LinkRow(R.drawable.ic_settings_languages, R.string.personal_languages, enabled, onClickLanguage)
                    Rule()
                    LinkRow(R.drawable.ic_dictionary, R.string.personal_words, null, onClickWords)
                    for (control in PersonalControl.entries.filterNot { it.privacy }) {
                        Rule()
                        ControlRow(control, revision)
                    }
                }
                Group(R.string.personal_privacy) {
                    ControlRow(PersonalControl.Private, revision)
                    if (!privateMode) {
                        Rule()
                        ControlRow(PersonalControl.Clipboard, revision)
                    }
                }
                var licences by remember { mutableStateOf(false) }
                if (licences) LicenceDialog { licences = false }
                TextButton(
                    onClick = { licences = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.personal_version, BuildConfig.VERSION_NAME))
                }
            }
        }
    }
}

@Composable
private fun KeyboardSetup() {
    val context = LocalContext.current
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    fun step() = when {
        !UncachedInputMethodManagerUtils.isThisImeEnabled(context, imm) -> 0
        !UncachedInputMethodManagerUtils.isThisImeCurrent(context, imm) -> 1
        else -> 2
    }
    var state by remember { mutableIntStateOf(step()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        state = step()
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val watcher = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { state = step() }
        }
        for (key in listOf(AndroidSettings.Secure.DEFAULT_INPUT_METHOD, AndroidSettings.Secure.ENABLED_INPUT_METHODS))
            resolver.registerContentObserver(AndroidSettings.Secure.getUriFor(key), false, watcher)
        onDispose { resolver.unregisterContentObserver(watcher) }
    }
    if (state == 2) {
        // Keep test text in this composition only. Never restore it from saved state.
        var value by remember { mutableStateOf("") }
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(stringResource(R.string.personal_try)) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = true),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            maxLines = 3
        )
    } else {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (state == 0) R.string.personal_setup else R.string.personal_choose),
                    style = MaterialTheme.typography.titleMedium)
                Button(onClick = {
                    if (state == 0) launcher.launch(Intent(AndroidSettings.ACTION_INPUT_METHOD_SETTINGS))
                    else imm.showInputMethodPicker()
                }) {
                    Text(stringResource(if (state == 0) R.string.setup_step1_action else R.string.setup_step2_action))
                }
            }
        }
    }
}

@Composable
private fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Text(stringResource(title), color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 14.dp, top = 22.dp, bottom = 8.dp))
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(content = content)
    }
}

@Composable
private fun Rule() {
    HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
}

@Composable
private fun LinkRow(icon: Int, title: Int, detail: String?, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = open).heightIn(min = 60.dp)
        .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        NextScreenIcon()
    }
}

@Composable
private fun ControlRow(control: PersonalControl, revision: Int) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val checked = remember(control, revision) { prefs.getBoolean(control.key, control.default) }
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { value ->
        prefs.edit { putBoolean(control.key, value) }
        if (control == PersonalControl.Clipboard && !value) ClipboardDao.getInstance(ctx)?.clearNonPinned()
    }.heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(control.title), style = MaterialTheme.typography.bodyLarge)
            val detail = if (control == PersonalControl.Clipboard) {
                val minutes = ClipboardDao.retentionMinutes(prefs)
                pluralStringResource(R.plurals.personal_clipboard_detail, minutes, minutes)
            } else control.detail?.let { stringResource(it) }
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LicenceDialog(close: () -> Unit) {
    val context = LocalContext.current
    val sections = remember {
        listOf("licences/GadgetBoard.txt", "licences/Inter-OFL.txt", "emoji-search/LICENSE", "licences/GPL-3.0.txt", "licences/CC-BY-SA-4.0.txt")
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.license)) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn {
                items(sections.size) { index ->
                    val contents = remember(index) {
                        context.assets.open(sections[index]).bufferedReader().use { it.readText() }
                    }
                    Text(contents, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(android.R.string.ok)) } }
    )
}
