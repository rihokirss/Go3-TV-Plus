package ee.local.go3tvplus.tclredirect

import android.content.Context
import android.os.SystemClock
import android.util.Log
import java.io.IOException

/** Accessed only from the bridge's command executor. */
internal class YamahaConnection(
    private val context: Context,
    selection: YamahaSettings.Selection,
) {
    private val pairing = selection.pairing
    private var host = selection.host
    private var serial = selection.serial
    private var nextSearch = 0L

    fun resolve(): YamahaClient {
        val selection = YamahaSettings.selection(context)
        if (selection?.pairing != pairing) throw IOException("Yamaha selection changed")
        val now = SystemClock.elapsedRealtime()
        if (now < nextSearch) throw IOException("The paired Yamaha is unavailable")
        val client = YamahaClient(host)
        val reported = try {
            client.serial()
        } catch (_: IOException) {
            null
        }
        val expected = serial
        if (reported != null && (expected == null || reported == expected)) {
            if (expected == null) remember(host, reported)
            return client
        }
        nextSearch = now + 5000
        if (expected == null) throw IOException("Select the Yamaha in setup to identify the receiver")
        val receiver = YamahaDiscovery.find(context, expected).firstOrNull()
            ?: throw IOException("The paired Yamaha did not answer discovery")
        remember(receiver.host, receiver.serial)
        Log.i("SonyYamahaBridge", "Rediscovered the paired Yamaha")
        return YamahaClient(receiver.host)
    }

    private fun remember(address: String, identity: String) {
        if (!YamahaSettings.remember(context, pairing, address, identity)) {
            throw IOException("Yamaha selection changed")
        }
        host = address
        serial = identity
        nextSearch = 0
    }
}
