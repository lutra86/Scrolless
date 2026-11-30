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
import com.scrolless.app.core.repository.PinLockRepository
import com.scrolless.app.core.repository.UserSettingsStore
import com.scrolless.app.designsystem.component.PinEntryMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userSettingsStore: UserSettingsStore,
    private val pinLockRepository: PinLockRepository,
) : ViewModel() {

    private val _pinGate = MutableStateFlow<PinGateRequest?>(null)

    /** Non-null while a gated action is waiting on PIN entry (or its first-time creation). */
    val pinGateState: StateFlow<PinGateRequest?> = _pinGate

    private var pendingGatedAction: (() -> Unit)? = null

    /** Changing how long Pause lasts requires the PIN, same as starting a Pause does. */
    private fun runGated(action: () -> Unit) {
        pendingGatedAction = action
        viewModelScope.launch {
            val pinAlreadySet = pinLockRepository.isPinSet().first()
            _pinGate.value = PinGateRequest(mode = if (pinAlreadySet) PinEntryMode.Enter else PinEntryMode.Create)
        }
    }

    fun onPinGateSubmit(pin: String) {
        val request = _pinGate.value ?: return
        viewModelScope.launch {
            val approved = if (request.mode == PinEntryMode.Create) {
                pinLockRepository.setPin(pin)
                true
            } else {
                pinLockRepository.verifyPin(pin)
            }
            if (approved) {
                _pinGate.value = null
                pendingGatedAction?.invoke()
                pendingGatedAction = null
            } else {
                _pinGate.value = request.copy(isError = true)
            }
        }
    }

    fun onPinGateDismiss() {
        pendingGatedAction = null
        _pinGate.value = null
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
        runGated {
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

/** A gated action is waiting on PIN entry. [isError] is set after a wrong PIN was entered. */
data class PinGateRequest(val mode: PinEntryMode, val isError: Boolean = false)

data class SettingsUiState(
    val includeStories: Boolean = false,
    val pauseDurationMinutes: Int = 5,
    val allowVideosSentByDm: Boolean = false,
    val timerOverlayEnabled: Boolean = true,
)
