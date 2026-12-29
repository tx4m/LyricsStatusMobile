package com.tx4m.lyricsstatusmobile

import android.content.SharedPreferences
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
        const val KEY_CURRENT_LINE = "current_line"
        const val KEY_POSITION = "position_ms"
        private const val LRCLIB_SEARCH_URL = "https://lrclib.net/api/search?q="
        private const val CONNECT_TIMEOUT_MS = 7000
        private const val READ_TIMEOUT_MS = 9000
        private const val TICK_MS = 350L
        private val MUSIC_PACKAGES = setOf("com.spotify.music", "com.google.android.apps.youtube.music")
    }

    private data class LyricLine(val timeMs: Long, val text: String)

    private lateinit var prefs: SharedPreferences
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val requestVersion = AtomicLong(0L)
    private val taskLock = Any()
    private var currentTask: Future<*>? = null
    private var mediaController: MediaController? = null
    private var syncedLines: List<LyricLine> = emptyList()
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            if (!::prefs.isInitialized) return
            if (prefs.getBoolean(KEY_ENABLED, false)) updatePlaybackLine()
            handler.postDelayed(this, TICK_MS)
        }
    }

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_ENABLED && !prefs.getBoolean(KEY_ENABLED, false)) {
            requestVersion.incrementAndGet()
            synchronized(taskLock) { currentTask?.cancel(true); currentTask = null }
            mediaController = null
            syncedLines = emptyList()
            prefs.edit().putString(KEY_CURRENT_LINE, "").putLong(KEY_POSITION, 0L).apply()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
        handler.post(ticker)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!prefs.getBoolean(KEY_ENABLED, false)) return
        activeNotifications?.filter { it.packageName in MUSIC_PACKAGES }?.maxByOrNull { it.postTime }
            ?.let { processMusicNotification(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = processMusicNotification(sbn)

    private fun processMusicNotification(sbn: StatusBarNotification) {
        if (sbn.packageName !in MUSIC_PACKAGES || !prefs.getBoolean(KEY_ENABLED, false)) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val artist = (extras.getCharSequence("android.text") ?: extras.getCharSequence("android.subText")
            ?: extras.getCharSequence("android.bigText"))?.toString()?.trim().orEmpty()
        if (title.isBlank() || title.equals("YouTube Music", true)) return

        val token: MediaSession.Token? = if (Build.VERSION.SDK_INT >= 33) {
            extras.getParcelable("android.mediaSession", MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable("android.mediaSession")
        }
        if (token != null) {
            runCatching { mediaController = MediaController(this, token) }
        }

        val oldTitle = prefs.getString(KEY_TITLE, "").orEmpty()
        val oldArtist = prefs.getString(KEY_ARTIST, "").orEmpty()
        if (title.equals(oldTitle, true) && artist.equals(oldArtist, true) &&
            prefs.getString(KEY_LYRICS, "").orEmpty().isNotBlank()) return

        prefs.edit().putString(KEY_TITLE, title).putString(KEY_ARTIST, artist)
            .putString(KEY_LYRICS, "Đang tìm lời bài hát đồng bộ…")
            .putString(KEY_CURRENT_LINE, "Đang tải lời đồng bộ…").apply()

        val version = requestVersion.incrementAndGet()
        synchronized(taskLock) {
            currentTask?.cancel(true)
            currentTask = worker.submit {
                val result = findLyrics(title, artist)
                if (requestVersion.get() == version && prefs.getBoolean(KEY_ENABLED, false) &&
                    !Thread.currentThread().isInterrupted
                ) {
                    syncedLines = parseLrc(result.orEmpty())
                    prefs.edit()
                        .putString(KEY_LYRICS, result ?: "Chưa tìm thấy lời bài hát phù hợp.")
                        .putString(KEY_CURRENT_LINE, if (syncedLines.isEmpty())
                            "Bài này chưa có lời đồng bộ theo thời gian." else "Đang chờ vị trí phát nhạc…")
                        .apply()
                    updatePlaybackLine()
                }
            }
        }
    }

    private fun updatePlaybackLine() {
        val controller = mediaController ?: return
        val state = controller.playbackState ?: return
        val position = if (state.state == android.media.session.PlaybackState.STATE_PLAYING) {
            (state.position + ((android.os.SystemClock.elapsedRealtime() - state.lastPositionUpdateTime)
                .coerceAtLeast(0L) * state.playbackSpeed).toLong()).coerceAtLeast(0L)
        } else state.position.coerceAtLeast(0L)

        val line = syncedLines.lastOrNull { it.timeMs <= position }?.text.orEmpty()
        val oldLine = prefs.getString(KEY_CURRENT_LINE, "").orEmpty()
        if (line.isNotBlank() && line != oldLine) {
            prefs.edit().putString(KEY_CURRENT_LINE, line).putLong(KEY_POSITION, position).apply()
        } else if (line.isNotBlank()) {
            prefs.edit().putLong(KEY_POSITION, position).apply()
        }
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        val regex = Regex("""\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]""")
        return raw.lineSequence().flatMap { row ->
            val matches = regex.findAll(row).toList()
            if (matches.isEmpty()) emptySequence() else {
                val text = row.replace(regex, "").trim()
                if (text.isBlank()) emptySequence() else matches.asSequence().map { match ->
                    val minutes = match.groupValues[1].toLong()
                    val seconds = match.groupValues[2].toLong()
                    val fraction = match.groupValues[3].ifBlank { "0" }
                    val millis = when (fraction.length) {
                        1 -> fraction.toLong() * 100
                        2 -> fraction.toLong() * 10
                        else -> fraction.take(3).toLong()
                    }
                    LyricLine((minutes * 60 + seconds) * 1000 + millis, text)
                }
            }
        }.sortedBy { it.timeMs }.toList()
    }

    private fun findLyrics(title: String, artist: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val query = URLEncoder.encode("$title $artist", Charsets.UTF_8.name())
            val conn = (URL(LRCLIB_SEARCH_URL + query).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = CONNECT_TIMEOUT_MS; readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "LyricsStatusMobile/0.3 (Android)")
            }
            connection = conn
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val results = JSONArray(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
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
                else if (candidateTitle.contains(normalizedTitle) || normalizedTitle.contains(candidateTitle)) score += 35
                if (normalizedArtist.isNotBlank() && candidateArtist == normalizedArtist) score += 60
                else if (normalizedArtist.isNotBlank() && (candidateArtist.contains(normalizedArtist) ||
                    normalizedArtist.contains(candidateArtist))) score += 25
                if (score > bestScore) { bestScore = score; bestIndex = i }
            }
            if (bestIndex < 0) return null
            val chosen = results.getJSONObject(bestIndex)
            val synced = chosen.optString("syncedLyrics").takeUnless { it.isBlank() || it == "null" }
            val plain = chosen.optString("plainLyrics").takeUnless { it.isBlank() || it == "null" }
            synced ?: plain
        } catch (_: Exception) { null } finally { connection?.disconnect() }
    }

    private fun normalize(value: String): String =
        value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        requestVersion.incrementAndGet()
        synchronized(taskLock) { currentTask?.cancel(true); currentTask = null }
        worker.shutdownNow()
        super.onDestroy()
    }
}
