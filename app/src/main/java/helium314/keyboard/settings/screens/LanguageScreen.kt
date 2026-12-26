// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity

@Composable
fun LanguageScreen(
    onClickBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val revision = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val enabledSubtypes = remember(revision) { SubtypeSettings.getEnabledSubtypes(true).toList() }
    val available = remember { SubtypeSettings.getAllAvailableSubtypes().sortedBy { it.displayName() } }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 576.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onClickBack)
                    Text(stringResource(R.string.personal_languages),
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                }
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                    Column {
                        available.forEachIndexed { index, subtype ->
                            if (index > 0) HorizontalDivider(
                                Modifier.padding(horizontal = 18.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)
                            )
                            SubtypeRow(subtype, enabledSubtypes)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtypeRow(subtype: android.view.inputmethod.InputMethodSubtype, enabled: List<android.view.inputmethod.InputMethodSubtype>) {
    val ctx = LocalContext.current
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
                } else {
                    val current = SubtypeSettings.getSelectedSubtype(ctx.prefs())
                    SubtypeSettings.removeEnabledSubtype(ctx, subtype)
                    if (current == subtype)
                        SubtypeSettings.setSelectedSubtype(ctx.prefs(), enabled.first { it != subtype })
                }
            }
        ).padding(vertical = 6.dp, horizontal = 18.dp)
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
}
