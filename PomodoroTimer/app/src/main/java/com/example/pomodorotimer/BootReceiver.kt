package com.example.pomodorotimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast

// 在 AndroidManifest.xml 靜態註冊，App 沒開也能收到
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("BootReceiver", "裝置已重新開機，提醒使用者開始今日學習課程")
            Toast.makeText(
                context,
                "新的一天！記得開始今天的番茄鐘學習",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}