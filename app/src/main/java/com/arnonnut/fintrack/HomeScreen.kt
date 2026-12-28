package com.arnonnut.fintrack

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// for landscape
val MaxContentWidth = 640.dp

@Composable
fun HomeScreen(
    connected: Boolean,
    accessGranted: Boolean,
    apps: Map<String, String>,
    words: Set<String>,
    entries: List<Entry>,
    onConnect: () -> Unit,
    onOpenAccessSettings: () -> Unit,
    onAddApp: () -> Unit,
    onSendTest: () -> Unit,
    onIgnore: (Entry) -> Unit,
    onUndoIgnore: (Entry) -> Unit,
    onTeach: (Entry, type: String) -> Unit,
    onSendAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemModifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { ScreenTitle("FinTrack", itemModifier) }
        item {
            StatusCard(
                connected = connected,
                accessGranted = accessGranted,
                appCount = apps.size,
                onConnect = onConnect,
                onOpenAccessSettings = onOpenAccessSettings,
                onAddApp = onAddApp,
                onSendTest = onSendTest,
                modifier = itemModifier
            )
        }
        item { SectionTitle("Recent activity", itemModifier) }
        if (entries.isEmpty()) {
            item {
                Text(
                    text = "No notifications yet",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = itemModifier
                )
            }
        }
        items(entries, key = { it.id }) { entry ->
            EntryCard(
                entry = entry,
                packageName = apps.entries.firstOrNull { it.value == entry.app }?.key,
                connected = connected,
                ignored = isBlocked(entry.message, words),
                onIgnore = { onIgnore(entry) },
                onUndoIgnore = { onUndoIgnore(entry) },
                onTeach = { onTeach(entry, it) },
                onSendAgain = onSendAgain,
                modifier = itemModifier
            )
        }
    }
}

@Composable
private fun StatusCard(
    connected: Boolean,
    accessGranted: Boolean,
    appCount: Int,
    onConnect: () -> Unit,
    onOpenAccessSettings: () -> Unit,
    onAddApp: () -> Unit,
    onSendTest: () -> Unit,
    modifier: Modifier
) {
    val stepsDone = listOf(connected, accessGranted, appCount > 0).count { it }
    val ready = stepsDone == 3

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(Modifier.padding(24.dp)) {
            Text(
                text = if (ready) "Running" else "Setup",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    !ready -> "$stepsDone of 3 done"
                    appCount == 1 -> "Reading 1 app"
                    else -> "Reading $appCount apps"
                },
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )
            if (!ready) {
                SetupStep(1, "Connect your Google Sheet", connected, onConnect)
                SetupStep(2, "Allow notification access", accessGranted, onOpenAccessSettings)
                SetupStep(3, "Choose your bank apps", appCount > 0, onAddApp)
            }
            if (connected && accessGranted) {
                Button(onClick = onSendTest, modifier = Modifier.padding(top = 4.dp)) {
                    Text("Send a 1.00 baht test")
                }
            }
        }
    }
}

@Composable
private fun SetupStep(number: Int, text: String, done: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !done, onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (done) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "Done",
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text("$number", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (done) FontWeight.Normal else FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (!done) Text("Set up", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun EntryCard(
    entry: Entry,
    packageName: String?,
    connected: Boolean,
    ignored: Boolean,
    onIgnore: () -> Unit,
    onUndoIgnore: () -> Unit,
    onTeach: (type: String) -> Unit,
    onSendAgain: () -> Unit,
    modifier: Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIcon(packageName, entry.app)
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${entry.app} · " + DateUtils.formatDateTime(
                            LocalContext.current,
                            entry.time,
                            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or
                                DateUtils.FORMAT_ABBREV_MONTH
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = entry.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { StatusPill(entry.reply, connected) }
                // hidden on recognised messages, it would block the next real ones too
                if (ignored) {
                    TextButton(onClick = onUndoIgnore) { Text("Undo ignore") }
                } else if (needsKeyword(entry.reply)) {
                    TextButton(onClick = onIgnore) { Text("Ignore similar") }
                }
            }
            if (sendFailed(entry.reply)) {
                Button(onClick = onSendAgain, modifier = Modifier.fillMaxWidth()) {
                    Text("Send again")
                }
            }
            if (needsKeyword(entry.reply) && entry.text.any { it.isDigit() }) {
                Text("Was this money in or out?")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onTeach(INCOME) }, modifier = Modifier.weight(1f)) { Text("Money in") }
                    Button(onClick = { onTeach(EXPENSE) }, modifier = Modifier.weight(1f)) { Text("Money out") }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(reply: String?, connected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val good = colors.primaryContainer to colors.onPrimaryContainer
    val quiet = colors.surfaceContainerHighest to colors.onSurfaceVariant
    val bad = colors.errorContainer to colors.onErrorContainer

    val (label, color) = when (reply) {
        null -> (if (connected) "Waiting to send" else "Waiting for setup") to quiet
        "logged" -> "Added to sheet" to good
        "own transfer" -> "Own transfer, not in totals" to quiet
        "duplicate" -> "Duplicate, left out" to quiet
        "NO AMOUNT" -> "No amount found" to quiet
        "NO KEYWORD" -> "Added, in/out missing" to bad
        "ignored" -> "Ignored as OTP" to quiet
        "no" -> "Wrong key, check Settings" to bad
        else -> reply to bad
    }
    Surface(shape = CircleShape, color = color.first, contentColor = color.second) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
