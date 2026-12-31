package com.dudoziworkshop.dzlog.ui.camera.effects

import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dudoziworkshop.dzlog.domain.model.VolumeKeyAction
import com.dudoziworkshop.dzlog.ui.camera.VolumeKeyInputBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
// Compose caches its frame dispatcher across activities in the same Robolectric sandbox.
// Run independently from the API 35 shutter and API 34 onboarding Compose tests.
@Config(sdk = [28], manifest = Config.NONE)
class CameraVolumeKeyEffectTest {
    @Test fun leavingTheCameraReleasesKeysAndReturningCreatesOneCollector() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible()
        var action by mutableStateOf<VolumeKeyAction?>(VolumeKeyAction.CAPTURE)
        var photos = 0
        val zoom = mutableListOf<Int>()
        val main = shadowOf(Looper.getMainLooper())
        fun frame() = main.idleFor(100, TimeUnit.MILLISECONDS)
        fun press(code: Int, repeat: Int = 0): Boolean {
            val handled = VolumeKeyInputBus.handleKeyEvent(
                KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, code, repeat)
            )
            frame()
            return handled
        }
        try {
            activity.get().setContent {
                // The album's receipt observer owns no interactive key effect.
                action?.let { active ->
                    CameraVolumeKeyEffect(active, { photos++ }, { zoom.add(it) })
                }
            }
            frame()
            assertTrue(press(KeyEvent.KEYCODE_VOLUME_UP))
            assertFalse(press(KeyEvent.KEYCODE_VOLUME_UP, repeat = 1))
            assertEquals(1, photos)

            action = null
            frame()
            assertFalse(press(KeyEvent.KEYCODE_VOLUME_DOWN))
            assertEquals(1, photos)
            action = VolumeKeyAction.CAPTURE
            frame()
            assertTrue(press(KeyEvent.KEYCODE_VOLUME_DOWN))
            assertEquals(2, photos)

            action = VolumeKeyAction.ZOOM
            frame()
            assertTrue(press(KeyEvent.KEYCODE_VOLUME_UP))
            assertTrue(press(KeyEvent.KEYCODE_VOLUME_DOWN, repeat = 1))
            action = VolumeKeyAction.NONE
            frame()
            assertFalse(press(KeyEvent.KEYCODE_VOLUME_UP))
            action = null
            frame()
            assertFalse(press(KeyEvent.KEYCODE_VOLUME_DOWN))
            assertEquals(listOf(1, -1), zoom)
            assertEquals(2, photos)
        } finally {
            try {
                activity.pause().stop().destroy()
            } finally {
                VolumeKeyInputBus.setVolumeKeyAction(VolumeKeyAction.NONE)
            }
        }
    }
}
