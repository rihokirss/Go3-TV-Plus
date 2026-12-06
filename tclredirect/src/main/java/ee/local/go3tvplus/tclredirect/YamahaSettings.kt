package ee.local.go3tvplus.tclredirect

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings

internal object YamahaSettings {
    const val HOST = "host"
    const val ENABLED = "enabled"
    const val PAIRING = "pairing"
    private const val SERIAL = "serial"

    data class Selection(val host: String, val serial: String?, val pairing: Int)

    fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences("yamaha_bridge", Context.MODE_PRIVATE)

    fun supportsDevice(context: Context): Boolean {
        val tvName = BuildConfig.YAMAHA_TV_NAME
        return Build.DEVICE == "BRAVIA_ATV3_4K" && tvName.isNotBlank() &&
            tvName == Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
    }

    @Synchronized
    fun selection(context: Context): Selection? {
        if (!supportsDevice(context)) return null
        val preferences = preferences(context)
        if (!preferences.getBoolean(ENABLED, false)) return null
        val host = preferences.getString(HOST, null)?.takeIf(::isPrivateIpv4) ?: return null
        return Selection(host, preferences.getString(SERIAL, null), preferences.getInt(PAIRING, 0))
    }

    @Synchronized
    fun pair(context: Context, receiver: YamahaDiscovery.Receiver) {
        val preferences = preferences(context)
        preferences.edit().putString(HOST, receiver.host).putString(SERIAL, receiver.serial)
            .putBoolean(ENABLED, true).putInt(PAIRING, preferences.getInt(PAIRING, 0) + 1).apply()
    }

    @Synchronized
    fun disable(context: Context) {
        preferences(context).edit().putBoolean(ENABLED, false).apply()
    }

    @Synchronized
    fun remember(context: Context, pairing: Int, host: String, serial: String): Boolean {
        val current = selection(context) ?: return false
        if (current.pairing != pairing || (current.serial != null && current.serial != serial)) return false
        preferences(context).edit().putString(HOST, host).putString(SERIAL, serial).apply()
        return true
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
