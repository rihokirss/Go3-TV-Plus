package ee.local.go3tvplus.data

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ee.local.go3tvplus.TvApplication
import ee.local.go3tvplus.data.local.AppDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/** Opt-in cold-cache measurement: real read-only EPG calls, isolated DB, never starts a stream. */
@RunWith(AndroidJUnit4::class)
class GuideAccountDeviceTest {
    @Test fun todayIsPublishedBeforeTheRealMultiDayDownloadFinishes(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runAccountGuideBenchmark") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val container = (context.applicationContext as TvApplication).container
        val profile = container.preferences.selectedProfile()
        assumeTrue(profile != null)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val repository = TvRepository(Go3HttpGateway(context), container.auth, db, scope)
        try {
            val started = System.nanoTime()
            withTimeout(180_000) { repository.refresh(profile!!) }
            val todayMs = (System.nanoTime() - started) / 1_000_000
            val midnight = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()
            val rows = withTimeout(5000) { repository.programs.first { it.isNotEmpty() } }
            assertTrue(rows.any { it.endsAt.isAfter(midnight) })
            assertEquals(GuidePhase.OTHER_DAYS, repository.guideState.value.phase)
            Log.i("Go3GuideBenchmark", "TODAY_READY ${todayMs}ms, ${rows.size} programmes; background still loading")
            val done = withTimeout(300_000) { repository.guideState.first { !it.loading } }
            assertEquals(GuidePhase.READY, done.phase)
            Log.i("Go3GuideBenchmark", "ALL_DAYS_READY ${(System.nanoTime() - started) / 1_000_000}ms")
        } finally { scope.coroutineContext[Job]?.cancelAndJoin(); db.close() }
    }
}
