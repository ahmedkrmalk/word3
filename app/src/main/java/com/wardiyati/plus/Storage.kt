package com.wardiyati.plus

import android.os.Build
import android.os.Environment
import java.io.File

/**
 * Files on the phone storage. They survive "clear app data" and reinstalling.
 *  - WardiyatiPlus/activation.txt   : activation code
 *  - WardiyatiPlus/settings.json    : app settings
 *  - Download/.wardiyati_activation : hidden backup of the activation code
 */
object Storage {
    private const val FOLDER = "WardiyatiPlus"
    private const val ACT_NAME = "activation.txt"
    private const val SETTINGS_NAME = "settings.json"
    private const val HIDDEN_ACT = ".wardiyati_activation"

    fun folder(): File = File(Environment.getExternalStorageDirectory(), FOLDER)
    fun activationFile(): File = File(folder(), ACT_NAME)
    fun settingsFile(): File = File(folder(), SETTINGS_NAME)
    fun hiddenActivationFile(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), HIDDEN_ACT)

    /** Android 11+ needs "all files" access; older versions use the normal storage permission. */
    fun hasAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true

    fun readText(f: File): String = try {
        if (f.exists()) f.readText().trim() else ""
    } catch (e: Exception) {
        ""
    }

    fun writeText(f: File, text: String): Boolean = try {
        f.parentFile?.mkdirs()
        f.writeText(text)
        true
    } catch (e: Exception) {
        false
    }
}
