package com.example.firebase

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * Privacy-safe, zero-permission device fingerprint manager used to recognize the owner's
 * bound device in the client UI.
 *
 * Security model:
 * - Hashes Settings.Secure.ANDROID_ID with the app package name via SHA-256 (never stores raw ID).
 * - Local binding is strictly a client-side convenience marker ("this is my bound phone").
 * - All privileged multiplayer admin writes remain enforced server-side by Firestore rules
 *   checking the verified admin Google account or the read-only `/admins/{uid}` allowlist.
 */
object AdminDeviceManager {
    private const val PREFS_NAME = "supersnake_admin_device_v1"
    private const val KEY_BOUND_HASH = "bound_device_hash"

    /** Computes lowercase 64-char SHA-256 hex digest matching `scripts/bind_admin_device.sh`. */
    @SuppressLint("HardwareIds")
    fun currentDeviceHash(context: Context): String {
        val rawId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "unknown-device" }
        return computeSaltedHash(context.packageName, rawId)
    }

    /** Deterministic SHA-256(packageName + ":" + androidId) for cross-checking with CLI script. */
    fun computeSaltedHash(packageName: String, androidId: String): String {
        val input = "$packageName:${androidId.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val v = byte.toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
    }

    fun shortFingerprint(hash: String): String {
        if (hash.length < 10) return hash.uppercase()
        return "${hash.take(4).uppercase()}…${hash.takeLast(4).uppercase()}"
    }

    fun savedBoundHash(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BOUND_HASH, "")
            .orEmpty()

    fun isCurrentDeviceBound(context: Context, remoteBoundHash: String = ""): Boolean {
        val current = currentDeviceHash(context)
        val local = savedBoundHash(context)
        return (local.isNotEmpty() && local == current) ||
            (remoteBoundHash.isNotEmpty() && remoteBoundHash == current)
    }

    fun bindCurrentDeviceLocally(context: Context): String {
        val hash = currentDeviceHash(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BOUND_HASH, hash)
            .apply()
        return hash
    }

    fun unbindLocally(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_BOUND_HASH)
            .apply()
    }

    private const val HEX_CHARS = "0123456789abcdef"
}
