package com.tx4m.lyricsstatusmobile

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray

class MusicNotificationListener : NotificationListenerService() {
    companion object {
        const val PREFS = "lyrics_status_prefs"
        const val KEY_ENABLED = "enabled"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_LYRICS = "lyrics"
        private val MUSIC_PACKAGES = setOf("com.spotify.music", "com.google.android.apps.youtube.music")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in MUSIC_PACKAGES) return
        val p = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (!p.getBoolean(KEY_ENABLED, false)) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val artist = extras.getCharSequence("android.text")?.toString()?.trim().orEmpty()
        if (title.isBlank() || title.equals("YouTube Music", true)) return
        p.edit().putString(KEY_TITLE, title).putString(KEY_ARTIST, artist)
            .putString(KEY_LYRICS, "Đang tìm lời bài hát…").apply()
        Thread {
            val result = findLyrics(title, artist)
            p.edit().putString(KEY_LYRICS, result ?: "Chưa tìm thấy lời bài hát phù hợp.").apply()
        }.start()
    }

    private fun findLyrics(title: String, artist: String): String? {
        return try {
            val q = URLEncoder.encode("$title $artist", "UTF-8")
            val c = URL("https://lrclib.net/api/search?q=$q").openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "LyricsStatusMobile/0.1")
            val json = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()
            val arr = JSONArray(json)
            if (arr.length() == 0) null else {
                var chosen = arr.getJSONObject(0)
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    if (item.optString("trackName").equals(title, true)) { chosen = item; break }
                }
                val synced = chosen.optString("syncedLyrics")
                val plain = chosen.optString("plainLyrics")
                when {
                    synced.isNotBlank() && synced != "null" -> synced
                    plain.isNotBlank() && plain != "null" -> plain
                    else -> null
                }
            }
        } catch (_: Exception) { null }
    }
}
