@file:OptIn(ExperimentalMaterial3Api::class)

package dev.flagboot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.flagboot.BuildConfig
import dev.flagboot.core.L10n
import dev.flagboot.data.LangChoice
import dev.flagboot.data.ModeChoice
import dev.flagboot.data.ThemeChoice
import dev.flagboot.system.Phase
import dev.flagboot.system.Updater

@Composable
private fun SettingsCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun <T> ChoiceRow(label: String, options: List<Pair<T, L10n>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for ((value, text) in options) {
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(tr(text)) },
                    leadingIcon = if (value == selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, padding: PaddingValues) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val installed by vm.installed.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val lastCheck by vm.lastCheck.collectAsStateWithLifecycle()
    val lang = LocalLang.current
    val context = LocalContext.current

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Text(tr(S.navSettings), style = MaterialTheme.typography.headlineMedium) }

        item {
            SettingsCard(Icons.Rounded.Palette, tr(S.appearance)) {
                ChoiceRow(
                    tr(S.theme),
                    listOf(
                        ThemeChoice.Graphite to S.themeGraphite,
                        ThemeChoice.Purple to S.themePurple,
                        ThemeChoice.Dynamic to S.themeDynamic
                    ),
                    settings.theme
                ) { vm.setTheme(it) }
                ChoiceRow(
                    tr(S.mode),
                    listOf(
                        ModeChoice.System to S.modeSystem,
                        ModeChoice.Light to S.modeLight,
                        ModeChoice.Dark to S.modeDark
                    ),
                    settings.mode
                ) { vm.setMode(it) }
            }
        }

        item {
            SettingsCard(Icons.Rounded.Language, tr(S.language)) {
                ChoiceRow(
                    tr(S.language),
                    listOf(
                        LangChoice.System to S.langSystem,
                        LangChoice.En to S.langEn,
                        LangChoice.Ru to S.langRu
                    ),
                    settings.lang
                ) { vm.setLang(it) }
            }
        }

        item {
            SettingsCard(Icons.Rounded.Shield, tr(S.shizukuTitle)) {
                Text(
                    when (shizuku.phase) {
                        Phase.Ready -> tr(if (shizuku.isRoot) S.shizukuReadyRoot else S.shizukuReadyAdb)
                        Phase.Connecting -> tr(S.shizukuConnecting)
                        Phase.NoPermission -> tr(S.shizukuNoPermission)
                        Phase.Unavailable -> tr(S.shizukuUnavailable)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                when (shizuku.phase) {
                    Phase.NoPermission -> Button(onClick = { vm.requestShizuku() }) { Text(tr(S.shizukuGrant)) }
                    Phase.Unavailable -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { openShizuku(context) }) { Text(tr(S.shizukuOpen)) }
                        OutlinedButton(onClick = { openShizukuDownload(context) }) { Text(tr(S.shizukuGet)) }
                    }
                    else -> Unit
                }
                if (installed.size > 1) {
                    ChoiceRow(
                        tr(S.targetClient),
                        listOf(
                            "auto" to S.targetAuto,
                            "com.roblox.client" to S.targetGlobal,
                            "com.roblox.client.vnggames" to S.targetVng
                        ),
                        settings.target
                    ) { vm.setTarget(it) }
                }
            }
        }

        item {
            SettingsCard(Icons.Rounded.Speed, tr(S.smoothTitle)) {
                ChoiceRow(
                    tr(S.smoothRate),
                    listOf(
                        0 to S.smoothOff,
                        90 to S.smoothHz90,
                        120 to S.smoothHz120,
                        144 to S.smoothHz144
                    ),
                    settings.refreshRate
                ) { vm.setRefreshRate(it) }
                Text(
                    tr(S.smoothNote),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SettingsCard(Icons.Rounded.SystemUpdate, tr(S.updates)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.autoUpdate), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = settings.autoUpdate, onCheckedChange = { vm.setAutoUpdate(it) })
                }
                Column {
                    Text(
                        "${tr(S.version)}: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "${tr(S.lastCheck)}: ${if (lastCheck == 0L) tr(S.never) else formatDateTime(lastCheck, lang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!Updater.configured()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tr(S.notConfigured),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val checking = update is UpdateUi.Checking
                FilledTonalButton(onClick = { vm.checkUpdates(true) }, enabled = !checking) {
                    Text(if (checking) tr(S.checking) else tr(S.checkNow))
                }
            }
        }

        item {
            SettingsCard(Icons.Rounded.Info, tr(S.about)) {
                Text(tr(S.aboutBody), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
