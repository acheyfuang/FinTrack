package com.arnonnut.fintrack

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val steps = listOf(
    "Tap Share script and send it to your computer.",
    "In your Google Sheet, open Extensions > Apps Script. Replace what's there with the script and save.",
    "Pick setup in the menu next to Run and press Run. Google will say the app isn't verified, since it's " +
        "your own script. Choose Advanced > Go to project and allow it.",
    "Copy the KEY from the Execution log.",
    "Deploy > New deployment > Web app. Execute as: Me. Who has access: Anyone.",
    "Paste the web app URL and the KEY into Settings and save.",
    "Open the URL in a browser to check it. It should say: FinTrack script 4 is running."
)

@Composable
fun SetupGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect your sheet") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                steps.forEachIndexed { index, step -> Text("${index + 1}. $step") }
                Text(
                    "To update the script later, paste the new one over the old one and save. Then go to " +
                        "Deploy > Manage deployments > pencil > New version > Deploy. The URL stays the same."
                )
            }
        },
        confirmButton = { Button(onClick = { shareScript(context) }) { Text("Share script") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun shareScript(context: Context) {
    val script = context.assets.open("Code.gs").bufferedReader().use { it.readText() }
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "FinTrack script")
        .putExtra(Intent.EXTRA_TEXT, script)
    context.startActivity(Intent.createChooser(send, null))
}
