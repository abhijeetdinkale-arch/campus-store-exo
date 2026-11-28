package com.campus.exo.feature.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTypography

@Composable
fun HandoffCodeDialog(
    errorMessage: String?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmCode: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm Campus Handoff", style = CampusTypography.cardTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ask the buyer for their 4-digit handoff OTP at the meetup.",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) code = it },
                    label = { Text("4-digit handoff code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = !errorMessage.isNullOrBlank(),
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCode(code) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
            ) {
                Text("Confirm Handoff")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun RatingDialog(
    revieweeName: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String) -> Unit,
) {
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate $revieweeName", style = CampusTypography.cardTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { value ->
                        Icon(
                            imageVector = if (value <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "$value stars",
                            tint = if (value <= stars) CampusColors.primaryPill else CampusColors.textSecondary,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable { stars = value },
                        )
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Review comment (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(stars, comment) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
            ) {
                Text("Submit Rating")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Skip") }
        },
    )
}
