@file:OptIn(ExperimentalMaterial3Api::class)

package dev.flagboot.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.flagboot.core.Catalog
import dev.flagboot.core.Resolver
import dev.flagboot.system.Phase
import java.time.LocalDate

fun openShizuku(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
    val intent = launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        return
    }
}

fun openShizukuDownload(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        return
    }
}

private fun profileIcon(id: String): ImageVector = when (id) {
    "max_fps" -> Icons.Rounded.Speed
    "ultra" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.Tune
}

@Composable
fun HomeScreen(vm: AppViewModel, padding: PaddingValues) {
    val config by vm.config.collectAsStateWithLifecycle()
    val applied by vm.applied.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val installed by vm.installed.collectAsStateWithLifecycle()
    val usageDays by vm.usageDays.collectAsStateWithLifecycle()
    val usageAccess by vm.usageAccess.collectAsStateWithLifecycle()
    val lang = LocalLang.current
    val context = LocalContext.current
    val flags = remember(config) { Resolver.resolve(config) }
    val pending = flags.hashCode() != applied.hash
    var showHistory by remember { mutableStateOf(false) }
    val shortcutLabel = tr(S.launchRoblox)

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("FlagBoot", style = MaterialTheme.typography.headlineMedium)
                val label = when (shizuku.phase) {
                    Phase.Ready -> tr(if (shizuku.isRoot) S.shizukuReadyRoot else S.shizukuReadyAdb)
                    Phase.Connecting -> tr(S.shizukuConnecting)
                    Phase.NoPermission -> tr(S.shizukuGrant)
                    Phase.Unavailable -> tr(S.shizukuNeeded)
                }
                AssistChip(
                    onClick = {
                        when (shizuku.phase) {
                            Phase.NoPermission -> vm.requestShizuku()
                            Phase.Unavailable -> openShizuku(context)
                            else -> Unit
                        }
                    },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        item {
            val count by animateIntAsState(
                targetValue = applied.count,
                animationSpec = spring(stiffness = 120f),
                label = "count"
            )
            val profileName = config.profile?.let { Catalog.profile(it)?.title }?.let { tr(it) } ?: tr(S.customProfile)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(S.heroTitle), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(count.toString(), style = MaterialTheme.typography.displayLarge)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "/ ${flags.size} ${tr(S.heroConfigured)}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    Text(profileName, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (pending) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr(if (pending) S.pendingChanges else S.allApplied),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (applied.at == 0L) tr(S.neverApplied) else "${tr(S.lastApplied)}: ${formatDateTime(applied.at, lang)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            Text(tr(S.profilesTitle), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (profile in Catalog.profiles) {
                    val selected = config.profile == profile.id
                    val container by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        label = "profile"
                    )
                    Card(
                        onClick = { vm.selectProfile(profile.id) },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = container)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                profileIcon(profile.id),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                tr(profile.title),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
            val selectedProfile = config.profile?.let { Catalog.profile(it) }
            if (selectedProfile != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    tr(selectedProfile.desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SplitButton(
                    label = tr(S.apply),
                    loading = busy,
                    onClick = { vm.apply(false) },
                    modifier = Modifier.weight(1f)
                ) { dismiss ->
                    MenuItem(tr(S.applyRestart), Icons.Rounded.RestartAlt) {
                        dismiss()
                        vm.apply(true)
                    }
                    MenuItem(tr(S.launchRoblox), Icons.Rounded.PlayArrow) {
                        dismiss()
                        vm.launchRoblox()
                    }
                    MenuItem(tr(S.pinShortcut), Icons.Rounded.Add) {
                        dismiss()
                        vm.pinShortcut(shortcutLabel)
                    }
                    MenuItem(tr(S.resetFlags), Icons.Rounded.Delete) {
                        dismiss()
                        vm.removeApplied()
                    }
                }
                Spacer(Modifier.width(12.dp))
                FilledTonalIconButton(onClick = { vm.launchRoblox() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = tr(S.launchRoblox))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr(S.applyHint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (shizuku.phase != Phase.Ready) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            when (shizuku.phase) {
                                Phase.NoPermission -> tr(S.shizukuNoPermission)
                                Phase.Connecting -> tr(S.shizukuConnecting)
                                else -> tr(S.shizukuUnavailable)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        when (shizuku.phase) {
                            Phase.NoPermission -> Button(onClick = { vm.requestShizuku() }) { Text(tr(S.shizukuGrant)) }
                            Phase.Connecting -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { openShizuku(context) }) { Text(tr(S.shizukuOpen)) }
                                OutlinedButton(onClick = { openShizukuDownload(context) }) { Text(tr(S.shizukuGet)) }
                            }
                        }
                    }
                }
            }
        }

        if (installed.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        tr(S.robloxMissing),
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        item {
            val today = LocalDate.now().toEpochDay()
            val week = (today - 6..today).map { it to (usageDays[it] ?: 0L) }
            val peak = (week.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(tr(S.activityTitle), style = MaterialTheme.typography.titleMedium)
                        }
                        if (usageAccess) TextButton(onClick = { showHistory = true }) { Text(tr(S.history)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!usageAccess) {
                        Text(
                            tr(S.usageNeedBody),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (shizuku.phase == Phase.Ready) {
                                FilledTonalButton(onClick = { vm.grantUsage() }) { Text(tr(S.usageGrantShizuku)) }
                            }
                            OutlinedButton(onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }) { Text(tr(S.usageOpenSettings)) }
                        }
                    } else {
                        Text(tr(S.today), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatDuration(usageDays[today] ?: 0L, lang),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            for ((day, millis) in week) {
                                val fraction by animateFloatAsState(
                                    targetValue = (millis.toFloat() / peak).coerceIn(0.04f, 1f),
                                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f),
                                    label = "bar"
                                )
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(modifier = Modifier.height(64.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(fraction)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (day == today) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                                )
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(formatWeekday(day, lang), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistory) HistorySheet(usageDays) { showHistory = false }
}

@Composable
private fun HistorySheet(usageDays: Map<Long, Long>, onDismiss: () -> Unit) {
    val lang = LocalLang.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = LocalDate.now().toEpochDay()
    val entries = usageDays.filter { it.value > 0 && it.key <= today }.toList().sortedByDescending { it.first }
    val total = entries.sumOf { it.second }
    val peak = (entries.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val average = if (entries.isEmpty()) 0L else total / entries.size
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(tr(S.history), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            if (entries.isEmpty()) {
                Text(tr(S.noActivity), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(32.dp))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column {
                        Text(tr(S.total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDuration(total, lang), style = MaterialTheme.typography.titleMedium)
                    }
                    Column {
                        Text(tr(S.average), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDuration(average, lang), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(entries, key = { it.first }) { (day, millis) ->
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatDay(day, lang), style = MaterialTheme.typography.bodyMedium)
                                Text(formatDuration(millis, lang), style = MaterialTheme.typography.labelLarge)
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { millis.toFloat() / peak },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
