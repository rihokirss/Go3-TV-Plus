package ee.local.go3tvplus.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ee.local.go3tvplus.data.local.AppDatabase
import ee.local.go3tvplus.data.local.toEntity
import ee.local.go3tvplus.domain.AuthTokens
import ee.local.go3tvplus.domain.Go3Gateway
import ee.local.go3tvplus.domain.Program
import ee.local.go3tvplus.domain.TokenStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId

/** Isolated in-memory cache and fake gateway: no real Go3 account or playback session is used. */
@RunWith(AndroidJUnit4::class)
class GuideRepositoryDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val tokens = object : TokenStore {
        override fun load() = AuthTokens("test-token")
        override fun save(tokens: AuthTokens) = Unit
        override fun clear() = Unit
    }

    @Test fun todayIsObservableBeforeBackgroundFailureAndCachedProgrammesSurvive() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val background = CompletableDeferred<Unit>()
        var calls = 0
        val now = Instant.now()
        val cached = Program("cached", "other", "Vahemälus", null, now.minusSeconds(600), now.plusSeconds(600), true)
        val gateway = object : Go3Gateway by DemoGo3Gateway() {
            override suspend fun programs(accessToken: String, profileId: String, from: Instant, until: Instant): List<Program> {
                if (++calls > 1) { background.await(); throw IOException("test offline") }
                return listOf(cached.copy(id = "fresh", channelId = "channel", title = "Tänane kava"), cached)
            }
        }
        val repository = TvRepository(gateway, AuthCoordinator(gateway, tokens, scope), db, scope)
        try {
            db.tvDao().replacePrograms(listOf(cached.toEntity()))
            withTimeout(5000) { repository.refreshPrograms("profile") }
            val visible = withTimeout(5000) { repository.programs.first { rows -> rows.any { it.id == "fresh" } } }
            assertTrue(visible.any { it.id == "cached" })
            assertEquals(GuidePhase.OTHER_DAYS, repository.guideState.value.phase)
            background.complete(Unit)
            withTimeout(5000) { repository.guideState.first { it.phase == GuidePhase.FAILED } }
            assertTrue(repository.programs.first().any { it.id == "fresh" })
        } finally { scope.coroutineContext[Job]?.cancelAndJoin(); db.close() }
    }

    @Test fun emptyServiceResponseNeverErasesAnExistingSchedule() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val now = Instant.now()
        val cached = Program("cached", "channel", "Vahemälus", null, now.minusSeconds(600), now.plusSeconds(600), true)
        val gateway = object : Go3Gateway by DemoGo3Gateway() {
            override suspend fun programs(accessToken: String, profileId: String, from: Instant, until: Instant) = emptyList<Program>()
        }
        val repository = TvRepository(gateway, AuthCoordinator(gateway, tokens, scope), db, scope)
        try {
            db.tvDao().replacePrograms(listOf(cached.toEntity()))
            repository.refreshPrograms("profile")
            withTimeout(5000) { repository.guideState.first { it.phase == GuidePhase.READY } }
            assertEquals(listOf("cached"), repository.programs.first().map(Program::id))
        } finally { scope.coroutineContext[Job]?.cancelAndJoin(); db.close() }
    }

    @Test fun completeHistoryDoesNotCauseAnotherSevenDayBackfill() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val now = Instant.now()
        val midnight = now.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant()
        val windows = mutableListOf<GuideWindow>()
        val gateway = object : Go3Gateway by DemoGo3Gateway() {
            override suspend fun programs(accessToken: String, profileId: String, from: Instant, until: Instant): List<Program> {
                windows += GuideWindow(from, until)
                return emptyList()
            }
        }
        val repository = TvRepository(gateway, AuthCoordinator(gateway, tokens, scope), db, scope)
        try {
            val history = (1L..7L).map { day ->
                val start = midnight.minus(Duration.ofDays(day)).plusSeconds(3600)
                Program("day-$day", "channel", "Saade", null, start, start.plusSeconds(1800), true, epgProvider = "fixture").toEntity()
            }
            db.tvDao().replacePrograms(history)
            repository.refreshPrograms("profile")
            withTimeout(5000) { repository.guideState.first { it.phase == GuidePhase.READY } }
            assertEquals(3, windows.size)
            assertEquals(now.atZone(ZoneId.systemDefault()).toLocalDate().minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant(), windows.last().from)
        } finally { scope.coroutineContext[Job]?.cancelAndJoin(); db.close() }
    }
}
