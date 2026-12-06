package ee.local.go3tvplus.tclredirect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class YamahaBridge(private val context: Context, selection: YamahaSettings.Selection) : Closeable {
    val pairing = selection.pairing
    private val receiver = YamahaConnection(context, selection)
    private val sony = SonyAudioClient()
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val commands = Executors.newSingleThreadScheduledExecutor()
    private val listener = Thread(::listenToSony, "Sony audio control")
    private val lock = Any()

    @Volatile private var closed = false
    @Volatile private var target: PowerTarget? = null
    private var sonySocket: Socket? = null
    private var audioBatch: Any? = null
    private var sonyVolume: Int? = null
    private var sonyMuted: Boolean? = null
    private var pendingVolume: Int? = null
    private var pendingMute: Boolean? = null
    private var wakingReceiverUntil = 0L
    private var previousYamahaStatus: YamahaClient.Status? = null

    private class PowerTarget(val on: Boolean, val audioProbeAt: Long)

    private val screenEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> powerChanged(true)
                Intent.ACTION_SCREEN_OFF -> powerChanged(false)
            }
        }
    }

    fun start() {
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(screenEvents, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(screenEvents, filter)
        }
        listener.start()
        commands.scheduleWithFixedDelay({
            if (!closed && target?.on == true && powerManager.isInteractive) {
                try {
                    receiver.resolve()
                } catch (error: IOException) {
                    Log.d(TAG, "Waiting for paired Yamaha: ${error.message}")
                }
            }
        }, 20, 30, TimeUnit.SECONDS)
    }

    override fun close() {
        context.unregisterReceiver(screenEvents)
        synchronized(lock) {
            closed = true
            sonySocket?.let { runCatching { it.close() } }
            commands.shutdownNow()
        }
        listener.interrupt()
    }

    private fun listenToSony() {
        while (!closed) {
            try {
                Socket().use { socket ->
                    synchronized(lock) {
                        if (closed) return
                        sonySocket = socket
                        resetAudio()
                    }
                    socket.connect(InetSocketAddress("127.0.0.1", 20060), 1000)
                    socket.soTimeout = 1500
                    val reader = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
                    val output = socket.getOutputStream()
                    var externalSpeakers = false
                    var nextOutputCheck = 0L
                    var nextAudioPoll = 0L
                    fun handle(line: String) {
                        // The wire frame is 24 bytes including the LF removed by readLine().
                        if (line.length != 23 || !line.startsWith("*S")) return
                        val value = line.substring(7).toIntOrNull() ?: return
                        val notification = line[2] == 'N'
                        when (line.substring(3, 7)) {
                            "POWR" -> if (value in 0..1) {
                                if (value == 0 || powerManager.isInteractive) {
                                    powerChanged(value == 1, initial = !notification)
                                }
                            }
                            "VOLU" -> if (!externalSpeakers && value in 0..100) {
                                sonyAudio(volume = value, initial = !notification)
                            }
                            "AMUT" -> if (!externalSpeakers && value in 0..1) {
                                sonyAudio(mute = value == 1, initial = !notification)
                            }
                        }
                    }
                    fun query(code: String) {
                        output.write("*SE${code}################\n".toByteArray(Charsets.US_ASCII))
                        do {
                            val line = readSonyLine(reader)
                            handle(line)
                        } while (!line.startsWith("*SA$code"))
                    }
                    // This BRAVIA answers correctly when requests are sent one at a time.
                    query("POWR")
                    query("AMUT")
                    query("VOLU")
                    Log.i(TAG, "Listening for Sony power and audio changes")
                    while (!closed) {
                        val change = target
                        val now = SystemClock.elapsedRealtime()
                        if (change?.on == true && powerManager.isInteractive && now >= change.audioProbeAt) {
                            if (now >= nextOutputCheck) {
                                nextOutputCheck = now + 3000
                                sony.usesExternalSpeakers()?.let { external ->
                                    if (external != externalSpeakers) {
                                        externalSpeakers = external
                                        synchronized(lock) { resetAudio() }
                                    }
                                }
                            }
                            if (externalSpeakers && now >= nextAudioPoll) {
                                // In Audio System mode the BRAVIA still updates its volume state,
                                // but its Simple IP connection stops publishing audio changes.
                                nextAudioPoll = now + 250
                                sony.sample()?.let {
                                    sonyAudio(it.volume.takeUnless { _ -> it.muted }, it.muted, initial = false)
                                }
                            }
                        } else {
                            nextOutputCheck = 0L
                        }
                        if (!externalSpeakers && audioNeedsBaseline()) {
                            socket.soTimeout = 1500
                            query("AMUT")
                            query("VOLU")
                        }
                        socket.soTimeout = if (externalSpeakers && change?.on == true) 250 else 500
                        try {
                            handle(readSonyLine(reader))
                        } catch (_: SocketTimeoutException) {
                            // Check whether a wake transition needs a fresh baseline.
                        }
                    }
                }
            } catch (error: IOException) {
                if (!closed) Log.d(TAG, "Sony connection interrupted: ${error.message}")
            }
            try {
                Thread.sleep(1000)
            } catch (_: InterruptedException) {
                return
            }
        }
    }

    private fun readSonyLine(reader: BufferedReader): String =
        reader.readLine() ?: throw IOException("Sony closed the connection")

    private fun powerChanged(on: Boolean, initial: Boolean = false) {
        synchronized(lock) {
            if (closed || target?.on == on) return
            val firstReading = initial && target == null
            val now = SystemClock.elapsedRealtime()
            val probeAt = if (firstReading) now else now + 1800
            val next = PowerTarget(on, probeAt)
            target = next
            resetAudio()
            if (firstReading && !on) return
            val wakeLock = if (on) null else {
                powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Go3Air:YamahaStandby").apply {
                    acquire(6500)
                }
            }
            commands.execute {
                try {
                    if (isCurrent(next)) {
                        val yamaha = receiver.resolve()
                        if (isCurrent(next)) {
                            if (on) wakeReceiver(yamaha, next, firstReading) else standbyReceiver(yamaha, next)
                        }
                    }
                } catch (error: Exception) {
                    if (!closed) Log.w(TAG, "Yamaha power change failed", error)
                } finally {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
            }
        }
    }

    private fun isCurrent(change: PowerTarget) = !closed && target === change

    private fun wakeReceiver(yamaha: YamahaClient, change: PowerTarget, firstReading: Boolean) {
        var status = yamaha.status()
        if (!isCurrent(change) || firstReading && status.on) return
        if (status.input != OPTICAL) previousYamahaStatus = status
        if (!status.on) {
            if (!yamaha.power(true)) throw IOException("Yamaha refused network wake")
            wakingReceiverUntil = SystemClock.elapsedRealtime() + 4500
        }
        val deadline = SystemClock.elapsedRealtime() + 3000
        do {
            if (!isCurrent(change)) return
            if (status.on) {
                if (status.input == OPTICAL) {
                    wakingReceiverUntil = 0
                    return
                }
                if (yamaha.selectInput(OPTICAL)) {
                    status = yamaha.status()
                    if (status.on && status.input == OPTICAL) {
                        wakingReceiverUntil = 0
                        Log.i(TAG, "Yamaha on Optical")
                        return
                    }
                }
            }
            Thread.sleep(175)
            if (!isCurrent(change)) return
            status = yamaha.status()
        } while (SystemClock.elapsedRealtime() < deadline)
        throw IOException("Yamaha did not switch to Optical")
    }

    private fun standbyReceiver(yamaha: YamahaClient, change: PowerTarget) {
        val status = yamaha.status()
        if (!isCurrent(change)) return
        val previous = previousYamahaStatus
        previousYamahaStatus = null
        val wakingReceiver = SystemClock.elapsedRealtime() < wakingReceiverUntil
        wakingReceiverUntil = 0
        if (!status.on || (status.input != OPTICAL && !wakingReceiver)) return
        try {
            if (previous != null && previous.input != status.input && isCurrent(change)) {
                restoreInput(yamaha, change, previous)
            }
        } finally {
            if (isCurrent(change) && previous?.on != true && yamaha.power(false)) {
                Log.i(TAG, "Yamaha standby requested")
            }
        }
    }

    private fun restoreInput(yamaha: YamahaClient, change: PowerTarget, previous: YamahaClient.Status) {
        val deadline = SystemClock.elapsedRealtime() + 1800
        var accepted = false
        do {
            if (!isCurrent(change)) return
            if (!accepted) accepted = yamaha.selectInput(previous.input)
            if (accepted) {
                val restored = yamaha.status()
                if (restored.input == previous.input) {
                    if (previous.muted != null && previous.muted != restored.muted && isCurrent(change)) {
                        yamaha.mute(previous.muted)
                    }
                    Log.i(TAG, "Yamaha input restored")
                    return
                }
            }
            Thread.sleep(150)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw IOException("Yamaha did not restore its previous input")
    }

    private fun resetAudio() {
        audioBatch = null
        sonyVolume = null
        sonyMuted = null
        pendingVolume = null
        pendingMute = null
    }

    private fun audioNeedsBaseline(): Boolean = synchronized(lock) {
        val change = target ?: return@synchronized false
        change.on && powerManager.isInteractive &&
            SystemClock.elapsedRealtime() in change.audioProbeAt..(change.audioProbeAt + 4000) &&
            (sonyMuted == null || sonyVolume == null && pendingVolume == null)
    }

    private fun sonyAudio(volume: Int? = null, mute: Boolean? = null, initial: Boolean) {
        synchronized(lock) {
            val change = target ?: return
            if (closed || !change.on || !powerManager.isInteractive) return
            // A wake transition can report zero before the saved speaker level is restored.
            if (volume == 0 && sonyVolume == null && SystemClock.elapsedRealtime() < change.audioProbeAt) return
            if (initial) {
                if (volume != null && sonyVolume == null) sonyVolume = volume
                if (mute != null && sonyMuted == null) sonyMuted = mute
                return
            }
            if (audioBatch == null && (volume == null || volume == sonyVolume) &&
                (mute == null || mute == sonyMuted)
            ) return
            if (volume != null) pendingVolume = volume
            if (mute != null) pendingMute = mute
            if (audioBatch != null) return
            val batch = Any()
            audioBatch = batch
            // Sony sends volume zero just before the separate mute notification.
            commands.schedule({ applyAudio(change, batch) }, 100, TimeUnit.MILLISECONDS)
        }
    }

    private fun applyAudio(change: PowerTarget, batch: Any) {
        val delta: Int
        val mute: Boolean?
        synchronized(lock) {
            if (audioBatch !== batch) return
            audioBatch = null
            val volume = pendingVolume
            val previousVolume = sonyVolume
            val previousMute = sonyMuted
            sonyMuted = pendingMute ?: previousMute
            if (volume != null && sonyMuted != true) sonyVolume = volume
            delta = if (volume != null && previousVolume != null && previousMute != true && sonyMuted != true) {
                volume - previousVolume
            } else {
                0
            }
            mute = pendingMute?.takeIf { previousMute != null && it != previousMute }
            pendingVolume = null
            pendingMute = null
        }
        if (!change.on || !isCurrent(change) || delta == 0 && mute == null) return
        try {
            val yamaha = receiver.resolve()
            if (!isCurrent(change)) return
            val status = yamaha.status()
            if (!isCurrent(change) || !status.on || status.input != OPTICAL) return
            val volume = status.volume
            if (delta != 0 && volume != null) {
                val newVolume = (volume + delta).coerceIn(0, 100)
                if (volume != newVolume) yamaha.volume(newVolume)
            }
            if (mute != null && isCurrent(change)) yamaha.mute(mute)
        } catch (error: Exception) {
            if (!closed) Log.w(TAG, "Yamaha audio change failed", error)
        }
    }

    private companion object {
        const val TAG = "SonyYamahaBridge"
        const val OPTICAL = "OPTICAL"
    }
}
