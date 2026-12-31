package com.dudoziworkshop.dzlog.ui.camera.controls

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
// Keep the touch test in a separate Robolectric sandbox from the API 34 tutorial
// window. Its Compose frame dispatcher can outlive the activity between tests.
@Config(sdk = [35], manifest = Config.NONE, qualifiers = "w400dp-h800dp-mdpi")
class FloatingAssistShutterTest {
    @Test fun bothButtonsUseTheLatestPreviewWithoutResizingOrReopening() {
        val stage = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        val activity = stage.get()
        val main = mutableListOf<String>()
        val assist = mutableListOf<String>()
        val labels = listOf("아1", "아2", "오1", "오2", "이1", "이2")
        var preview by mutableStateOf<String?>(null)
        var frame = Rect.Zero
        var shutter = Rect.Zero
        fun settle() = Shadows.shadowOf(Looper.getMainLooper()).idleFor(160, TimeUnit.MILLISECONDS)
        try {
            activity.setContent {
                val snapshot = preview
                Box(Modifier.fillMaxSize().onGloballyPositioned { frame = it.boundsInWindow() }) {
                    CaptureButtonSection(
                        snapshot != null, { snapshot?.let(main::add) },
                        Modifier.align(Alignment.Center).onGloballyPositioned { shutter = it.boundsInWindow() },
                    )
                    FloatingAssistShutterButton(true, .5f, .25f, { _, _ -> },
                        { snapshot?.let(assist::add) }, Modifier.fillMaxSize())
                }
            }
            settle()
            check(!frame.isEmpty && !shutter.isEmpty) { "Shutter layout did not settle" }
            fun tap(x: Float, y: Float) {
                val time = SystemClock.uptimeMillis()
                val before = main.size to assist.size
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val event = MotionEvent.obtain(time, time + action * 160L, action,
                        x, y, 0)
                    activity.dispatchTouchEvent(event)
                    event.recycle()
                    if (action == MotionEvent.ACTION_DOWN) {
                        settle()
                        assertEquals("No capture before release", before, main.size to assist.size)
                    }
                }
                settle()
            }
            for (label in labels + listOf(null, "다시1")) {
                preview = label
                settle()
                tap(shutter.center.x, shutter.center.y)
                tap(frame.center.x, frame.top + frame.height * .25f)
            }
            assertEquals(labels + "다시1", main)
            assertEquals(main, assist)
        } finally {
            stage.pause().stop().destroy()
        }
    }
}
