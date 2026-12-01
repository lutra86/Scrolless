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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Which phase [DelayGateDialog] is showing for a gated action. */
sealed interface DelayGateState {

    /** The cooldown is still running; [remainingMillis] counts down to zero. */
    data class Waiting(val remainingMillis: Long) : DelayGateState

    /** The cooldown finished: the person must still say yes before the action runs. */
    data object Confirming : DelayGateState
}

/**
 * Blocks a gated action (turning off Block All, switching modes, raising the Daily Limit,
 * starting a Pause, or changing Pause duration) behind a cooldown instead of a PIN: a short
 * wait gives the person a chance to change their mind on impulse, and a final yes/no once the
 * wait is over makes sure it's still what they want.
 */
@Composable
fun DelayGateDialog(state: DelayGateState, actionLabel: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(text = if (state is DelayGateState.Confirming) "Are you sure?" else "Hold on")
        },
        text = {
            Column {
                when (state) {
                    is DelayGateState.Waiting -> {
                        Text(text = "You'll be able to $actionLabel once this wait is over.")
                        Text(
                            text = state.remainingMillis.toCountdownText(),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }

                    DelayGateState.Confirming -> {
                        Text(text = "Do you still want to $actionLabel?")
                    }
                }
            }
        },
        confirmButton = {
            if (state is DelayGateState.Confirming) {
                TextButton(onClick = onConfirm) {
                    Text(text = "Yes")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(text = if (state is DelayGateState.Confirming) "No" else "Cancel")
            }
        },
    )
}

private fun Long.toCountdownText(): String {
    val totalSeconds = (this / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
