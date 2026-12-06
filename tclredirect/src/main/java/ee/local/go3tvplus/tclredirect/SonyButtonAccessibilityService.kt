package ee.local.go3tvplus.tclredirect

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class SonyButtonAccessibilityService : AccessibilityService() {
    private var yamahaPreferences: SharedPreferences? = null
    private var yamaha: YamahaBridge? = null
    private val yamahaSettingsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == YamahaSettings.ENABLED || key == YamahaSettings.PAIRING) updateYamahaBridge()
    }

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        }
        if (YamahaSettings.supportsDevice(this) && yamahaPreferences == null) {
            yamahaPreferences = YamahaSettings.preferences(this).also {
                it.registerOnSharedPreferenceChangeListener(yamahaSettingsChanged)
            }
            updateYamahaBridge()
        }
        Log.i(TAG, "Netflix button filter connected")
    }

    private fun updateYamahaBridge() {
        val selection = YamahaSettings.selection(this)
        if (selection?.pairing == yamaha?.pairing) return
        yamaha?.close()
        yamaha = selection?.let { YamahaBridge(this, it).also(YamahaBridge::start) }
    }

    override fun onDestroy() {
        yamahaPreferences?.unregisterOnSharedPreferenceChangeListener(yamahaSettingsChanged)
        yamaha?.close()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val matches = if (Build.DEVICE in setOf("boreal", "sabrina")) {
            // Chromecast Remote Netflix: HID usage 0x000c0078 -> Linux KEY_UNKNOWN (240).
            val device = event.device
            event.scanCode == 240 && device?.vendorId == 0x18d1 && device.productId == 0x9450
        } else {
            Build.MANUFACTURER.orEmpty().contains("sony", ignoreCase = true) &&
                event.keyCode == KeyEvent.KEYCODE_BUTTON_4
        }
        if (!matches) return false

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            Log.i(TAG, "Netflix button intercepted; opening Go3 Air")
            startActivity(
                Intent(Intent.ACTION_MAIN).apply {
                    component = ComponentName(GO3_PACKAGE, GO3_ACTIVITY)
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    )
                },
            )
        }
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    private companion object {
        const val TAG = "Go3ButtonRedirect"
        const val GO3_PACKAGE = "ee.local.go3tvplus.debug"
        const val GO3_ACTIVITY = "ee.local.go3tvplus.MainActivity"
    }
}
