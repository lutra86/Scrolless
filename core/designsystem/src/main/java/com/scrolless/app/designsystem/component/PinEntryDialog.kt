/*
 * Copyright (C) 2026 Scrolless
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.scrolless.app.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

private const val MIN_PIN_LENGTH = 4
private const val MAX_PIN_LENGTH = 8

/** Which flow [PinEntryDialog] is running. */
enum class PinEntryMode {

    /** No PIN exists yet: the person completing this dialog becomes the holder. */
    Create,

    /** A PIN already exists: it must be entered correctly to proceed. */
    Enter,
}

/**
 * Blocks a gated action (turning off Block All, switching modes, raising the Daily Limit,
 * starting a Pause, or changing Pause duration) until a correct PIN is entered.
 *
 * In [PinEntryMode.Create] the person must enter the same PIN twice before [onSubmit] is called,
 * so a typo at setup time can't lock the PIN to a value nobody actually knows. There is no
 * "forgot PIN" option by design.
 */
@Composable
fun PinEntryDialog(mode: PinEntryMode, isError: Boolean, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var firstEntry by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }

    LaunchedEffect(isError) {
        if (isError) pin = ""
    }

    val isConfirmStep = mode == PinEntryMode.Create && firstEntry != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    isConfirmStep -> "Confirm PIN"
                    mode == PinEntryMode.Create -> "Set a PIN"
                    else -> "Enter PIN"
                },
            )
        },
        text = {
            Column {
                Text(
                    text = when {
                        isConfirmStep -> "Enter the same PIN again to confirm it."

                        mode == PinEntryMode.Create ->
                            "This PIN will be required to turn off blocking, switch modes, raise the daily " +
                                "limit, or use Pause. Whoever enters it now holds it - there is no way to reset it later."

                        else -> "Enter the PIN to make this change."
                    },
                )
                if (mismatch) {
                    Text(
                        text = "PINs didn't match. Start again.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (isError && mode == PinEntryMode.Enter) {
                    Text(
                        text = "Wrong PIN.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { newValue ->
                        if (newValue.length <= MAX_PIN_LENGTH && newValue.all(Char::isDigit)) pin = newValue
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = pin.length >= MIN_PIN_LENGTH,
                onClick = {
                    when {
                        mode == PinEntryMode.Enter -> onSubmit(pin)

                        firstEntry == null -> {
                            firstEntry = pin
                            pin = ""
                            mismatch = false
                        }

                        firstEntry == pin -> onSubmit(pin)

                        else -> {
                            firstEntry = null
                            pin = ""
                            mismatch = true
                        }
                    }
                },
            ) {
                Text(text = if (isConfirmStep) "Confirm" else "Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}
