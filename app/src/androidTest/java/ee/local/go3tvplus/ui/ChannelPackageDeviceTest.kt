package ee.local.go3tvplus.ui

import android.view.KeyEvent
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ee.local.go3tvplus.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChannelPackageDeviceTest {
    @Test fun lockedSelectionKeepsChannelsAndPlayback(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runChannelPackage") == "true")
        val instrument = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var tv: TvViewModel
            scenario.onActivity { tv = ViewModelProvider(it)[TvViewModel::class.java] }
            fun key(code: Int) = instrument.runOnMainSync { tv.handleKey(KeyEvent(KeyEvent.ACTION_DOWN, code)) }
            suspend fun setFilter(enabled: Boolean): TvUiState {
                if (tv.state.value.packageOnly != enabled) {
                    key(KeyEvent.KEYCODE_SETTINGS)
                    repeat(AppSetting.PACKAGE_ONLY.ordinal) { key(KeyEvent.KEYCODE_DPAD_DOWN) }
                    key(KeyEvent.KEYCODE_DPAD_CENTER)
                    withTimeout(5000) { tv.state.first { it.packageOnly == enabled } }
                    key(KeyEvent.KEYCODE_BACK)
                }
                return tv.state.value
            }
            val initial = withTimeout(90_000) {
                tv.state.first { it.rightsKnown && it.videoVisible && it.currentChannelId != null }
            }
            try {
                val all = setFilter(false).channels
                val locked = all.first { !it.entitled }
                val open = all.filter { it.entitled }
                android.util.Log.i("ChannelPackageTest", "open=${open.size} total=${all.size}")
                key(KeyEvent.KEYCODE_DPAD_DOWN)
                repeat(all.size) {
                    val state = tv.state.value
                    if (state.visibleChannels[state.railIndex] != locked) key(KeyEvent.KEYCODE_DPAD_DOWN)
                }
                key(KeyEvent.KEYCODE_DPAD_CENTER)
                assertTrue(tv.state.value.notice.orEmpty().contains(locked.name))
                assertEquals(initial.currentChannelId, tv.state.value.currentChannelId)
                assertEquals(all, tv.state.value.channels)
                assertEquals(open, setFilter(true).channels)
                assertEquals(all, setFilter(false).channels)
            } finally {
                setFilter(initial.packageOnly)
            }
        }
    }
}
