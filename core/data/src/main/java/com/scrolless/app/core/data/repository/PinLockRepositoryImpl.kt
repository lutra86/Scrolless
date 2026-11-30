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
package com.scrolless.app.core.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.scrolless.app.core.repository.PinLockRepository
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

private const val PREFS_NAME = "pin_lock_prefs"
private const val KEY_SALT = "pin_salt"
private const val KEY_HASH = "pin_hash"

/**
 * Stores the PIN as a salted SHA-256 hash in its own [SharedPreferences] file, never in plaintext
 * and never in the main [com.scrolless.app.core.data.database.ScrollessDatabase].
 */
class PinLockRepositoryImpl @Inject constructor(context: Context) : PinLockRepository {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isPinSet = MutableStateFlow(prefs.contains(KEY_HASH))

    override fun isPinSet() = _isPinSet.asStateFlow()

    override suspend fun setPin(pin: String) = withContext(Dispatchers.IO) {
        // Only the first PIN sticks: once one is set, nobody with access to the app alone can
        // silently replace it with one only they know.
        if (prefs.contains(KEY_HASH)) return@withContext

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit {
            putString(KEY_SALT, salt.toHexString())
            putString(KEY_HASH, hash(pin, salt))
        }
        _isPinSet.value = true
    }

    override suspend fun verifyPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        val storedHash = prefs.getString(KEY_HASH, null) ?: return@withContext false
        val salt = prefs.getString(KEY_SALT, null)?.hexToByteArray() ?: return@withContext false
        hash(pin, salt) == storedHash
    }

    private fun hash(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(pin.toByteArray(Charsets.UTF_8)).toHexString()
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToByteArray(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
