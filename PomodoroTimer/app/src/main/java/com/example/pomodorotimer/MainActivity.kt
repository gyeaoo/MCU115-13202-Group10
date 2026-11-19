package com.example.pomodorotimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    // 專注時間（秒）。測試時可以先改成 60，就不用等 25 分鐘
    private val focusSeconds = 25 * 60

    private lateinit var tvStatus: TextView
    private lateinit var tvTimer: TextView
    private lateinit var btnStart: Button
    private lateinit var btnStop: Button

    private var isReceiverRegistered = false

    // ===== CH13：接收 TimerService 送來的自訂廣播 =====
    private val timerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val remaining = intent.getIntExtra(TimerService.EXTRA_REMAINING, 0)
            val finished = intent.getBooleanExtra(TimerService.EXTRA_FINISHED, false)
            val paused = intent.getBooleanExtra(TimerService.EXTRA_PAUSED, false)

            tvTimer.text = formatTime(remaining)

            when {
                finished -> showReadyState()
                paused -> {
                    tvStatus.text = "Paused (Headset unplugged)"
                    tvStatus.setTextColor(Color.parseColor("#FB8C00"))
                }
                else -> showFocusingState()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 避免畫面被狀態列 / 導覽列蓋住
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, bars.top + 24, v.paddingRight, bars.bottom + 24)
            insets
        }

        tvStatus = findViewById(R.id.tvStatus)
        tvTimer = findViewById(R.id.tvTimer)
        btnStart = findViewById(R.id.btnStart)
        btnStop = findViewById(R.id.btnStop)

        tvTimer.text = formatTime(focusSeconds)

        // 在 onCreate 註冊（配合 onDestroy 取消註冊）
        registerTimerReceiver()

        // 開始專注
        btnStart.setOnClickListener {
            registerTimerReceiver()   // 確保已動態註冊（已註冊就不會重複）

            val serviceIntent = Intent(this, TimerService::class.java).apply {
                putExtra(TimerService.EXTRA_DURATION, focusSeconds)
            }
            startService(serviceIntent)   // CH12：啟動服務
            showFocusingState()
        }

        // 停止
        btnStop.setOnClickListener {
            stopService(Intent(this, TimerService::class.java))   // CH12：停止服務
            tvTimer.text = formatTime(focusSeconds)
            showReadyState()
        }
    }

    private fun registerTimerReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter(TimerService.ACTION_TIMER_UPDATE)
        ContextCompat.registerReceiver(
            this, timerReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
    }

    private fun showFocusingState() {
        tvStatus.text = "Focusing..."
        tvStatus.setTextColor(Color.parseColor("#E53935"))
        btnStart.isEnabled = false
    }

    private fun showReadyState() {
        tvStatus.text = "Ready to Focus"
        tvStatus.setTextColor(Color.parseColor("#43A047"))
        btnStart.isEnabled = true
    }

    // 秒數 → "mm:ss"
    private fun formatTime(totalSeconds: Int): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return String.format("%02d:%02d", m, s)
    }

    override fun onDestroy() {
        // 動態註冊一定要記得取消，否則會 memory leak
        if (isReceiverRegistered) {
            unregisterReceiver(timerReceiver)
            isReceiverRegistered = false
        }
        super.onDestroy()
    }
}