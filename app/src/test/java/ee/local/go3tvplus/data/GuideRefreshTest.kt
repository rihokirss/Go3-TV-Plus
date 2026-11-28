package ee.local.go3tvplus.data

import ee.local.go3tvplus.domain.Program
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class GuideRefreshTest {
    private val now = Instant.parse("2026-11-28T10:00:00Z")
    private val zone = ZoneId.of("Europe/Tallinn")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private fun program(window: GuideWindow) = Program(
        window.from.toString(), "channel", "Saade", null, window.from, window.until, true,
    )

    @Test fun publishesTodayAndReturnsWhileOtherDaysAreStillBlocked() = runTest {
        val backgroundGate = CompletableDeferred<Unit>()
        val calls = mutableListOf<GuideWindow>()
        val stored = mutableListOf<GuideWindow>()
        val refresh = GuideRefresh(backgroundScope, { true }, { _, window ->
            calls += window
            if (calls.size > 1) backgroundGate.await()
            listOf(program(window))
        }, { window, _ -> stored += window }, clock, { zone })
        val caller = launch { refresh.refresh("profile") }
        runCurrent()
        assertTrue(caller.isCompleted)
        assertEquals(1, stored.size)
        assertEquals(Instant.parse("2026-11-27T22:00:00Z"), stored.single().from)
        assertEquals(GuidePhase.OTHER_DAYS, refresh.state.value.phase)
        assertNull(refresh.state.value.lastCompletedAt)
        backgroundGate.complete(Unit)
        runCurrent()
        assertEquals(3, stored.size)
        assertEquals(GuidePhase.READY, refresh.state.value.phase)
        assertEquals(now, refresh.state.value.lastCompletedAt)
    }

    @Test fun concurrentRefreshesShareTheSameNetworkWork() = runTest {
        val gate = CompletableDeferred<Unit>()
        var requests = 0
        val refresh = GuideRefresh(backgroundScope, { false }, { _, window ->
            requests++
            gate.await()
            listOf(program(window))
        }, { _, _ -> }, clock, { zone })
        val first = launch { refresh.refresh("profile") }
        val second = launch { refresh.refresh("profile") }
        runCurrent()
        assertEquals(1, requests)
        first.cancel()
        gate.complete(Unit)
        runCurrent()
        assertTrue(second.isCompleted)
        assertEquals(3, requests)
        assertEquals(GuidePhase.READY, refresh.state.value.phase)
    }

    @Test fun backgroundFailureKeepsTodayAndAllowsAnotherRefresh() = runTest {
        var offline = true
        val published = mutableListOf<Program>()
        val windows = guideWindows(now, zone, true)
        val refresh = GuideRefresh(backgroundScope, { true }, { _, window ->
            if (window != windows.first() && offline) throw IOException("offline")
            listOf(program(window))
        }, { _, programs -> published += programs }, clock, { zone })
        val caller = launch { refresh.refresh("profile") }
        runCurrent()
        assertTrue(caller.isCompleted)
        assertEquals(windows.first().from, published.single().startsAt)
        assertEquals(GuidePhase.FAILED, refresh.state.value.phase)
        assertEquals(1, refresh.state.value.loadedWindows.size)
        offline = false
        launch { refresh.refresh("profile") }
        runCurrent()
        assertEquals(GuidePhase.READY, refresh.state.value.phase)
    }

    @Test fun firstWindowFailureReachesTheCallerAndDoesNotPublishAnything() = runTest {
        val failure = IOException("offline")
        var caught: Exception? = null
        val refresh = GuideRefresh(backgroundScope, { true }, { _, _ -> throw failure },
            { _, _ -> fail("Failed download must not write to the cache") }, clock, { zone })
        launch { try { refresh.refresh("profile") } catch (error: Exception) { caught = error } }
        runCurrent()
        assertTrue(caught is IOException)
        assertEquals(failure.message, caught?.message)
        assertEquals(GuidePhase.FAILED, refresh.state.value.phase)
    }

    @Test fun profileChangeCancelsTheOldWriterBeforePublishingTheNewProfile() = runTest {
        val gate = CompletableDeferred<Unit>()
        val stored = mutableListOf<String>()
        var oldCalls = 0
        val refresh = GuideRefresh(backgroundScope, { true }, { profile, window ->
            if (profile == "old" && ++oldCalls > 1) gate.await()
            listOf(program(window).copy(title = profile))
        }, { _, rows -> stored += rows.single().title }, clock, { zone })
        launch { refresh.refresh("old") }
        runCurrent()
        assertEquals(listOf("old"), stored)
        launch { refresh.prepareProfile("new"); refresh.refresh("new") }
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("old", "new", "new", "new"), stored)
        assertEquals(GuidePhase.READY, refresh.state.value.phase)
    }

    @Test fun calendarDayHonoursDaylightSavingAndBackgroundDoesNotReloadToday() {
        for ((date, hours) in listOf("2026-03-29T10:00:00Z" to 23L, "2026-10-25T10:00:00Z" to 25L)) {
            val windows = guideWindows(Instant.parse(date), zone, true)
            assertEquals(hours, Duration.between(windows.first().from, windows.first().until).toHours())
            assertEquals(windows.first().until, windows[1].from)
            assertEquals(windows.first().from, windows[2].until)
        }
        for (at in listOf(now, Instant.parse("2026-10-25T21:30:00Z"))) {
            val normal = guideWindows(at, zone, false)
            assertEquals(at.atZone(zone).toLocalDate().minusDays(1).atStartOfDay(zone).toInstant(), normal.last().from)
            assertTrue(normal.last().until.isAfter(normal.last().from))
        }
    }

    @Test fun coverageCombinesAdjacentWindowsButDoesNotHideUnloadedGaps() {
        val today = guideWindows(now, zone, true).first()
        val tomorrow = GuideWindow(today.until, today.until.plus(Duration.ofDays(1)))
        val from = today.until.minus(Duration.ofHours(1))
        val until = today.until.plus(Duration.ofHours(3))
        assertFalse(GuideLoadState(loadedWindows = listOf(today)).covers(from, until))
        assertTrue(GuideLoadState(loadedWindows = listOf(tomorrow, today)).covers(from, until))
        assertFalse(GuideLoadState(loadedWindows = listOf(today, tomorrow.copy(from = tomorrow.from.plusSeconds(1)))).covers(from, until))
    }
}
