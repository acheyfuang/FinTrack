package com.arnonnut.fintrack

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource

@Composable
fun FinTrackApp(
    rules: Rules,
    inbox: Inbox,
    accessGranted: Boolean,
    onOpenAccessSettings: () -> Unit
) {
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }

    var apps by remember { mutableStateOf(rules.apps) }
    var words by remember { mutableStateOf(rules.blockedWords) }
    var keywords by remember { mutableStateOf(rules.keywords) }
    var connected by remember { mutableStateOf(rules.isConnected) }

    val changes by Inbox.changes.collectAsState()
    val entries = remember(changes) { inbox.latest() }

    // open dialogs, null = closed
    var pickingApp by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<String?>(null) }
    var editingWord by remember { mutableStateOf<String?>(null) }
    var ignoringTitle by remember { mutableStateOf<String?>(null) }
    var editingKeyword by remember { mutableStateOf<Keyword?>(null) }

    fun saveKeywords(newKeywords: List<Keyword>) {
        rules.keywords = newKeywords.distinct()
        keywords = rules.keywords
    }

    fun saveWords(newWords: Set<String>) {
        rules.blockedWords = newWords
        words = newWords
    }

    fun sendAgain(which: (Entry) -> Boolean) = inbox.latest().filter(which).forEach {
        inbox.setReply(it.id, null)
        SendWorker.enqueue(context, it.id)
    }

    // after a new keyword, retry what the script couldn't read
    fun retryUnmatched(app: String) = sendAgain { it.app == app && needsKeyword(it.reply) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = !showSettings,
                    onClick = { showSettings = false },
                    icon = { Icon(painterResource(R.drawable.ic_home), contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = showSettings,
                    onClick = { showSettings = true },
                    icon = { Icon(painterResource(R.drawable.ic_settings), contentDescription = null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()
        if (showSettings) {
            SettingsScreen(
                savedUrl = rules.scriptUrl,
                savedKey = rules.scriptKey,
                apps = apps,
                words = words,
                onSaveConnection = { url, key ->
                    rules.saveConnection(url, key)
                    connected = rules.isConnected
                    inbox.unsent().forEach { SendWorker.enqueue(context, it.id) }
                },
                onAddApp = { pickingApp = true },
                onEditApp = { editingApp = it },
                onRemoveApp = {
                    rules.removeApp(it)
                    apps = rules.apps
                },
                keywords = keywords,
                onAddKeyword = { editingKeyword = Keyword("", "", "") },
                onEditKeyword = { editingKeyword = it },
                onRemoveKeyword = { saveKeywords(keywords - it) },
                onAddWord = { editingWord = "" },
                onEditWord = { editingWord = it },
                onRemoveWord = { saveWords(words - it) },
                modifier = modifier
            )
        } else {
            HomeScreen(
                connected = connected,
                accessGranted = accessGranted,
                apps = apps,
                words = words,
                entries = entries,
                onConnect = { showSettings = true },
                onOpenAccessSettings = onOpenAccessSettings,
                onAddApp = { pickingApp = true },
                onSendTest = { postTestNotification(context) },
                onIgnore = { ignoringTitle = it.title },
                onUndoIgnore = { entry ->
                    saveWords(words.filterNot { isBlocked(entry.message, setOf(it)) }.toSet())
                },
                onSendAgain = { sendAgain { sendFailed(it.reply) } },
                onTeach = { entry, type ->
                    val new = Keyword(entry.app, suggestWords(entry.title, entry.text), type)
                    // goes first because the script uses the first match
                    saveKeywords(listOf(new) + keywords.filterNot { it.app == new.app && it.words == new.words })
                    retryUnmatched(new.app)
                },
                modifier = modifier
            )
        }
    }

    if (pickingApp) {
        AppPickerDialog(
            onPick = { packageName, label ->
                // don't overwrite a renamed app
                if (packageName !in apps) rules.saveApp(packageName, label)
                apps = rules.apps
                pickingApp = false
            },
            onDismiss = { pickingApp = false }
        )
    }

    editingApp?.let { packageName ->
        TextDialog(
            title = "Name in the sheet",
            initial = apps[packageName].orEmpty(),
            hint = "Used when the message doesn't say who was paid",
            onSave = {
                // keywords are stored by app name
                val oldName = apps[packageName]
                saveKeywords(keywords.map { k -> if (k.app == oldName) k.copy(app = it) else k })
                rules.saveApp(packageName, it)
                apps = rules.apps
                editingApp = null
            },
            onDismiss = { editingApp = null }
        )
    }

    editingWord?.let { oldWord ->
        TextDialog(
            title = "Blocked word",
            initial = oldWord,
            hint = "Notifications with this word are never sent",
            onSave = {
                saveWords(words - oldWord + it)
                editingWord = null
            },
            onDismiss = { editingWord = null }
        )
    }

    editingKeyword?.let { old ->
        KeywordDialog(
            initial = old,
            appNames = (apps.values + keywords.map { it.app } + old.app).filter { it.isNotBlank() }.distinct(),
            onSave = { new ->
                saveKeywords(
                    if (old in keywords) keywords.map { if (it == old) new else it } else keywords + new
                )
                editingKeyword = null
                retryUnmatched(new.app)
            },
            onDismiss = { editingKeyword = null }
        )
    }

    ignoringTitle?.let { title ->
        TextDialog(
            title = "Ignore similar",
            initial = title,
            hint = "Blocks every notification with these words, real transactions too. " +
                "You can undo it on the message or in Settings.",
            onSave = {
                saveWords(words + it)
                ignoringTitle = null
            },
            onDismiss = { ignoringTitle = null }
        )
    }
}
