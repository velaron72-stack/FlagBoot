@file:OptIn(ExperimentalMaterial3Api::class)

package dev.flagboot.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.flagboot.core.Catalog
import dev.flagboot.core.Category
import dev.flagboot.core.Config
import dev.flagboot.core.Support
import dev.flagboot.core.Tweak

@Composable
fun TweaksScreen(vm: AppViewModel, padding: PaddingValues) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf(S.segTweaks, S.segEditor, S.segBackups)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = padding.calculateTopPadding() + 8.dp)
            .padding(horizontal = 16.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = section == index,
                    onClick = { section = index },
                    shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                    icon = { SegmentedButtonDefaults.Icon(active = section == index) }
                ) { Text(tr(label)) }
            }
        }
        AnimatedContent(
            targetState = section,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
            label = "section"
        ) { target ->
            val bottom = padding.calculateBottomPadding()
            when (target) {
                0 -> TweaksTab(vm, bottom)
                1 -> EditorTab(vm, bottom)
                else -> BackupsTab(vm, bottom)
            }
        }
    }
}

@Composable
private fun TweaksTab(vm: AppViewModel, bottom: androidx.compose.ui.unit.Dp) {
    val config by vm.config.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var reliable by rememberSaveable { mutableStateOf(false) }
    val visible = Catalog.tweaks.filter {
        (filter == null || it.category.name == filter) && (!reliable || it.support != Support.Community)
    }
    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = reliable, onClick = { reliable = !reliable }, label = { Text(tr(S.reliableOnly)) })
                }
                item {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(tr(S.all)) })
                }
                items(Category.entries.filter { c -> Catalog.tweaks.any { it.category == c } }) { category ->
                    FilterChip(
                        selected = filter == category.name,
                        onClick = { filter = category.name },
                        label = { Text(tr(S.category(category))) }
                    )
                }
            }
        }
        item {
            Text(
                "${config.tweaks.size} / ${Catalog.tweaks.size} ${tr(S.enabledCount)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Text(
                tr(S.communityNote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(visible, key = { it.id }) { tweak ->
            TweakCard(
                tweak = tweak,
                config = config,
                onToggle = { on -> vm.edit { it.toggled(tweak.id, on) } },
                onParam = { value -> vm.edit { it.withParam(tweak.id, value) } }
            )
        }
    }
}

@Composable
private fun TweakCard(tweak: Tweak, config: Config, onToggle: (Boolean) -> Unit, onParam: (Long) -> Unit) {
    val enabled = tweak.id in config.tweaks
    val container by animateColorAsState(
        if (enabled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "tweak"
    )
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr(tweak.title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr(tweak.desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SupportBadge(tweak.support)
                        Text(
                            tr(S.category(tweak.category)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    thumbContent = if (enabled) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )
            }
            AnimatedVisibility(visible = enabled) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    tweak.param?.let { param ->
                        val value = config.paramOf(tweak)
                        if (param.options.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (option in param.options) {
                                    FilterChip(
                                        selected = value == option,
                                        onClick = { onParam(option) },
                                        label = { Text("$option${param.unit}") }
                                    )
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Slider(
                                    value = value.toFloat(),
                                    onValueChange = { onParam(it.toLong()) },
                                    valueRange = param.min.toFloat()..param.max.toFloat(),
                                    steps = ((param.max - param.min) / param.step - 1).toInt().coerceAtLeast(0),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "$value${if (param.unit.isEmpty()) "" else " " + param.unit}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                    val lines = buildList {
                        tweak.param?.let { add("${it.flag} = ${config.paramOf(tweak)}") }
                        tweak.flags.forEach { (name, value) -> add("$name = $value") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        lines.joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
