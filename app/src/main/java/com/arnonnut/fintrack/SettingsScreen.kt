package com.arnonnut.fintrack

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    savedUrl: String,
    savedKey: String,
    apps: Map<String, String>,
    words: Set<String>,
    onSaveConnection: (url: String, key: String) -> Unit,
    onAddApp: () -> Unit,
    onEditApp: (packageName: String) -> Unit,
    onRemoveApp: (packageName: String) -> Unit,
    keywords: List<Keyword>,
    onAddKeyword: () -> Unit,
    onEditKeyword: (Keyword) -> Unit,
    onRemoveKeyword: (Keyword) -> Unit,
    onAddWord: () -> Unit,
    onEditWord: (String) -> Unit,
    onRemoveWord: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemModifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { ScreenTitle("Settings", itemModifier) }
        item {
            SettingsCard(
                title = "Google Sheet",
                description = "The sheet itself can stay private.",
                modifier = itemModifier
            ) {
                ConnectionForm(savedUrl, savedKey, onSaveConnection)
            }
        }
        item {
            SettingsCard(
                title = "Bank apps",
                description = "Only these apps are read. Tap to rename.",
                modifier = itemModifier
            ) {
                apps.toList().sortedBy { it.second }.forEach { (packageName, name) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = "Edit") { onEditApp(packageName) }
                    ) {
                        AppIcon(packageName, name)
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        IconButton(onClick = { onRemoveApp(packageName) }) {
                            Icon(painterResource(R.drawable.ic_close), "Remove $name")
                        }
                    }
                }
                AddButton("Add app", onAddApp)
            }
        }
        item {
            SettingsCard(
                title = "Keywords",
                description = "Words that mean money in or money out. Tap to edit.",
                modifier = itemModifier
            ) {
                keywords.forEach { keyword ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = "Edit") { onEditKeyword(keyword) }
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(keyword.words, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = keyword.app + if (keyword.type == INCOME) " · Money in" else " · Money out",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveKeyword(keyword) }) {
                            Icon(painterResource(R.drawable.ic_close), "Remove ${keyword.words}")
                        }
                    }
                }
                AddButton("Add keyword", onAddKeyword)
            }
        }
        item {
            SettingsCard(
                title = "Blocked words",
                description = "Notifications with these words are never sent.",
                modifier = itemModifier
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    words.sorted().forEach { word ->
                        InputChip(
                            selected = false,
                            onClick = { onEditWord(word) },
                            label = { Text(word) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onRemoveWord(word) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Remove $word",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        )
                    }
                }
                AddButton("Add word", onAddWord)
            }
        }
    }
}

@Composable
private fun ConnectionForm(
    savedUrl: String,
    savedKey: String,
    onSave: (url: String, key: String) -> Unit
) {
    var url by rememberSaveable { mutableStateOf(savedUrl) }
    // not rememberSaveable, that would put the key in Android's saved state
    var key by remember { mutableStateOf(savedKey) }
    var showKey by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(savedUrl to savedKey) }

    val current = url.trim() to key.trim()
    val urlIsWrong = current.first.isNotEmpty() && !isScriptUrl(current.first)
    val isSaved = current == saved && current.second.isNotEmpty()

    var showGuide by remember { mutableStateOf(false) }
    if (showGuide) SetupGuideDialog(onDismiss = { showGuide = false })
    FilledTonalButton(onClick = { showGuide = true }) { Text("Setup guide") }

    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("Web app URL") },
        placeholder = { Text("https://script.google.com/…/exec") },
        isError = urlIsWrong,
        supportingText = if (urlIsWrong) {
            { Text("Must start with https://script.google.com/ and end with /exec") }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = key,
        onValueChange = { key = it },
        label = { Text("Key") },
        singleLine = true,
        visualTransformation =
            if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        // stops the keyboard from learning the key
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show") }
        },
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = {
            onSave(current.first, current.second)
            saved = current
        },
        enabled = isScriptUrl(current.first) && current.second.isNotEmpty() && !isSaved,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (isSaved) "Saved" else "Save")
    }
}

@Composable
private fun SettingsCard(
    title: String,
    description: String,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
private fun AddButton(text: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
        Text(text, Modifier.padding(start = 8.dp))
    }
}
