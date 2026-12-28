package com.arnonnut.fintrack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

const val INCOME = "Income"
const val EXPENSE = "Expense"

/** A message from [app] matching [words] is money in or out. {amount} is the number, * is any text. */
data class Keyword(val app: String, val words: String, val type: String)

val DefaultKeywords = listOf(
    Keyword("K PLUS", "รายการเงินเข้า", INCOME),
    Keyword("K PLUS", "รายการโอน/ถอน", EXPENSE),
    Keyword("ttb touch", "Money transfer-Success", EXPENSE)
)

fun needsKeyword(reply: String?): Boolean = reply == "NO KEYWORD" || reply == "NO AMOUNT"

fun sendFailed(reply: String?): Boolean =
    reply != null && (reply == "no" || reply.startsWith("error"))

// tabs and line breaks are separators in the message we send
fun oneLine(text: String): String = text.replace(Regex("\\s+"), " ").trim()

/** The POST body: key, then time + app + keywords, then title, then text. */
fun messageBody(key: String, entry: Entry, keywords: List<Keyword>): String {
    val rules = keywords.filter { it.app == entry.app }.flatMap { listOf(it.words, it.type) }
    val info = (listOf(entry.time.toString(), entry.app) + rules).joinToString("\t") { oneLine(it) }
    return listOf(key, info, entry.title, entry.text).joinToString("\n")
}

/** Makes a keyword from a message: the title and the words around the amount. */
fun suggestWords(title: String, text: String): String {
    val number = Regex("""\d[\d,]*\.\d{2}(?!\d)""").find(text)
        ?: Regex("""\d[\d,]*""").find(text)
        ?: return oneLine(title)
    val space = Regex("\\s+")
    val before = text.substring(0, number.range.first).split(space).takeLast(2).joinToString(" ")
    val after = text.substring(number.range.last + 1).split(space).take(2).joinToString(" ")
    return oneLine("$title * $before{amount}$after")
}

@Composable
fun KeywordDialog(
    initial: Keyword,
    appNames: List<String>,
    onSave: (Keyword) -> Unit,
    onDismiss: () -> Unit
) {
    var app by remember { mutableStateOf(initial.app) }
    var words by remember { mutableStateOf(initial.words) }
    var type by remember { mutableStateOf(initial.type) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keyword") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChoiceChips(appNames.associateWith { it }, app, onSelect = { app = it })
                OutlinedTextField(
                    value = words,
                    onValueChange = { words = it },
                    label = { Text("Words in the message") },
                    supportingText = {
                        Text("{amount} = the number, * = any text")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                ChoiceChips(
                    mapOf(INCOME to "Money in", EXPENSE to "Money out"),
                    type,
                    onSelect = { type = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(Keyword(app, oneLine(words), type)) },
                enabled = app.isNotBlank() && words.isNotBlank() && type.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ChoiceChips(
    choices: Map<String, String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) }
            )
        }
    }
}
