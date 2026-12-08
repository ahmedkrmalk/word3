package com.wardiyati.plus

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

class MainActivity : ComponentActivity() {

    companion object {
        @Volatile var foreground = false
        @Volatile var lastScheduleOk = false
        private const val PREFS = "wardiyati_native"
        private const val START_URL = "https://appassets.androidplatform.net/assets/index.html"
    }

    private lateinit var web: WebView
    private lateinit var loader: WebViewAssetLoader

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { afterFirstPermission() }

    private val legacyStorage =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { pushStatus() }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notify.ensureChannels(this)

        loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                request?.url?.let { loader.shouldInterceptRequest(it) }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (isOutside(url)) {
                    openOutside(url)
                    return true
                }
                return false
            }
        }
        web.addJavascriptInterface(Bridge(this), "WardiyatiNative")
        setContentView(web)
        web.loadUrl(START_URL)

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("permissions_asked", false)) {
            prefs.edit().putBoolean("permissions_asked", true).apply()
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                afterFirstPermission()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        pushStatus()
    }

    override fun onPause() {
        foreground = false
        super.onPause()
    }

    /** First run: storage access, then exact alarms, then battery. One step at a time. */
    private fun afterFirstPermission() {
        if (!Storage.hasAccess()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).setData(Uri.parse("package:$packageName")))
            pushStatus()
            return
        }
        if (Build.VERSION.SDK_INT < 30 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            legacyStorage.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
            return
        }
        if (!canExactAlarms()) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:$packageName")))
        } else if (!isBatteryExempt()) {
            openBatterySettings()
        }
        pushStatus()
    }

    fun canExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    fun isBatteryExempt(): Boolean =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun openBatterySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun isOutside(url: String): Boolean =
        url.startsWith("https://wa.me/") || url.startsWith("https://api.whatsapp.com/") ||
            url.startsWith("whatsapp:") || url.startsWith("tel:") || url.startsWith("mailto:")

    /** Opens a link in the matching outside app (WhatsApp for wa.me), never inside the WebView. */
    fun openOutside(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
        }
    }

    /** Called by the "إصلاح الآن" button in the web page. */
    fun openSettingsFor() {
        when {
            !Storage.hasAccess() -> startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).setData(Uri.parse("package:$packageName"))
            )
            !canExactAlarms() -> startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:$packageName"))
            )
            !isBatteryExempt() -> openBatterySettings()
            else -> startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$packageName"))
            )
        }
    }

    /** Sends permission state to the web page (window.onNativeStatus). */
    fun pushStatus() {
        val notifOk = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val json = JSONObject()
            .put("notifications", notifOk)
            .put("storage", Storage.hasAccess())
            .put("exactAlarms", canExactAlarms())
            .put("batteryExempt", isBatteryExempt())
            .put("scheduleReady", lastScheduleOk)
            .toString()
        runOnUiThread {
            web.evaluateJavascript("window.onNativeStatus&&window.onNativeStatus($json);", null)
        }
    }
}
