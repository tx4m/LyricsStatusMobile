package com.tx4m.lyricsstatusmobile

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView
    private lateinit var permissionStatus: TextView
    private lateinit var track: TextView
    private lateinit var lyrics: TextView
    private lateinit var currentLine: TextView
    private lateinit var toggleButton: Button

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in setOf(
                MusicNotificationListener.KEY_ENABLED,
                MusicNotificationListener.KEY_TITLE,
                MusicNotificationListener.KEY_ARTIST,
                MusicNotificationListener.KEY_LYRICS,
                MusicNotificationListener.KEY_CURRENT_LINE
            )
        ) {
            runOnUiThread { if (::status.isInitialized) refreshUi() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(MusicNotificationListener.PREFS, MODE_PRIVATE)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
        if (::status.isInitialized) refreshUi()
    }

    override fun onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        super.onPause()
    }

    private fun buildUi() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(20), dp(28), dp(20), dp(24))
        }
        val heading = TextView(this).apply {
            text = "Lyrics Status Mobile"
            textSize = 25f
        }
        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(16), 0, dp(8))
        }
        permissionStatus = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(4), 0, dp(12))
        }
        track = TextView(this).apply {
            textSize = 18f
            setPadding(0, dp(16), 0, dp(12))
        }
        currentLine = TextView(this).apply {
            textSize = 21f
            setPadding(0, dp(16), 0, dp(8))
            text = "Lời đang phát sẽ xuất hiện tại đây."
        }
        lyrics = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(8), 0, dp(24))
        }
        val permissionButton = Button(this).apply {
            text = "MỞ CÀI ĐẶT QUYỀN THÔNG BÁO"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        toggleButton = Button(this).apply {
            setOnClickListener {
                val enabling = !prefs.getBoolean(MusicNotificationListener.KEY_ENABLED, false)
                val edit = prefs.edit().putBoolean(MusicNotificationListener.KEY_ENABLED, enabling)
                if (!enabling) {
                    edit.putString(MusicNotificationListener.KEY_TITLE, "")
                        .putString(MusicNotificationListener.KEY_ARTIST, "")
                        .putString(MusicNotificationListener.KEY_LYRICS, "")
                }
                edit.apply()
                refreshUi()
            }
        }
        val refreshButton = Button(this).apply {
            text = "LÀM MỚI HIỂN THỊ"
            setOnClickListener { refreshUi() }
        }
        listOf(heading, status, permissionStatus, permissionButton, toggleButton, refreshButton, track, currentLine, lyrics)
            .forEach { view ->
                val params = if (view is Button) {
                    LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                } else {
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                content.addView(view, params)
            }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        })
        refreshUi()
    }

    private fun refreshUi() {
        val enabled = prefs.getBoolean(MusicNotificationListener.KEY_ENABLED, false)
        val hasAccess = hasNotificationAccess()
        status.text = "Lyrics Status: " + if (enabled) "ĐANG BẬT" else "ĐANG TẮT"
        permissionStatus.text = if (hasAccess) {
            "Quyền đọc thông báo: ĐÃ CẤP"
        } else {
            "Quyền đọc thông báo: CHƯA CẤP — hãy nhấn nút bên dưới."
        }
        toggleButton.text = if (enabled) "TẮT LYRICS STATUS" else "BẬT LYRICS STATUS"

        val title = prefs.getString(MusicNotificationListener.KEY_TITLE, "").orEmpty()
        val artist = prefs.getString(MusicNotificationListener.KEY_ARTIST, "").orEmpty()
        track.text = if (title.isBlank()) {
            "Chưa phát hiện bài hát. Hãy mở Spotify hoặc YouTube Music và phát một bài."
        } else {
            "Bài hát: $title\nNghệ sĩ: " + artist.ifBlank { "Không rõ" }
        }

        val activeLine = prefs.getString(MusicNotificationListener.KEY_CURRENT_LINE, "").orEmpty()
        currentLine.text = if (activeLine.isBlank()) "Chưa có câu lời đang phát." else "♫  $activeLine"

        val lyricText = prefs.getString(MusicNotificationListener.KEY_LYRICS, "").orEmpty()
        lyrics.text = if (lyricText.isBlank()) {
            "Lời đồng bộ sẽ hiển thị khi tìm được dữ liệu phù hợp."
        } else {
            "LỜI BÀI HÁT\n\n$lyricText"
        }
    }

    private fun hasNotificationAccess(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val expected = ComponentName(this, MusicNotificationListener::class.java).flattenToString()
        return enabledListeners.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
