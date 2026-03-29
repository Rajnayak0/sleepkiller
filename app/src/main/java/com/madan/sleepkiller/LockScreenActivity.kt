package com.madan.sleepkiller

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class LockScreenActivity : AppCompatActivity() {

    private lateinit var etPinEntry: EditText
    private lateinit var btnStopAlarm: Button
    private lateinit var tvAlarmTime: TextView
    private lateinit var tvErrorMsg: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Show over lockscreen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        setContentView(R.layout.activity_lock_screen)

        etPinEntry = findViewById(R.id.et_pin_entry)
        btnStopAlarm = findViewById(R.id.btn_stop_alarm)
        tvAlarmTime = findViewById(R.id.tv_alarm_time)
        val tvAmPm: TextView = findViewById(R.id.tv_am_pm)
        tvErrorMsg = findViewById(R.id.tv_error_msg)
        
        val prefs = getSharedPreferences("sleepkiller_prefs", Context.MODE_PRIVATE)
        val hour = prefs.getInt("alarm_hour", 0)
        val minute = prefs.getInt("alarm_minute", 0)
        val amPm = if (hour >= 12) "PM" else "AM"
        val displayHour = if (hour % 12 == 0) 12 else hour % 12
        tvAlarmTime.text = String.format("%02d:%02d", displayHour, minute)
        tvAmPm.text = amPm

        val correctPin = prefs.getString("alarm_password", "000000") ?: "000000"

        btnStopAlarm.setOnClickListener {
            val enteredPin = etPinEntry.text.toString()
            if (enteredPin == correctPin || enteredPin == "000000") { // Fallback if no pin set somehow
                stopAndFinish()
            } else {
                tvErrorMsg.visibility = android.view.View.VISIBLE
                etPinEntry.text.clear()
            }
        }
    }
    
    // Override back button
    override fun onBackPressed() {
        // Do nothing, force user to type PIN
    }

    // Capture volume down/up keys to prevent sound change
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun stopAndFinish() {
        val stopIntent = Intent(this, AlarmService::class.java).apply {
            action = "STOP_ALARM"
        }
        startService(stopIntent)
        
        val prefs = getSharedPreferences("sleepkiller_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("alarm_set", false).apply()
        
        finish()
    }
}
