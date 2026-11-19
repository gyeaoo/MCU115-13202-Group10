package com.example.pomodorotimer

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat

class TimerService : Service() {

    companion object {
        // 自訂廣播的 Action 名稱
        const val ACTION_TIMER_UPDATE = "com.example.pomodorotimer.TIMER_UPDATE"

        // Intent 的 Extra key
        const val EXTRA_DURATION = "extra_duration"     // 總秒數（Activity → Service）
        const val EXTRA_REMAINING = "extra_remaining"   // 剩餘秒數（Service → Activity）
        const val EXTRA_FINISHED = "extra_finished"     // 是否結束
        const val EXTRA_PAUSED = "extra_paused"         // 是否暫停（耳機拔除）

        private const val TAG = "TimerService"
    }

    // 多個執行緒會讀寫這些變數，所以加 @Volatile
    @Volatile private var isRunning = false
    @Volatile private var isPaused = false
    @Volatile private var remainingSeconds = 0

    private var timerThread: Thread? = null

    // ===== CH13：系統廣播接收器（動態註冊）=====
    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {

                // 使用者把螢幕打開 → 提醒他回去專注
                Intent.ACTION_SCREEN_ON -> {
                    val minutesLeft = (remainingSeconds + 59) / 60
                    Toast.makeText(
                        context,
                        "Focus Reminder: $minutesLeft mins remaining!",
                        Toast.LENGTH_LONG
                    ).show()
                }

                // 耳機插拔 → 暫停 / 恢復
                Intent.ACTION_HEADSET_PLUG -> {
                    // 註冊時系統會先送一次「目前狀態」的黏性廣播，忽略它
                    if (isInitialStickyBroadcast) return

                    when (intent.getIntExtra("state", -1)) {
                        0 -> {
                            isPaused = true
                            Toast.makeText(context, "耳機已拔除，計時暫停", Toast.LENGTH_SHORT).show()
                            sendTimerUpdate(remainingSeconds, finished = false)
                        }
                        1 -> {
                            isPaused = false
                            Toast.makeText(context, "耳機已插上，繼續專注", Toast.LENGTH_SHORT).show()
                            sendTimerUpdate(remainingSeconds, finished = false)
                        }
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")

        // SCREEN_ON 和 HEADSET_PLUG 都只能「動態」註冊，不能寫在 Manifest
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }
        ContextCompat.registerReceiver(
            this, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    // ===== CH12：startService() 之後會進到這裡 =====
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand")

        // 已經在倒數就不要重複開執行緒
        if (isRunning) return START_NOT_STICKY

        remainingSeconds = intent?.getIntExtra(EXTRA_DURATION, 25 * 60) ?: (25 * 60)
        isRunning = true
        isPaused = false

        // 背景執行緒做倒數
        timerThread = Thread {
            sendTimerUpdate(remainingSeconds, finished = false)

            while (isRunning && remainingSeconds > 0) {
                try {
                    Thread.sleep(1000)
                } catch (e: InterruptedException) {
                    break   // stopService() 時會被 interrupt
                }
                if (!isRunning) break

                if (!isPaused) {
                    remainingSeconds--
                    sendTimerUpdate(remainingSeconds, finished = false)
                }
            }

            // 正常倒數到 0（不是被按 STOP 中斷）
            if (isRunning && remainingSeconds <= 0) {
                sendTimerUpdate(0, finished = true)

                // 從背景啟動 FinishActivity（Service 啟動 Activity 必須加 NEW_TASK）
                val finishIntent = Intent(this, FinishActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(finishIntent)

                // 服務自己結束
                stopSelf()
            }
        }
        timerThread?.start()

        // 使用者觸發的臨時計時器，被系統殺掉後不需要自動重啟
        return START_NOT_STICKY
    }

    // 發送自訂廣播給 MainActivity
    private fun sendTimerUpdate(remaining: Int, finished: Boolean) {
        val updateIntent = Intent(ACTION_TIMER_UPDATE).apply {
            setPackage(packageName)   // 只送給自己的 App
            putExtra(EXTRA_REMAINING, remaining)
            putExtra(EXTRA_FINISHED, finished)
            putExtra(EXTRA_PAUSED, isPaused)
        }
        sendBroadcast(updateIntent)
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        isRunning = false
        timerThread?.interrupt()
        timerThread = null
        unregisterReceiver(systemReceiver)
        super.onDestroy()
    }

    // 這是 Started Service，不提供綁定
    override fun onBind(intent: Intent?): IBinder? = null
}