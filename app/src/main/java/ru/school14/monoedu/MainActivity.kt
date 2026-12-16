package ru.school14.monoedu

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        webView.webViewClient = WebViewClient()
        webView.setBackgroundColor(0xFF050505.toInt())

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true

        webView.addJavascriptInterface(MonoBridge(), "AndroidBridge")

        val effect = intent?.getStringExtra("effect") ?: "auto"
        webView.loadUrl("file:///android_asset/index.html?effect=$effect")

        refreshWidgetNow()
        scheduleAllClubReminders()
    }

    override fun onResume() {
        super.onResume()
        refreshWidgetNow()
    }

    private fun refreshWidgetNow() {
        val mgr = AppWidgetManager.getInstance(this)
        val ids = mgr.getAppWidgetIds(ComponentName(this, ScheduleWidgetProvider::class.java))
        for (id in ids) {
            ScheduleWidgetProvider.updateAppWidget(this, mgr, id)
        }
        ScheduleWidgetProvider.scheduleNextBellTick(this)
    }

    private fun scheduleAllClubReminders() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val days = listOf(
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY
        )

        for (day in days) {
            for (club in ScheduleRepository.getClubsForDay(day)) {
                val reminderMin = club.startMin - 60
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_WEEK, day)
                    set(Calendar.HOUR_OF_DAY, reminderMin / 60)
                    set(Calendar.MINUTE, reminderMin % 60)
                    set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.WEEK_OF_YEAR, 1)
                    }
                }

                val intent = Intent(this, ReminderReceiver::class.java).apply {
                    putExtra("club_title", club.title)
                    putExtra("club_time", club.startFormatted())
                }

                val reqCode = day * 1000 + club.startMin
                val pi = PendingIntent.getBroadcast(
                    this,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                alarmManager.setRepeating(
                    AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis,
                    AlarmManager.INTERVAL_DAY * 7,
                    pi
                )
            }
        }
    }

    inner class MonoBridge {
        @JavascriptInterface
        fun setTheme(theme: String) {
            getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString("app_theme", theme)
                .apply()
            runOnUiThread { refreshWidgetNow() }
        }

        @JavascriptInterface
        fun getTheme(): String {
            return getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
                .getString("app_theme", "dark") ?: "dark"
        }

        @JavascriptInterface
        fun saveSmsPhone(phone: String) {
            getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString("sms_phone", phone.trim())
                .apply()
        }

        @JavascriptInterface
        fun getSmsPhone(): String {
            return getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
                .getString("sms_phone", "") ?: ""
        }

        @JavascriptInterface
        fun refreshWidget() {
            runOnUiThread { refreshWidgetNow() }
        }

        @JavascriptInterface
        fun sendTestSms(phone: String) {
            sendTestSms(phone, "Школа №14 (7 А): тестовое SMS-напоминание работает!")
        }

        @JavascriptInterface
        fun sendTestSms(phone: String, text: String) {
            val cleanPhone = phone.trim()
            if (cleanPhone.isEmpty()) return

            saveSmsPhone(cleanPhone)

            if (ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.SEND_SMS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this@MainActivity,
                    arrayOf(Manifest.permission.SEND_SMS),
                    102
                )
                return
            }

            try {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                smsManager?.sendTextMessage(cleanPhone, null, text, null, null)
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "Тестовое SMS отправлено на $cleanPhone",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "Ошибка отправки SMS: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
