package com.example.jarvis.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast

data class DeviceActionResult(
    val success: Boolean,
    val message: String
)

object DeviceActions {

    private val SUPPORTED_SITES = mapOf(
        "youtube" to "https://www.youtube.com",
        "google" to "https://www.google.com",
        "instagram" to "https://www.instagram.com",
        "gmail" to "https://mail.google.com",
        "mail" to "https://mail.google.com",
        "maps" to "https://maps.google.com",
        "google maps" to "https://maps.google.com",
        "github" to "https://github.com",
        "wikipedia" to "https://www.wikipedia.org",
        "wiki" to "https://www.wikipedia.org",
        "news" to "https://news.google.com",
        "x" to "https://x.com",
        "twitter" to "https://x.com",
        "linkedin" to "https://www.linkedin.com",
        "spotify" to "https://open.spotify.com",
        "whatsapp" to "https://web.whatsapp.com"
    )

    private val KNOWN_PACKAGES = mapOf(
        "chrome" to listOf("com.android.chrome"),
        "youtube" to listOf("com.google.android.youtube"),
        "maps" to listOf("com.google.android.apps.maps"),
        "google maps" to listOf("com.google.android.apps.maps"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "instagram" to listOf("com.instagram.android"),
        "gmail" to listOf("com.google.android.gm"),
        "telegram" to listOf("org.telegram.messenger"),
        "spotify" to listOf("com.spotify.music"),
        "calculator" to listOf("com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator"),
        "clock" to listOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage"),
        "gallery" to listOf("com.google.android.apps.photos", "com.sec.android.gallery3d", "com.android.gallery3d"),
        "photos" to listOf("com.google.android.apps.photos"),
        "play store" to listOf("com.android.vending"),
        "files" to listOf("com.google.android.apps.nbu.files", "com.android.documentsui")
    )

    fun resolveWebsiteUrl(raw: String): String {
        val cleaned = raw.trim().lowercase()
        SUPPORTED_SITES[cleaned]?.let { return it }
        for ((key, url) in SUPPORTED_SITES) {
            if (cleaned.contains(key)) return url
        }
        return when {
            cleaned.startsWith("https://") || cleaned.startsWith("http://") -> raw.trim()
            cleaned.contains(".") && !cleaned.contains(" ") -> "https://${raw.trim()}"
            else -> "https://www.google.com/search?q=${Uri.encode(raw.trim())}"
        }
    }

    fun openWebsite(context: Context, siteOrUrl: String): Boolean {
        val url = resolveWebsiteUrl(siteOrUrl)
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "No browser app available to open $url", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun openApp(context: Context, rawName: String): DeviceActionResult {
        val key = rawName.trim().lowercase()
        if (key.isBlank()) {
            return DeviceActionResult(false, "App name missing.")
        }

        // System settings actions
        when {
            key == "settings" || key.contains("device setting") ->
                return openSettings(context, Settings.ACTION_SETTINGS, "Settings")
            key.contains("wifi") || key.contains("wi-fi") ->
                return openSettings(context, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
            key.contains("bluetooth") ->
                return openSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            key.contains("camera") ->
                return openCamera(context)
            key.contains("phone") || key.contains("dialer") ->
                return openDialer(context, "")
            key.contains("notification") ->
                return openNotificationAccessSettings(context)
            key.contains("alarm") || key.contains("clock") ->
                return launchPackageOrFallback(
                    context = context,
                    label = "Clock",
                    packages = KNOWN_PACKAGES["clock"].orEmpty(),
                    fallbackAction = {
                        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        DeviceActionResult(true, "Opened Alarms")
                    }
                )
            key.contains("chrome") ->
                return launchPackageOrFallback(
                    context = context,
                    label = "Chrome",
                    packages = KNOWN_PACKAGES["chrome"].orEmpty(),
                    fallbackAction = {
                        val ok = openWebsite(context, "https://www.google.com")
                        if (ok) DeviceActionResult(true, "Chrome not found; opened default browser")
                        else DeviceActionResult(false, "Neither Chrome nor a browser app is available.")
                    }
                )
            key.contains("youtube") ->
                return launchPackageOrFallback(
                    context = context,
                    label = "YouTube",
                    packages = KNOWN_PACKAGES["youtube"].orEmpty(),
                    fallbackAction = {
                        val ok = openWebsite(context, "https://www.youtube.com")
                        if (ok) DeviceActionResult(true, "Opened YouTube in browser")
                        else DeviceActionResult(false, "Could not open YouTube.")
                    }
                )
            key.contains("map") ->
                return launchPackageOrFallback(
                    context = context,
                    label = "Maps",
                    packages = KNOWN_PACKAGES["maps"].orEmpty(),
                    fallbackAction = {
                        try {
                            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(geoIntent)
                            DeviceActionResult(true, "Opened Maps")
                        } catch (_: Exception) {
                            val ok = openWebsite(context, "https://maps.google.com")
                            if (ok) DeviceActionResult(true, "Opened Maps in browser")
                            else DeviceActionResult(false, "Could not open Maps.")
                        }
                    }
                )
        }

        // Known installed packages
        val match = KNOWN_PACKAGES.entries.firstOrNull { (k, _) -> key.contains(k) }
        if (match != null) {
            return launchPackageOrFallback(
                context = context,
                label = match.key.replaceFirstChar { it.uppercase() },
                packages = match.value,
                fallbackAction = {
                    if (SUPPORTED_SITES.containsKey(match.key)) {
                        val ok = openWebsite(context, match.key)
                        if (ok) DeviceActionResult(true, "${match.key.replaceFirstChar { it.uppercase() }} app not installed; opened web version")
                        else DeviceActionResult(false, "${match.key.replaceFirstChar { it.uppercase() }} is not installed.")
                    } else {
                        DeviceActionResult(false, "${match.key.replaceFirstChar { it.uppercase() }} app is not installed on this device.")
                    }
                }
            )
        }

        // Direct package name attempt
        if (key.contains(".")) {
            val launch = context.packageManager.getLaunchIntentForPackage(rawName.trim())
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    context.startActivity(launch)
                    DeviceActionResult(true, "Opened $rawName")
                } catch (_: Exception) {
                    DeviceActionResult(false, "Unable to launch $rawName")
                }
            }
        }

        return DeviceActionResult(
            false,
            "App '$rawName' is not installed or unavailable via standard Android intents."
        )
    }

    private fun launchPackageOrFallback(
        context: Context,
        label: String,
        packages: List<String>,
        fallbackAction: () -> DeviceActionResult
    ): DeviceActionResult {
        val pm = context.packageManager
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    context.startActivity(launchIntent)
                    DeviceActionResult(true, "Opened $label")
                } catch (_: Exception) {
                    continue
                }
            }
        }
        return try {
            fallbackAction()
        } catch (_: Exception) {
            DeviceActionResult(false, "Could not open $label on this device.")
        }
    }

    fun openSettings(
        context: Context,
        action: String = Settings.ACTION_SETTINGS,
        label: String = "Settings"
    ): DeviceActionResult {
        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceActionResult(true, "Opened $label")
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                DeviceActionResult(true, "Opened Settings")
            } catch (_: Exception) {
                DeviceActionResult(false, "Could not open device Settings.")
            }
        }
    }

    fun openCamera(context: Context): DeviceActionResult {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceActionResult(true, "Opened Camera")
        } catch (_: Exception) {
            try {
                val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                DeviceActionResult(true, "Opened Camera")
            } catch (_: Exception) {
                DeviceActionResult(false, "No Camera app available on this device.")
            }
        }
    }

    fun openNotificationAccessSettings(context: Context): DeviceActionResult {
        return openSettings(
            context = context,
            action = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
            label = "Notification Access Settings"
        )
    }

    /**
     * Opens the system Dialer with the confirmed phone number (zero-permission, Play-Policy safe).
     * Never places a call silently without user confirmation.
     */
    fun openDialer(context: Context, phoneNumber: String): DeviceActionResult {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        return try {
            val uri = if (sanitized.isNotBlank()) Uri.parse("tel:$sanitized") else Uri.parse("tel:")
            val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (sanitized.isNotBlank()) {
                DeviceActionResult(true, "Dialer opened for $sanitized")
            } else {
                DeviceActionResult(true, "Opened Phone Dialer")
            }
        } catch (_: Exception) {
            DeviceActionResult(false, "No Phone/Dialer app available on this device.")
        }
    }

    fun setSystemAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        label: String
    ): DeviceActionResult {
        if (hour !in 0..23 || minute !in 0..59) {
            return DeviceActionResult(false, "Invalid alarm time ($hour:$minute).")
        }
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val hh = hour.toString().padStart(2, '0')
            val mm = minute.toString().padStart(2, '0')
            DeviceActionResult(true, "Alarm opened for $hh:$mm")
        } catch (_: Exception) {
            DeviceActionResult(false, "No Clock/Alarm app available on this device.")
        }
    }

    fun setSystemTimer(
        context: Context,
        seconds: Int,
        label: String
    ): DeviceActionResult {
        if (seconds <= 0) return DeviceActionResult(false, "Timer duration must be positive.")
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceActionResult(true, "Timer opened for ${seconds / 60} min")
        } catch (_: Exception) {
            DeviceActionResult(false, "No Clock/Timer app available on this device.")
        }
    }

    fun composeEmail(
        context: Context,
        recipient: String,
        subject: String,
        body: String
    ): Boolean {
        return try {
            val uri = Uri.parse("mailto:${Uri.encode(recipient.trim())}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            shareText(context, "$subject\n\n$body", "Send Email")
            false
        }
    }

    fun composeMessage(context: Context, recipient: String, body: String): Boolean {
        return try {
            val uri = Uri.parse("smsto:${Uri.encode(recipient.trim())}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            shareText(context, body, "Share Message")
            false
        }
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "Share with") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
    }
}
