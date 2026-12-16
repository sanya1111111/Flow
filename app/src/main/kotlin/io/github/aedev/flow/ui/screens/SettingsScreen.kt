package io.github.aedev.flow.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aedev.flow.R
import io.github.aedev.flow.data.model.FlowThemeMode
import io.github.aedev.flow.data.model.SponsorBlockAction
import io.github.aedev.flow.data.model.SponsorBlockCategories
import io.github.aedev.flow.ui.FlowViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: FlowViewModel,
    onBack: () -> Unit,
    onOpenTaste: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showNewPipeDialog by remember { mutableStateOf(false) }
    var newPipeJson by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleLarge)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 11 Flow Themes
            item {
                Text("Appearance (11 Themes)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.displayName) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Filled.Check, contentDescription = null) }
                            } else null,
                            modifier = Modifier.testTag("theme_chip_${mode.name}"),
                        )
                    }
                }
            }

            // Playback Settings
            item {
                Text("Playback", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(8.dp))
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingSwitchRow(
                            title = "Background Playback",
                            subtitle = "Keep listening when the screen is off or minimized",
                            checked = settings.backgroundPlaybackEnabled,
                            onCheckedChange = { viewModel.setBackgroundPlaybackEnabled(it) },
                        )
                        SettingSwitchRow(
                            title = "Subtitles / Captions",
                            subtitle = "Prefer captions when available",
                            checked = settings.captionsEnabled,
                            onCheckedChange = { viewModel.setCaptionsEnabled(it) },
                        )
                        Text("Default Resolution", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("1080p", "720p", "480p", "360p").forEach { q ->
                                FilterChip(
                                    selected = settings.defaultQuality == q,
                                    onClick = { viewModel.setDefaultQuality(q) },
                                    label = { Text(q) },
                                )
                            }
                        }
                    }
                }
            }

            // SponsorBlock
            item {
                Text("SponsorBlock", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(8.dp))
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingSwitchRow(
                            title = "Enable SponsorBlock",
                            subtitle = "Uses SHA-256 hash prefix lookup for privacy",
                            checked = settings.sponsorBlockEnabled,
                            onCheckedChange = { viewModel.setSponsorBlockEnabled(it) },
                        )
                        if (settings.sponsorBlockEnabled) {
                            SponsorBlockCategories.all.forEach { cat ->
                                val current = settings.sponsorBlockActions[cat] ?: SponsorBlockAction.SKIP
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val entries = SponsorBlockAction.entries
                                            val next = entries[(entries.indexOf(current) + 1) % entries.size]
                                            viewModel.setSponsorBlockAction(cat, next)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(SponsorBlockCategories.displayName(cat), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(current.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // DeArrow & RYD
            item {
                Text("Privacy & Community", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(8.dp))
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingSwitchRow(
                            title = "DeArrow Anti-Clickbait",
                            subtitle = "Replace sensational titles with community alternatives",
                            checked = settings.deArrowEnabled,
                            onCheckedChange = { viewModel.setDeArrowEnabled(it) },
                        )
                        SettingSwitchRow(
                            title = "Return YouTube Dislike",
                            subtitle = "Show community-restored dislike counts on videos",
                            checked = settings.returnYouTubeDislikeEnabled,
                            onCheckedChange = { viewModel.setReturnYouTubeDislikeEnabled(it) },
                        )
                    }
                }
            }

            // Data & Import
            item {
                Text("FlowNeuro & Data", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenTaste, modifier = Modifier.fillMaxWidth()) {
                        Text("Open Your Taste Transparency Dashboard")
                    }
                    OutlinedButton(onClick = { showNewPipeDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Import Subscriptions from NewPipe JSON")
                    }
                    OutlinedButton(onClick = { viewModel.clearHistory() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear Local Watch History")
                    }
                }
            }
        }
    }

    if (showNewPipeDialog) {
        AlertDialog(
            onDismissRequest = { showNewPipeDialog = false },
            title = { Text("Import NewPipe Subscriptions") },
            text = {
                OutlinedTextField(
                    value = newPipeJson,
                    onValueChange = { newPipeJson = it },
                    label = { Text("Paste NewPipe subscriptions JSON") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importNewPipeSubscriptions(newPipeJson)
                        newPipeJson = ""
                        showNewPipeDialog = false
                    },
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showNewPipeDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
