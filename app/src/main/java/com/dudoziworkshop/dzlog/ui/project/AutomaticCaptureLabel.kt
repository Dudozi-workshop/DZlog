package com.dudoziworkshop.dzlog.ui.project

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dudoziworkshop.dzlog.domain.project.shutterDay

internal const val AUTO_TITLE = "날짜별 자동 촬영"
internal const val AUTO_HINT = "촬영 날짜별로 자동 분류"

@Composable
internal fun automaticCaptureLabel(): String {
    val context = LocalContext.current
    var day by remember { mutableStateOf(shutterDay(System.currentTimeMillis())) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                day = shutterDay(System.currentTimeMillis())
            }
        }
        val filter = IntentFilter(Intent.ACTION_DATE_CHANGED).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return "$day (자동)"
}
