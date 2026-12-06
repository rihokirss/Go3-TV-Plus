package ee.local.go3tvplus.tclredirect

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.SystemClock
import android.util.Xml
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.nio.ByteBuffer
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

internal object YamahaDiscovery {
    data class Receiver(val host: String, val serial: String, val name: String)

    fun find(context: Context, expectedSerial: String? = null): List<Receiver> {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val network = connectivity.activeNetwork ?: return emptyList()
        val link = connectivity.getLinkProperties(network)?.linkAddresses?.firstOrNull {
            it.address is Inet4Address && YamahaSettings.isPrivateIpv4(it.address.hostAddress.orEmpty())
        } ?: return emptyList()
        if (link.prefixLength !in 1..32) return emptyList()
        val localAddress = ByteBuffer.wrap(link.address.address).int
        val request = DatagramPacket(SEARCH, SEARCH.size, InetAddress.getByName("239.255.255.250"), 1900)
        val reply = DatagramPacket(ByteArray(2048), 2048)
        val seen = mutableSetOf<String>()
        val receivers = linkedMapOf<String, Receiver>()

        DatagramSocket(0, link.address).use { socket ->
            network.bindSocket(socket)
            socket.send(request)
            val deadline = SystemClock.elapsedRealtime() + 1800
            while (!Thread.currentThread().isInterrupted) {
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining <= 0 || seen.size >= 24) break
                socket.soTimeout = remaining.toInt()
                reply.length = reply.data.size
                try {
                    socket.receive(reply)
                } catch (_: SocketTimeoutException) {
                    break
                }
                val host = reply.address.hostAddress ?: continue
                if (reply.address !is Inet4Address || !YamahaSettings.isPrivateIpv4(host)) continue
                val senderAddress = ByteBuffer.wrap(reply.address.address).int
                if ((localAddress xor senderAddress) ushr (32 - link.prefixLength) != 0) continue
                val message = String(reply.data, reply.offset, reply.length, Charsets.US_ASCII)
                if (!isReceiverResponse(message, host) || !seen.add(host)) continue
                val receiver = readReceiver(network, host, expectedSerial) ?: continue
                if (expectedSerial != null) return listOf(receiver)
                receivers.putIfAbsent(receiver.serial, receiver)
            }
        }
        return receivers.values.sortedWith(compareBy(Receiver::name, Receiver::host))
    }

    private fun isReceiverResponse(message: String, host: String): Boolean {
        val lines = message.lineSequence().iterator()
        if (!lines.hasNext() || !lines.next().startsWith("HTTP/1.1 200 ")) return false
        val location = lines.asSequence().firstOrNull {
            it.substringBefore(':').equals("location", ignoreCase = true)
        }?.substringAfter(':')?.trim() ?: return false
        val uri = try {
            URI(location)
        } catch (_: URISyntaxException) {
            return false
        }
        return uri.scheme == "http" && uri.host == host && uri.port == 8080 &&
            uri.rawPath == DESCRIPTION && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null
    }

    private fun readReceiver(network: Network, host: String, expectedSerial: String?): Receiver? = try {
        val connection = network.openConnection(URL("http://$host:8080$DESCRIPTION"), Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 400
            connection.readTimeout = 500
            var name = ""
            var manufacturer = ""
            var model = ""
            var serial = ""
            connection.inputStream.use { stream ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
                parser.setInput(stream, null)
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG || parser.depth != 3) continue
                    when (parser.name) {
                        "friendlyName" -> name = parser.nextText().trim()
                        "manufacturer" -> manufacturer = parser.nextText().trim()
                        "modelName" -> model = parser.nextText().trim()
                        "serialNumber" -> serial = parser.nextText().trim()
                    }
                }
            }
            if (manufacturer == "Yamaha Corporation" && model == "R-N301" && serial.isNotEmpty() &&
                (expectedSerial == null || serial == expectedSerial) && YamahaClient(host).serial() == serial
            ) {
                Receiver(host, serial, name.ifBlank { model })
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        null
    } catch (_: XmlPullParserException) {
        null
    }

    private const val DESCRIPTION = "/MediaRenderer/desc.xml"
    private val SEARCH = (
        "M-SEARCH * HTTP/1.1\r\n" +
            "HOST: 239.255.255.250:1900\r\n" +
            "MAN: \"ssdp:discover\"\r\n" +
            "MX: 1\r\n" +
            "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
        ).toByteArray(Charsets.US_ASCII)
}
