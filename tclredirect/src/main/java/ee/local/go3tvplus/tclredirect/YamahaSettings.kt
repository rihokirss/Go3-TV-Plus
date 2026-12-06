package ee.local.go3tvplus.tclredirect

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings

internal object YamahaSettings {
    const val HOST = "host"
    const val ENABLED = "enabled"

    fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences("yamaha_bridge", Context.MODE_PRIVATE)

    fun supportsDevice(context: Context): Boolean {
        val tvName = BuildConfig.YAMAHA_TV_NAME
        return Build.DEVICE == "BRAVIA_ATV3_4K" && tvName.isNotBlank() &&
            tvName == Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
    }

    fun host(context: Context): String? {
        if (!supportsDevice(context)) return null
        val preferences = preferences(context)
        if (!preferences.getBoolean(ENABLED, false)) return null
        return preferences.getString(HOST, null)?.takeIf(::isPrivateIpv4)
    }

    fun isPrivateIpv4(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size != 4) return false
        val octets = parts.map {
            val value = it.toIntOrNull() ?: return false
            if (value !in 0..255 || it != value.toString()) return false
            value
        }
        return octets[0] == 10 || octets[0] == 172 && octets[1] in 16..31 ||
            octets[0] == 192 && octets[1] == 168
    }
}
