package ee.local.go3tvplus.tclredirect

import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class SonyAudioClient {
    data class Sample(val volume: Int, val muted: Boolean)

    fun usesExternalSpeakers(): Boolean? =
        request("getSoundSettings", "1.1", "[{\"target\":\"\"}]")?.find("target", "outputTerminal")
            ?.optString("currentValue")?.takeIf { it.isNotEmpty() }?.let { it == "audioSystem" }

    fun sample(): Sample? {
        val speaker = request("getVolumeInformation", "1.0", "[]")?.find("target", "speaker") ?: return null
        val volume = speaker.optInt("volume", -1)
        if (volume !in 0..100 || !speaker.has("mute")) return null
        return Sample(volume, speaker.optBoolean("mute"))
    }

    private fun JSONArray.find(key: String, value: String): JSONObject? {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            if (item.optString(key) == value) return item
        }
        return null
    }

    private fun request(method: String, version: String, params: String): JSONArray? {
        val connection = ENDPOINT.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 400
            connection.readTimeout = 500
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            val body = """{"method":"$method","version":"$version","params":$params,"id":1}"""
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val reply = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            reply.optJSONArray("result")?.optJSONArray(0)
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val ENDPOINT = URL("http://127.0.0.1/sony/audio")
    }
}
