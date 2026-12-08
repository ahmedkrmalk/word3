package com.wardiyati.plus

import android.webkit.JavascriptInterface
import org.json.JSONArray

/** Methods exposed to the web page as window.WardiyatiNative. */
class Bridge(private val activity: MainActivity) {

    @JavascriptInterface
    fun scheduleEvents(json: String): String =
        if (Scheduler.schedule(activity, json)) "scheduled" else "failed"

    @JavascriptInterface
    fun showNotification(msg: String, mode: String) {
        if (MainActivity.foreground) return // the page already shows its own banner
        Notify.plain(activity, msg)
    }

    @JavascriptInterface
    fun openAlarmSettings() {
        activity.runOnUiThread { activity.openSettingsFor() }
    }

    /** Opens a link in the outside app (WhatsApp for wa.me links), not inside the WebView. */
    @JavascriptInterface
    fun openExternal(url: String) {
        activity.runOnUiThread { activity.openOutside(url) }
    }

    @JavascriptInterface
    fun onAppReady() {
        activity.pushStatus()
    }

    @JavascriptInterface
    fun getDeviceId(): String = ActStore.deviceId(activity)

    @JavascriptInterface
    fun getAct(): String = ActStore.get()

    /** All stored codes as a JSON array; the page verifies them. */
    @JavascriptInterface
    fun readActivationCandidates(): String = JSONArray(ActStore.candidates()).toString()

    @JavascriptInterface
    fun saveAct(value: String) {
        ActStore.set(value)
    }

    /** Settings snapshot (JSON) kept in WardiyatiPlus/settings.json. */
    @JavascriptInterface
    fun loadSettings(): String = Storage.readText(Storage.settingsFile())

    @JavascriptInterface
    fun saveSettings(json: String) {
        Storage.writeText(Storage.settingsFile(), json)
    }

    @JavascriptInterface
    fun stopAlarms() {
        AlarmService.stopNow(activity)
    }
}
