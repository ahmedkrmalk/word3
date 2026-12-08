package com.wardiyati.plus

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * Activation code storage: WardiyatiPlus/activation.txt and the hidden Download/.wardiyati_activation.
 * Device ID = hash of ANDROID_ID (stays the same after clearing app data and reboot).
 */
object ActStore {

    fun deviceId(ctx: Context): String {
        val raw = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "none"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    /** The first stored code (activation.txt first, then the hidden backup). */
    fun get(): String {
        val main = Storage.readText(Storage.activationFile())
        if (main.isNotEmpty()) return main
        return Storage.readText(Storage.hiddenActivationFile())
    }

    /** Every stored code, so the page can check each one. */
    fun candidates(): List<String> =
        listOf(Storage.readText(Storage.activationFile()), Storage.readText(Storage.hiddenActivationFile()))
            .filter { it.isNotEmpty() }

    /** Writes the code to both files. */
    fun set(value: String): Boolean {
        val a = Storage.writeText(Storage.activationFile(), value)
        val b = Storage.writeText(Storage.hiddenActivationFile(), value)
        return a || b
    }
}
