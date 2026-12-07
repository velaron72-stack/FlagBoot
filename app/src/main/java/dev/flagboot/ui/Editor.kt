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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.flagboot.core.Catalog
import dev.flagboot.core.Category
import dev.flagboot.core.FlagDef
import dev.flagboot.core.FlagRules
import dev.flagboot.core.FlagType
import dev.flagboot.core.Resolver
import dev.flagboot.core.Support

private enum class Source { Tweak, Custom, None }

private data class FlagRow(val name: String, val def: FlagDef?, val value: String?, val source: Source) {
    val type: FlagType? get() = def?.type ?: FlagRules.typeOf(name)
    val category: Category get() = def?.category ?: Category.Other
}

@Composable
fun EditorTab(vm: AppViewModel, bottom: Dp) {
    val config by vm.config.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var support by rememberSaveable { mutableStateOf<String?>(null) }
    var onlyActive by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val lang = LocalLang.current

    val rows = remember(config) {
        val effective = Resolver.resolve(config)
        val fromTweaks = Resolver.resolve(config.copy(custom = emptyMap()))
        val names = LinkedHashSet<String>()
        Catalog.flags.forEach { names.add(it.name) }
        names.addAll(effective.keys)
        names.map { name ->
            val source = when {
                name in config.custom -> Source.Custom
                name in fromTweaks -> Source.Tweak
                else -> Source.None
            }
            FlagRow(name, Catalog.flag(name), effective[name], source)
        }.sortedWith(compareByDescending<FlagRow> { it.value != null }.thenBy { it.name })
    }
    val needle = query.trim().lowercase()
    val filtered = rows.filter { row ->
        (needle.isEmpty() || row.name.lowercase().contains(needle) ||
            (row.def?.info?.pick(lang)?.lowercase()?.contains(needle) == true)) &&
            (category == null || row.category.name == category) &&
            (type == null || row.type?.name == type) &&
            (support == null || row.def?.support?.name == support) &&
            (!onlyActive || row.value != null)
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(tr(S.search)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = null) }
                        }
                    },
                    shape = MaterialTheme.shapes.extraLarge
                )
                FilledTonalIconButton(onClick = { adding = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = tr(S.addFlag))
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = onlyActive, onClick = { onlyActive = !onlyActive }, label = { Text(tr(S.onlyActive)) })
                }
                items(Category.entries.toList()) { c ->
                    FilterChip(
                        selected = category == c.name,
                        onClick = { category = if (category == c.name) null else c.name },
                        label = { Text(tr(S.category(c))) }
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FlagType.entries.toList()) { t ->
                    FilterChip(
                        selected = type == t.name,
                        onClick = { type = if (type == t.name) null else t.name },
                        label = { Text(tr(S.type(t))) }
                    )
                }
                items(Support.entries.toList()) { s ->
                    FilterChip(
                        selected = support == s.name,
                        onClick = { support = if (support == s.name) null else s.name },
                        label = { Text(tr(S.support(s))) }
                    )
                }
            }
        }
        item {
            Text(
                "${tr(S.showing)} ${filtered.size} ${tr(S.of)} ${rows.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (filtered.isEmpty()) {
            item {
                Text(tr(S.nothingFound), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 24.dp))
            }
        }
        items(filtered, key = { it.name }) { row ->
            Card(
                onClick = { selected = row.name },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (row.value != null) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.name, style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.def?.let { SupportBadge(it.support) }
                        Text(
                            if (row.value != null) "= ${row.value}" else "${tr(S.defaultValue)}: ${row.def?.default ?: tr(S.unknown)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    row.def?.let {
                        Text(
                            tr(it.info),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    val current = selected?.let { name -> rows.firstOrNull { it.name == name } }
    if (current != null) FlagSheet(current, vm) { selected = null }
    if (adding) AddFlagDialog(vm) { adding = false }
}

@Composable
private fun FlagSheet(row: FlagRow, vm: AppViewModel, onDismiss: () -> Unit) {
    val config by vm.config.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val def = row.def
    val initial = config.custom[row.name] ?: row.value ?: def?.default ?: if (row.type == FlagType.Bool) "false" else ""
    var value by remember(row.name) { mutableStateOf(initial) }
    val issue = FlagRules.validate(row.name, value, def?.min, def?.max)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SelectionContainer {
                Text(row.name, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
            }
            if (def != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SupportBadge(def.support)
                    Text(tr(S.supportInfo(def.support)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(tr(def.info), style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider()
            DetailLine(tr(S.type), row.type?.let { tr(S.type(it)) } ?: tr(S.unknown))
            DetailLine(tr(S.defaultValue), def?.default ?: tr(S.unknown))
            if (def?.min != null || def?.max != null) DetailLine(tr(S.range), "${def?.min ?: "…"} … ${def?.max ?: "…"}")
            DetailLine(
                tr(S.source),
                when (row.source) {
                    Source.Custom -> tr(S.sourceCustom)
                    Source.Tweak -> tr(S.sourceTweak)
                    Source.None -> tr(S.sourceNone)
                }
            )
            if (row.source == Source.Tweak) {
                Text(tr(S.overridesTweak), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (row.type == FlagType.Bool) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.flagValue), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = value.equals("true", true), onCheckedChange = { value = it.toString() })
                }
            } else {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr(S.flagValue)) },
                    singleLine = true,
                    isError = issue != null,
                    supportingText = { issue?.let { Text(tr(S.issue(it))) } },
                    keyboardOptions = KeyboardOptions(keyboardType = if (row.type == FlagType.Int) KeyboardType.Number else KeyboardType.Text)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        vm.edit { it.withCustom(row.name, value) }
                        onDismiss()
                    },
                    enabled = issue == null
                ) { Text(tr(S.save)) }
                if (row.source == Source.Custom) {
                    OutlinedButton(onClick = {
                        vm.edit { it.withoutCustom(row.name) }
                        onDismiss()
                    }) { Text(tr(S.removeOverride)) }
                }
                TextButton(onClick = { clipboard.setText(AnnotatedString(row.name)) }) { Text(tr(S.copyName)) }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AddFlagDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    val trimmed = name.trim()
    val issue = FlagRules.validate(trimmed, value)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(S.addFlag)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr(S.flagName)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(tr(S.flagValue)) },
                    singleLine = true,
                    isError = issue != null && value.isNotEmpty(),
                    supportingText = { if (issue != null && (value.isNotEmpty() || trimmed.isNotEmpty())) Text(tr(S.issue(issue))) }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = issue == null,
                onClick = {
                    vm.edit { it.withCustom(trimmed, value) }
                    onDismiss()
                }
            ) { Text(tr(S.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(S.cancel)) } }
    )
}
