@file:OptIn(ExperimentalMaterial3Api::class)

package dev.flagboot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import dev.flagboot.BuildConfig
import dev.flagboot.core.Release
import dev.flagboot.core.ReleaseNotes

@Composable
fun UpdateDialog(vm: AppViewModel) {
    val show by vm.showUpdate.collectAsStateWithLifecycle()
    val state by vm.update.collectAsStateWithLifecycle()
    if (!show) return
    val release: Release = when (val s = state) {
        is UpdateUi.Available -> s.release
        is UpdateUi.Downloading -> s.release
        is UpdateUi.Installing -> s.release
        else -> return
    }
    val lang = LocalLang.current
    val working = state is UpdateUi.Downloading || state is UpdateUi.Installing
    val notes = remember(release, lang) { ReleaseNotes.pick(release.body, lang) }

    AlertDialog(
        onDismissRequest = { if (!working) vm.dismissUpdate() },
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
        title = { Text(tr(S.updateTitle)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VersionPill(tr(S.updateCurrent), BuildConfig.VERSION_NAME, false)
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.rotate(-90f))
                    VersionPill(tr(S.updateNew), release.version.removePrefix("v"), true)
                }
                Text(tr(S.updateNotes), style = MaterialTheme.typography.titleSmall)
                Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        notes.ifBlank { tr(S.updateNoNotes) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (val s = state) {
                    is UpdateUi.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${tr(S.downloading)} ${(s.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateUi.Installing -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr(S.installing), style = MaterialTheme.typography.labelLarge)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    else -> Spacer(Modifier.height(0.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.startUpdate() }, enabled = !working && release.asset != null) {
                Text(tr(S.download))
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.dismissUpdate() }, enabled = !working) { Text(tr(S.later)) }
        }
    )
}

@Composable
private fun VersionPill(label: String, version: String, highlight: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(version, style = MaterialTheme.typography.titleMedium)
        }
    }
}
