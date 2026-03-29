package com.madan.sleepkiller

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.IOException

class AlarmService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var songUris = mutableListOf<String>()
    private var currentSongIndex = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, createNotification())
        
        loadSongs()
        if (songUris.isNotEmpty()) {
            playSong()
        } else {
            Log.e("SleepKiller", "No songs found!")
        }
    }

    private fun loadSongs() {
        val prefs = getSharedPreferences("sleepkiller_prefs", Context.MODE_PRIVATE)
        val urisJson = prefs.getString("alarm_uris", "[]")
        val order = prefs.getInt("alarm_order", 0)

        val gson = Gson()
        val type = object : TypeToken<List<String>>() {}.type
        val loadedUris: List<String> = gson.fromJson(urisJson, type)
        
        songUris.addAll(loadedUris)
        
        when (order) {
            0 -> songUris.shuffle() // Random
            1 -> { /* Selected Order (default) */ }
            2 -> songUris.sort() // Alphabetical
        }
    }

    private fun playSong() {
        if (songUris.isEmpty()) return
        
        if (currentSongIndex >= songUris.size) {
            currentSongIndex = 0 // Loop forever non-stop
        }

        try {
            val uri = Uri.parse(songUris[currentSongIndex])
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(applicationContext, uri)
                prepare()
                start()
                isLooping = false
                setOnCompletionListener {
                    // When one song finishes, play the next one
                    currentSongIndex++
                    playSong()
                }
            }
        } catch (e: Exception) {
            Log.e("SleepKiller", "Error playing song: ${e.message}")
            // Skip broken song
            currentSongIndex++
            playSong()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_ALARM") {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "sleepkiller_channel",
                "SleepKiller Alarm",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Playing non-stop alarm"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification() = 
        NotificationCompat.Builder(this, "sleepkiller_channel")
            .setContentTitle("SleepKiller")
            .setContentText("Alarm is ringing non-stop!")
            .setSmallIcon(R.drawable.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .build()
}
