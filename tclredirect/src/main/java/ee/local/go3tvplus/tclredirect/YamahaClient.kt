package ee.local.go3tvplus.tclredirect

import android.util.Xml
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

internal class YamahaClient(host: String) {
    init {
        require(YamahaSettings.isPrivateIpv4(host))
    }

    private val endpoint = URL("http://$host/YamahaRemoteControl/ctrl")

    data class Status(val on: Boolean, val input: String, val volume: Int?, val muted: Boolean?)

    fun serial(): String {
        val info = request("GET", "<System><Config>GetParam</Config></System>")
        val serial = info.serial
        if (info.code != "0" || info.model != "R-N301" || serial.isNullOrBlank()) {
            throw IOException("The address did not identify a Yamaha R-N301")
        }
        return serial
    }

    fun status(): Status {
        val response = request("GET", "<Main_Zone><Basic_Status>GetParam</Basic_Status></Main_Zone>")
        if (response.code != "0") throw IOException("Yamaha status request failed (RC=${response.code})")
        val on = when (response.power) {
            "On" -> true
            "Standby" -> false
            else -> throw IOException("Yamaha did not report its power state (RC=${response.code})")
        }
        val input = response.input ?: throw IOException("Yamaha did not report its input")
        val muted = when (response.mute) {
            "On" -> true
            "Off" -> false
            else -> null
        }
        return Status(on, input, response.volume?.takeIf { it in 0..100 }, muted)
    }

    fun power(on: Boolean) = put(
        "<System><Power_Control><Power>${if (on) "On" else "Standby"}</Power></Power_Control></System>",
    )

    fun selectInput(input: String): Boolean {
        require(input in INPUTS) { "Unrecognized Yamaha R-N301 input" }
        return put("<Main_Zone><Input><Input_Sel>$input</Input_Sel></Input></Main_Zone>")
    }

    fun volume(level: Int) = put(
        "<Main_Zone><Volume><Lvl><Val>$level</Val><Exp>0</Exp><Unit></Unit></Lvl></Volume></Main_Zone>",
    )

    fun mute(muted: Boolean) =
        put("<Main_Zone><Volume><Mute>${if (muted) "On" else "Off"}</Mute></Volume></Main_Zone>")

    private fun put(body: String): Boolean {
        return when (val code = request("PUT", body).code) {
            "0" -> true
            "4" -> false // Standby, including while the receiver is starting up.
            else -> throw IOException("Yamaha refused command (RC=$code)")
        }
    }

    private data class Response(
        var code: String? = null,
        var power: String? = null,
        var input: String? = null,
        var volume: Int? = null,
        var mute: String? = null,
        var model: String? = null,
        var serial: String? = null,
    )

    private fun request(command: String, body: String): Response {
        val connection = endpoint.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 650
            connection.readTimeout = 1200
            connection.doOutput = true
            connection.setRequestProperty("Connection", "close")
            connection.setRequestProperty("Content-Type", "text/xml; charset=UTF-8")
            val payload = "<YAMAHA_AV cmd=\"$command\">$body</YAMAHA_AV>".toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(payload.size)
            connection.outputStream.use { it.write(payload) }
            val response = Response()
            connection.inputStream.use { stream ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
                parser.setInput(stream, null)
                val path = mutableListOf<String>()
                while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                    when (parser.eventType) {
                        XmlPullParser.START_TAG -> {
                            path.add(parser.name)
                            if (path.size == 1 && parser.name == "YAMAHA_AV") {
                                response.code = parser.getAttributeValue(null, "RC")
                            }
                        }
                        XmlPullParser.END_TAG -> path.removeAt(path.lastIndex)
                        XmlPullParser.TEXT -> when (path) {
                            POWER_PATH -> response.power = parser.text.trim()
                            INPUT_PATH -> response.input = parser.text.trim()
                            VOLUME_PATH -> response.volume = parser.text.trim().toIntOrNull()
                            MUTE_PATH -> response.mute = parser.text.trim()
                            MODEL_PATH -> response.model = parser.text.trim()
                            SERIAL_PATH -> response.serial = parser.text.trim()
                        }
                    }
                    parser.next()
                }
            }
            if (response.code == null) throw IOException("Invalid Yamaha response")
            return response
        } catch (error: XmlPullParserException) {
            throw IOException("Invalid Yamaha XML", error)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val INPUTS = setOf("OPTICAL", "COAXIAL", "CD", "LINE1", "LINE2", "LINE3", "TUNER",
            "NET RADIO", "SERVER", "AirPlay", "Spotify", "Pandora")
        val BASIC_STATUS = listOf("YAMAHA_AV", "Main_Zone", "Basic_Status")
        val POWER_PATH = BASIC_STATUS + listOf("Power_Control", "Power")
        val INPUT_PATH = BASIC_STATUS + listOf("Input", "Input_Sel")
        val VOLUME_PATH = BASIC_STATUS + listOf("Volume", "Lvl", "Val")
        val MUTE_PATH = BASIC_STATUS + listOf("Volume", "Mute")
        val MODEL_PATH = listOf("YAMAHA_AV", "System", "Config", "Model_Name")
        val SERIAL_PATH = listOf("YAMAHA_AV", "System", "Config", "System_ID")
    }
}
