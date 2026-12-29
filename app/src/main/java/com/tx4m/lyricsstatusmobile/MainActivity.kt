package com.tx4m.lyricsstatusmobile

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var track: TextView
    private lateinit var lyrics: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(24, 36, 24, 24)
        }
        val title = TextView(this).apply { text = "Lyrics Status Mobile"; textSize = 26f }
        status = TextView(this).apply { textSize = 16f; setPadding(0, 20, 0, 20) }
        track = TextView(this).apply { textSize = 18f; setPadding(0, 12, 0, 12) }
        lyrics = TextView(this).apply { textSize = 15f; setPadding(0, 12, 0, 20) }
        val permission = Button(this).apply {
            text = "Cấp quyền đọc thông báo nhạc"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        val toggle = Button(this).apply {
            text = "BẬT / TẮT Lyrics Status"
            setOnClickListener {
                val p = getSharedPreferences(MusicNotificationListener.PREFS, MODE_PRIVATE)
                p.edit().putBoolean(MusicNotificationListener.KEY_ENABLED,
                    !p.getBoolean(MusicNotificationListener.KEY_ENABLED, false)).apply()
                refresh()
            }
        }
        val refreshButton = Button(this).apply { text = "Làm mới"; setOnClickListener { refresh() } }
        listOf(title, status, permission, toggle, refreshButton, track, lyrics).forEach {
            root.addView(it, if (it is Button) LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }
            else LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        setContentView(root)
        refresh()
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refresh() }

    private fun refresh() {
        val p = getSharedPreferences(MusicNotificationListener.PREFS, MODE_PRIVATE)
        status.text = "Trạng thái: " + if (p.getBoolean(MusicNotificationListener.KEY_ENABLED, false)) "ĐANG BẬT" else "ĐANG TẮT"
        track.text = "Bài hát: " + (p.getString(MusicNotificationListener.KEY_TITLE, "Chưa phát hiện bài hát") ?: "") +
            "\nNghệ sĩ: " + (p.getString(MusicNotificationListener.KEY_ARTIST, "") ?: "")
        val text = p.getString(MusicNotificationListener.KEY_LYRICS, "") ?: ""
        lyrics.text = text.ifBlank { "Lời bài hát sẽ hiện ở đây khi tìm thấy trên LRCLIB." }
    }
}
