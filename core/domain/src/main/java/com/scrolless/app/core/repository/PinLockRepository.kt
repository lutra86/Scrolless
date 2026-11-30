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
package com.scrolless.app.core.repository

import kotlinx.coroutines.flow.Flow

/**
 * Gates turning blocking off, switching modes, raising the daily limit, starting a Pause, and
 * changing how long Pause lasts. The PIN is set by whoever completes the first prompt; there is
 * intentionally no reset path, since a recoverable PIN would let the device owner undo the lock
 * on their own.
 */
interface PinLockRepository {

    /** Whether a PIN has ever been set on this device. */
    fun isPinSet(): Flow<Boolean>

    /** Sets the PIN for the first time. Has no effect once a PIN already exists. */
    suspend fun setPin(pin: String)

    /** True if [pin] matches the stored PIN. False (never throws) when no PIN is set yet. */
    suspend fun verifyPin(pin: String): Boolean
}
