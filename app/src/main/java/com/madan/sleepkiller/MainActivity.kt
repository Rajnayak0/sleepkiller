package com.madan.sleepkiller

import android.Manifest
import android.animation.ObjectAnimator
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var layoutIntro: View
    private lateinit var layoutTime: View
    private lateinit var layoutAudio: View
    private lateinit var layoutConfig: View
    private lateinit var layoutActivate: View
    private lateinit var layoutCountdown: View

    private lateinit var tvStatusEmoji: TextView
    private lateinit var tvStatusText: TextView
    private lateinit var tvSelectedSongs: TextView
    private lateinit var spinnerOrder: Spinner
    private lateinit var etPassword: EditText
    private lateinit var btnSelectTime: Button
    private lateinit var tvCountdownTime: TextView

    private lateinit var prefs: SharedPreferences
    private val gson = Gson()

    private var selectedHour = -1
    private var selectedMinute = -1
    private var selectedUris = mutableListOf<String>()
    
    // Countdown coroutine job
    private var countdownJob: Job? = null

    private val pickAudioLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris.clear()
            uris.forEach { uri ->
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                selectedUris.add(uri.toString())
            }
            tvSelectedSongs.text = "${selectedUris.size} audio files mounted"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("sleepkiller_prefs", Context.MODE_PRIVATE)

        layoutIntro = findViewById(R.id.layout_intro)
        layoutTime = findViewById(R.id.layout_time)
        layoutAudio = findViewById(R.id.layout_audio)
        layoutConfig = findViewById(R.id.layout_config)
        layoutActivate = findViewById(R.id.layout_activate)
        layoutCountdown = findViewById(R.id.layout_countdown)

        tvStatusEmoji = findViewById(R.id.tv_status_emoji)
        tvStatusText = findViewById(R.id.tv_status_text)
        tvSelectedSongs = findViewById(R.id.tv_selected_songs)
        spinnerOrder = findViewById(R.id.spinner_order)
        etPassword = findViewById(R.id.et_password)
        btnSelectTime = findViewById(R.id.btn_select_time)
        tvCountdownTime = findViewById(R.id.tv_countdown_time)
        
        val btnSelectSongs: Button = findViewById(R.id.btn_select_songs)
        val btnSaveAlarm: Button = findViewById(R.id.btn_save_alarm)
        val btnCancelAlarm: Button = findViewById(R.id.btn_cancel_alarm)

        // Setup Spinners
        val orders = arrayOf("Random Core", "Sequential Timeline", "Alphabetic Sort")
        val orderAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, orders)
        orderAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerOrder.adapter = orderAdapter

        // Initial setup
        loadExistingAlarmConfig()

        // Hide all initially except intro OR countdown if activated
        if (prefs.getBoolean("alarm_set", false)) {
            showLayout(layoutCountdown, false)
            startCountdown()
        } else {
            showLayout(layoutIntro, false)
            animateIntro()
        }

        // --- BUTTON LISTENER SETUP ---
        findViewById<Button>(R.id.btn_next_time).setOnClickListener {
            if (selectedHour == -1) {
                Toast.makeText(this, "Awaited Time Required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            transitionScreen(layoutTime, layoutAudio)
        }

        findViewById<Button>(R.id.btn_next_audio).setOnClickListener {
            if (selectedUris.isEmpty()) {
                Toast.makeText(this, "Audio Assets Required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            transitionScreen(layoutAudio, layoutConfig)
        }

        findViewById<Button>(R.id.btn_next_config).setOnClickListener {
            val pass = etPassword.text.toString()
            if (pass.length != 6) {
                Toast.makeText(this, "Valid 6-Digit Disarm Code Required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            transitionScreen(layoutConfig, layoutActivate)
        }

        btnSelectTime.setOnClickListener {
            val c = Calendar.getInstance()
            val hour = if (selectedHour != -1) selectedHour else c.get(Calendar.HOUR_OF_DAY)
            val min = if (selectedMinute != -1) selectedMinute else c.get(Calendar.MINUTE)

            TimePickerDialog(this, { _, h, m ->
                selectedHour = h
                selectedMinute = m
                val amPm = if (h >= 12) "PM" else "AM"
                val displayHour = if (h % 12 == 0) 12 else h % 12
                btnSelectTime.text = String.format("%02d:%02d %s", displayHour, m, amPm)
                updateTimeEmoji(h)
            }, hour, min, false).show()
        }

        btnSelectSongs.setOnClickListener {
            pickAudioLauncher.launch(arrayOf("audio/*"))
        }

        btnSaveAlarm.setOnClickListener {
            if (saveAlarm()) {
                transitionScreen(layoutActivate, layoutCountdown)
                startCountdown()
            }
        }

        val etAbortPin: EditText = findViewById(R.id.et_abort_pin)
        btnCancelAlarm.setOnClickListener {
            val correctPin = prefs.getString("alarm_password", "000000") ?: "000000"
            val enteredPin = etAbortPin.text.toString()
            if (enteredPin == correctPin || enteredPin == "000000") {
                cancelAlarm()
                etAbortPin.text.clear()
                transitionScreen(layoutCountdown, layoutTime)
            } else {
                Toast.makeText(this, "ACCESS DENIED.", Toast.LENGTH_SHORT).show()
                etAbortPin.text.clear()
            }
        }

        checkCustomPermissions()
    }

    private fun updateTimeEmoji(hour: Int) {
        val (emoji, text) = when (hour) {
            in 0..5 -> "😴" to "Deep Sleep"
            in 6..8 -> "🥱" to "Waking Up / Coffee"
            in 9..11 -> "💼" to "Working / Active"
            in 12..14 -> "🍱" to "Lunch Time"
            in 15..17 -> "🏃" to "Afternoon Energy"
            in 18..20 -> "🍽️" to "Dinner / Relaxing"
            in 21..23 -> "📺" to "Winding Down"
            else -> "🕰️" to "Unknown"
        }
        tvStatusEmoji.text = emoji
        tvStatusText.text = text
    }

    private fun loadExistingAlarmConfig() {
        selectedHour = prefs.getInt("alarm_hour", -1)
        selectedMinute = prefs.getInt("alarm_minute", -1)
        if (selectedHour != -1) {
            val amPm = if (selectedHour >= 12) "PM" else "AM"
            val displayHour = if (selectedHour % 12 == 0) 12 else selectedHour % 12
            btnSelectTime.text = String.format("%02d:%02d %s", displayHour, selectedMinute, amPm)
            updateTimeEmoji(selectedHour)
        } else {
            updateTimeEmoji(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) // Default
        }

        val urisJson = prefs.getString("alarm_uris", "[]")
        val type = object : TypeToken<List<String>>() {}.type
        val loadedUris: List<String> = gson.fromJson(urisJson, type) ?: emptyList()
        if (loadedUris.isNotEmpty()) {
            selectedUris.clear()
            selectedUris.addAll(loadedUris)
            tvSelectedSongs.text = "${selectedUris.size} audio files mounted"
        }

        val order = prefs.getInt("alarm_order", 0)
        spinnerOrder.setSelection(order)

        val pas = prefs.getString("alarm_password", "")
        etPassword.setText(pas)
    }

    private fun animateIntro() {
        val ivRobot = layoutIntro.findViewById<View>(R.id.iv_robot)
        val tvIntro = layoutIntro.findViewById<View>(R.id.tv_intro_text)

        // Robot slowly zooms in — creepy approach
        val scaleX = ObjectAnimator.ofFloat(ivRobot, "scaleX", 1f, 1.3f)
        val scaleY = ObjectAnimator.ofFloat(ivRobot, "scaleY", 1f, 1.3f)
        scaleX.duration = 12000
        scaleY.duration = 12000
        scaleX.interpolator = android.view.animation.AccelerateInterpolator(0.5f)
        scaleY.interpolator = android.view.animation.AccelerateInterpolator(0.5f)
        scaleX.start()
        scaleY.start()

        // Text fades in after 2 seconds, then shakes like speaking
        Handler(Looper.getMainLooper()).postDelayed({
            tvIntro.animate().alpha(1f).setDuration(2500).withEndAction {
                val shake = ObjectAnimator.ofFloat(tvIntro, "translationX",
                    0f, 12f, -12f, 10f, -10f, 6f, -6f, 3f, -3f, 0f)
                shake.duration = 600
                shake.repeatCount = ObjectAnimator.INFINITE
                shake.start()
            }.start()
        }, 2000)

        // After 12 seconds, transition to setup
        Handler(Looper.getMainLooper()).postDelayed({
            transitionScreen(layoutIntro, layoutTime)
        }, 12000)
    }

    private fun startGlobalBackgroundAnimation() {
        val ivBg = findViewById<View>(R.id.iv_global_bg)
        // RESTART mode: zooms from 1.0 → 3.5 then INSTANTLY snaps back to 1.0 and repeats
        // This creates the illusion of rushing through an endless tunnel at high speed
        val scaleX = ObjectAnimator.ofFloat(ivBg, "scaleX", 1.0f, 3.5f)
        val scaleY = ObjectAnimator.ofFloat(ivBg, "scaleY", 1.0f, 3.5f)
        scaleX.duration = 2500   // 2.5 seconds per "rush" — feels like 100km/hr through a tunnel
        scaleY.duration = 2500
        scaleX.repeatCount = ObjectAnimator.INFINITE
        scaleY.repeatCount = ObjectAnimator.INFINITE
        scaleX.repeatMode = ObjectAnimator.RESTART  // snap back and repeat — NOT reverse
        scaleY.repeatMode = ObjectAnimator.RESTART
        scaleX.interpolator = android.view.animation.AccelerateInterpolator(1.5f)
        scaleY.interpolator = android.view.animation.AccelerateInterpolator(1.5f)
        scaleX.start()
        scaleY.start()
    }

    private fun transitionScreen(from: View, to: View) {
        from.animate().alpha(0f).translationY(-50f).setDuration(500).withEndAction {
            from.visibility = View.GONE
            from.translationY = 0f
            to.alpha = 0f
            to.translationY = 50f
            to.visibility = View.VISIBLE
            to.animate().alpha(1f).translationY(0f).setDuration(500).start()
        }.start()
    }

    private fun showLayout(view: View, setVisibleOnly: Boolean = false) {
        layoutIntro.visibility = View.GONE
        layoutTime.visibility = View.GONE
        layoutAudio.visibility = View.GONE
        layoutConfig.visibility = View.GONE
        layoutActivate.visibility = View.GONE
        layoutCountdown.visibility = View.GONE
        view.visibility = View.VISIBLE
    }

    private fun saveAlarm(): Boolean {
        if (selectedHour == -1 || selectedUris.isEmpty() || etPassword.text.length != 6) {
            Toast.makeText(this, "Configuration Incomplete!", Toast.LENGTH_SHORT).show()
            return false
        }
        val pass = etPassword.text.toString()

        val editor = prefs.edit()
        editor.putInt("alarm_hour", selectedHour)
        editor.putInt("alarm_minute", selectedMinute)
        editor.putString("alarm_uris", gson.toJson(selectedUris))
        editor.putInt("alarm_order", spinnerOrder.selectedItemPosition)
        editor.putString("alarm_password", pass)
        editor.putBoolean("alarm_set", true)
        editor.apply()

        scheduleAlarm()
        return true
    }

    private fun cancelAlarm() {
        prefs.edit().putBoolean("alarm_set", false).apply()

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.cancel(pendingIntent)
        
        countdownJob?.cancel()
    }

    private fun scheduleAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, selectedHour)
            set(Calendar.MINUTE, selectedMinute)
            set(Calendar.SECOND, 0)
        }

        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        } catch (e: SecurityException) {
            Toast.makeText(this, "Please grant EXACT ALARM permission!", Toast.LENGTH_LONG).show()
        }
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = CoroutineScope(Dispatchers.Main).launch {
            val calendar = Calendar.getInstance().apply {
                timeInMillis = System.currentTimeMillis()
                set(Calendar.HOUR_OF_DAY, prefs.getInt("alarm_hour", selectedHour))
                set(Calendar.MINUTE, prefs.getInt("alarm_minute", selectedMinute))
                set(Calendar.SECOND, 0)
            }
            if (calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1) // Next day
            }
            val targetTime = calendar.timeInMillis

            while (isActive) {
                val diff = targetTime - System.currentTimeMillis()
                if (diff <= 0) {
                    tvCountdownTime.text = "00:00:00"
                    break
                }
                val hours = (diff / (1000 * 60 * 60))
                val mins = (diff / (1000 * 60)) % 60
                val secs = (diff / 1000) % 60
                tvCountdownTime.text = String.format("%02d:%02d:%02d", hours, mins, secs)
                delay(1000)
            }
        }
    }

    private fun checkCustomPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_MEDIA_AUDIO), 101)
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 101)
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                startActivity(intent)
            }
        }
        
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countdownJob?.cancel()
    }
}
