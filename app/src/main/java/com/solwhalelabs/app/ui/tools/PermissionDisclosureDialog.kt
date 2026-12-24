package com.solwhalelabs.app.ui.tools

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.solwhalelabs.app.ui.SolWhaleColors

/** Google Play prominent disclosure shown before requesting Location, Bluetooth, or Nearby Wi-Fi permissions. */
@Composable
fun PermissionDisclosureDialog(
    title: String,
    body: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141519),
        titleContentColor = SolWhaleColors.TextPrimary,
        textContentColor = SolWhaleColors.TextSecondary,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text("Continue", color = SolWhaleColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not now", color = SolWhaleColors.TextSecondary)
            }
        },
    )
}
