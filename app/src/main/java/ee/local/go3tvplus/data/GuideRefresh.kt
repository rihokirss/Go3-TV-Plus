package ee.local.go3tvplus.data

import ee.local.go3tvplus.domain.Program
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.coroutineContext

data class GuideWindow(val from: Instant, val until: Instant) {
    init { require(until.isAfter(from)) }
}

enum class GuidePhase { NOT_STARTED, TODAY, OTHER_DAYS, READY, FAILED }

data class GuideLoadState(
    val phase: GuidePhase = GuidePhase.NOT_STARTED,
    val loadedWindows: List<GuideWindow> = emptyList(),
    val lastCompletedAt: Instant? = null,
    val failure: Exception? = null,
) {
    val loading: Boolean get() = phase == GuidePhase.TODAY || phase == GuidePhase.OTHER_DAYS

    /** Adjacent completed requests together can cover a four-hour view crossing midnight. */
    fun covers(from: Instant, until: Instant): Boolean {
        var coveredUntil = from
        for (window in loadedWindows.sortedBy(GuideWindow::from)) {
            if (window.from.isAfter(coveredUntil)) break
            if (window.until.isAfter(coveredUntil)) coveredUntil = window.until
            if (!coveredUntil.isBefore(until)) return true
        }
        return false
    }
}

internal fun guideWindows(now: Instant, zone: ZoneId, needsHistory: Boolean): List<GuideWindow> {
    val date = now.atZone(zone).toLocalDate()
    val today = date.atStartOfDay(zone).toInstant()
    val tomorrow = date.plusDays(1).atStartOfDay(zone).toInstant()
    return listOf(
        GuideWindow(today, tomorrow),
        GuideWindow(tomorrow, now.plus(Duration.ofDays(2))),
        GuideWindow(date.minusDays(if (needsHistory) 7 else 1).atStartOfDay(zone).toInstant(), today),
    )
}

internal data class GuideWindowTiming(val window: GuideWindow, val rows: Int, val downloadMs: Long, val storeMs: Long)

/**
 * Publishes today's schedule before fetching adjacent days. One application-owned job survives
 * a caller leaving the player, while switching profiles cancels and joins the old writer first.
 * A failed background request never discards already published windows.
 */
internal class GuideRefresh(
    private val scope: CoroutineScope,
    private val needsHistory: suspend (Instant) -> Boolean,
    private val load: suspend (String, GuideWindow) -> List<Program>,
    private val store: suspend (GuideWindow, List<Program>) -> Unit,
    private val clock: Clock = Clock.systemUTC(),
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val onStored: (GuideWindowTiming) -> Unit = {},
) {
    private data class Active(val profile: String, val todayReady: CompletableDeferred<Unit>, val job: Job)
    private val mutex = Mutex()
    private var active: Active? = null
    private val mutableState = MutableStateFlow(GuideLoadState())
    val state = mutableState.asStateFlow()

    suspend fun prepareProfile(profile: String) = mutex.withLock {
        if (active?.profile != profile) {
            active?.job?.cancelAndJoin()
            active = null
            mutableState.value = GuideLoadState()
        }
    }

    suspend fun refresh(profile: String) {
        val ready = mutex.withLock {
            active?.takeIf { it.profile == profile && it.job.isActive }?.todayReady ?: run {
                active?.job?.cancelAndJoin()
                val todayReady = CompletableDeferred<Unit>()
                val previousCompletion = if (active?.profile == profile) mutableState.value.lastCompletedAt else null
                val job = scope.launch(start = CoroutineStart.LAZY) { refreshWindows(profile, todayReady, previousCompletion) }
                active = Active(profile, todayReady, job)
                job.start()
                todayReady
            }
        }
        ready.await()
    }

    private suspend fun refreshWindows(profile: String, todayReady: CompletableDeferred<Unit>, previousCompletion: Instant?) {
        mutableState.value = GuideLoadState(phase = GuidePhase.TODAY, lastCompletedAt = previousCompletion)
        try {
            val now = clock.instant()
            val windows = guideWindows(now, zone(), needsHistory(now))
            windows.forEachIndexed { index, window ->
                val started = System.nanoTime()
                val programs = load(profile, window)
                coroutineContext.ensureActive()
                val downloaded = System.nanoTime()
                store(window, programs)
                val stored = System.nanoTime()
                onStored(GuideWindowTiming(window, programs.size, (downloaded - started) / 1_000_000, (stored - downloaded) / 1_000_000))
                mutableState.value = mutableState.value.copy(
                    phase = GuidePhase.OTHER_DAYS,
                    loadedWindows = mutableState.value.loadedWindows + window,
                )
                if (index == 0) todayReady.complete(Unit)
            }
            mutableState.value = mutableState.value.copy(phase = GuidePhase.READY, lastCompletedAt = clock.instant())
        } catch (cancelled: CancellationException) {
            todayReady.cancel(cancelled)
            throw cancelled
        } catch (error: Exception) {
            mutableState.value = mutableState.value.copy(phase = GuidePhase.FAILED, failure = error)
            todayReady.completeExceptionally(error)
        }
    }
}
