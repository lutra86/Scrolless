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
package com.scrolless.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrolless.app.core.repository.UserSettingsStore
import com.scrolless.app.designsystem.component.DelayGateState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userSettingsStore: UserSettingsStore,
) : ViewModel() {

    private val _delayGate = MutableStateFlow<DelayGateRequest?>(null)

    /** Non-null while a gated action is on cooldown or waiting for its final yes/no. */
    val delayGateState: StateFlow<DelayGateRequest?> = _delayGate

    private var pendingGatedAction: (() -> Unit)? = null
    private var delayGateJob: Job? = null

    /** Changing how long Pause lasts requires the cooldown, same as starting a Pause does. */
    private fun runGated(actionLabel: String, action: () -> Unit) {
        pendingGatedAction = action
        delayGateJob?.cancel()
        delayGateJob = viewModelScope.launch {
            val deadline = System.currentTimeMillis() + GATE_DELAY_MILLIS
            var remaining = deadline - System.currentTimeMillis()
            while (remaining > 0L) {
                _delayGate.value = DelayGateRequest(actionLabel = actionLabel, state = DelayGateState.Waiting(remaining))
                delay(minOf(remaining, GATE_TICK_MILLIS).milliseconds)
                remaining = deadline - System.currentTimeMillis()
            }
            _delayGate.value = DelayGateRequest(actionLabel = actionLabel, state = DelayGateState.Confirming)
        }
    }

    fun onDelayGateConfirm() {
        val request = _delayGate.value ?: return
        if (request.state !is DelayGateState.Confirming) return
        delayGateJob?.cancel()
        _delayGate.value = null
        pendingGatedAction?.invoke()
        pendingGatedAction = null
    }

    fun onDelayGateCancel() {
        delayGateJob?.cancel()
        pendingGatedAction = null
        _delayGate.value = null
    }

    companion object {
        private val GATE_DELAY_MILLIS = TimeUnit.MINUTES.toMillis(5)
        private const val GATE_TICK_MILLIS = 1_000L
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        userSettingsStore.getPauseDuration(),
        userSettingsStore.getAllowVideosSentByDm(),
        userSettingsStore.getTimerOverlayEnabled(),
        userSettingsStore.getIncludeStories(),
    ) { pauseDurationMillis, allowVideosSentByDm, timerOverlayEnabled, includeStories ->
        SettingsUiState(
            pauseDurationMinutes = (pauseDurationMillis / 60_000L).toInt().coerceIn(1, 60),
            allowVideosSentByDm = allowVideosSentByDm,
            timerOverlayEnabled = timerOverlayEnabled,
            includeStories = includeStories,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(),
        )

    fun onIncludeStoriesChange(enabled: Boolean) {
        viewModelScope.launch {
            userSettingsStore.setIncludeStories(enabled)
        }
    }

    fun onPauseDurationChange(minutes: Int) {
        runGated("change the Pause duration") {
            viewModelScope.launch {
                userSettingsStore.setPauseDuration(minutes * 60_000L)
            }
        }
    }

    fun onAllowVideosSentByDmChange(checked: Boolean) {
        viewModelScope.launch {
            userSettingsStore.setAllowVideosSentByDm(checked)
        }
    }

    fun onTimerOverlayEnabledChange(checked: Boolean) {
        viewModelScope.launch {
            userSettingsStore.setTimerOverlayToggle(checked)
        }
    }
}

/** A gated action is on cooldown, or waiting for its final confirmation once the cooldown ends. */
data class DelayGateRequest(val actionLabel: String, val state: DelayGateState)

data class SettingsUiState(
    val includeStories: Boolean = false,
    val pauseDurationMinutes: Int = 5,
    val allowVideosSentByDm: Boolean = false,
    val timerOverlayEnabled: Boolean = true,
)
