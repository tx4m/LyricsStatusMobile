package com.tx4m.lyricsstatusmobile

import android.content.SharedPreferences
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONArray

class MusicNotificationListener : NotificationListenerService() {
    companion object {
        const val PREFS = "lyrics_status_prefs"
        const val KEY_ENABLED = "enabled"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_LYRICS = "lyrics"
        private const val LRCLIB_SEARCH_URL = "https://lrclib.net/api/search?q="
        private const val CONNECT_TIMEOUT_MS = 7000
        private const val READ_TIMEOUT_MS = 9000
        private val MUSIC_PACKAGES = setOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music"
        )
    }

    private lateinit var prefs: SharedPreferences
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val requestVersion = AtomicLong(0L)
    private val taskLock = Any()
    private var currentTask: Future<*>? = null

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_ENABLED && !prefs.getBoolean(KEY_ENABLED, false)) {
            requestVersion.incrementAndGet()
            synchronized(taskLock) {
                currentTask?.cancel(true)
                currentTask = null
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!prefs.getBoolean(KEY_ENABLED, false)) return
        val latest = activeNotifications
            ?.filter { it.packageName in MUSIC_PACKAGES }
            ?.maxByOrNull { it.postTime }
        if (latest != null) processMusicNotification(latest)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        processMusicNotification(sbn)
    }

    private fun processMusicNotification(sbn: StatusBarNotification) {
        if (sbn.packageName !in MUSIC_PACKAGES) return
        if (!prefs.getBoolean(KEY_ENABLED, false)) return

        val extras: Bundle = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val artist = (
            extras.getCharSequence("android.text")
                ?: extras.getCharSequence("android.subText")
                ?: extras.getCharSequence("android.bigText")
            )?.toString()?.trim().orEmpty()
        if (title.isBlank() || title.equals("YouTube Music", ignoreCase = true)) return

        val oldTitle = prefs.getString(KEY_TITLE, "").orEmpty()
        val oldArtist = prefs.getString(KEY_ARTIST, "").orEmpty()
        val oldLyrics = prefs.getString(KEY_LYRICS, "").orEmpty()
        if (title.equals(oldTitle, true) && artist.equals(oldArtist, true) &&
            oldLyrics.isNotBlank()
        ) return

        prefs.edit()
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putString(KEY_LYRICS, "Đang tìm lời bài hát…")
            .apply()

        val version = requestVersion.incrementAndGet()
        synchronized(taskLock) {
            currentTask?.cancel(true)
            currentTask = worker.submit {
                val result = findLyrics(title, artist)
                if (requestVersion.get() == version &&
                    prefs.getBoolean(KEY_ENABLED, false) &&
                    !Thread.currentThread().isInterrupted
                ) {
                    prefs.edit()
                        .putString(KEY_LYRICS, result ?: "Chưa tìm thấy lời bài hát phù hợp.")
                        .apply()
                }
            }
        }
    }

    private fun findLyrics(title: String, artist: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val query = URLEncoder.encode("$title $artist", Charsets.UTF_8.name())
            val conn = (URL(LRCLIB_SEARCH_URL + query).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "LyricsStatusMobile/0.2 (Android)")
            }
            connection = conn
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null

            val response = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val results = JSONArray(response)
            if (results.length() == 0) return null

            val normalizedTitle = normalize(title)
            val normalizedArtist = normalize(artist)
            var bestIndex = -1
            var bestScore = Int.MIN_VALUE

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val candidateTitle = normalize(item.optString("trackName"))
                if (candidateTitle.isBlank()) continue
                val candidateArtist = normalize(item.optString("artistName"))
                var score = 0
                if (candidateTitle == normalizedTitle) score += 100
                else if (candidateTitle.contains(normalizedTitle) ||
                    normalizedTitle.contains(candidateTitle)
                ) score += 35
                if (normalizedArtist.isNotBlank() && candidateArtist == normalizedArtist) score += 60
                else if (normalizedArtist.isNotBlank() &&
                    (candidateArtist.contains(normalizedArtist) || normalizedArtist.contains(candidateArtist))
                ) score += 25
                if (score > bestScore) {
                    bestScore = score
                    bestIndex = i
                }
            }

            if (bestIndex < 0) return null
            val chosen = results.getJSONObject(bestIndex)
            val synced = chosen.optString("syncedLyrics").takeUnless { it.isBlank() || it == "null" }
            val plain = chosen.optString("plainLyrics").takeUnless { it.isBlank() || it == "null" }
            synced ?: plain
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun normalize(value: String): String =
        value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        requestVersion.incrementAndGet()
        synchronized(taskLock) {
            currentTask?.cancel(true)
            currentTask = null
        }
        worker.shutdownNow()
        super.onDestroy()
    }
}
