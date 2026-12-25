package ee.local.go3tvplus.data

import android.util.Log
import androidx.room.withTransaction
import ee.local.go3tvplus.data.local.AppDatabase
import ee.local.go3tvplus.data.local.toDomain
import ee.local.go3tvplus.data.local.toEntity
import ee.local.go3tvplus.domain.Channel
import ee.local.go3tvplus.domain.Go3Failure
import ee.local.go3tvplus.domain.Go3Gateway
import ee.local.go3tvplus.domain.PlaybackTicket
import ee.local.go3tvplus.domain.Profile
import ee.local.go3tvplus.domain.Program
import ee.local.go3tvplus.domain.ProgramWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** Go3 andmete vahemälu: kanalid ja saatekava Roomis, piletid otse teenusest. */
class TvRepository(
    private val gateway: Go3Gateway,
    private val auth: AuthCoordinator,
    private val database: AppDatabase,
    scope: CoroutineScope,
) {
    private val dao get() = database.tvDao()
    private val guideRefresh = GuideRefresh(
        scope = scope,
        needsHistory = ::needsGuideHistory,
        load = { profile, window -> loadPrograms(profile, window) },
        store = ::storePrograms,
        onStored = { timing ->
            Log.i("Go3Guide", "${timing.window.from}..${timing.window.until}: ${timing.rows} programmes, download=${timing.downloadMs}ms, store=${timing.storeMs}ms")
        },
    )
    val guideState = guideRefresh.state
    val channels: Flow<List<Channel>> = dao.observeChannels().distinctUntilChanged().map { rows -> rows.map { it.toDomain() } }
    val programs: Flow<List<Program>> = dao.observePrograms()
        .distinctUntilChanged()
        .map { rows -> ProgramWindow.deduplicateSchedule(rows.map { it.toDomain() }) }
        .flowOn(Dispatchers.Default)

    suspend fun profiles(): List<Profile> = gateway.profiles(auth.accessToken())

    suspend fun channelRights(profileId: String, ids: Set<String>) = withContext(Dispatchers.IO) {
        gateway.channelRights(auth.accessToken(), profileId, ids)
    }

    suspend fun refresh(profileId: String, onChannels: (List<Channel>) -> Unit = {}) {
        guideRefresh.prepareProfile(profileId)
        val token = auth.accessToken()
        val freshChannels = try {
            withTransientRetry(listOf(1_000L, 3_000L, 7_000L)) {
                withContext(Dispatchers.Default) {
                    gateway.channels(token, profileId)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw Go3Failure.Unavailable("Kanalite laadimine: ${error.message ?: "tundmatu viga"}", error)
        }
        database.withTransaction {
            dao.clearChannels()
            dao.replaceChannels(freshChannels.mapIndexed { index, channel -> channel.toEntity(index) })
        }
        onChannels(freshChannels)
        refreshPrograms(profileId)
    }

    /** Returns as soon as today is stored; the remaining windows are owned by the app scope. */
    suspend fun refreshPrograms(profileId: String) = guideRefresh.refresh(profileId)

    private suspend fun needsGuideHistory(now: Instant): Boolean {
        // Check all retained UTC dates, rather than mistaking a partial today-only load for
        // a populated history. Missing days after downtime or cancellation get backfilled too.
        val today = now.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant()
        return dao.countProgramDaysWithIdentityMetadata(today.minus(Duration.ofDays(7)).toEpochMilli(), today.toEpochMilli()) < 7
    }

    private suspend fun loadPrograms(profileId: String, window: GuideWindow): List<Program> {
        return try {
            withTransientRetry(listOf(5_000L, 10_000L)) {
                withContext(Dispatchers.Default) { gateway.programs(auth.accessToken(), profileId, window.from, window.until) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw Go3Failure.Unavailable("Telekava laadimine: ${error.message ?: "tundmatu viga"}", error)
        }
    }

    private suspend fun storePrograms(window: GuideWindow, programs: List<Program>) {
        database.withTransaction {
            // An unexpectedly empty service response must not erase a usable cached schedule.
            if (programs.isNotEmpty()) {
                dao.deleteProgramsOverlapping(window.from.toEpochMilli(), window.until.toEpochMilli())
                dao.replacePrograms(programs.map(Program::toEntity))
            }
            dao.prunePrograms(Instant.now().minus(RETENTION).toEpochMilli())
        }
    }

    /** Refresh only the selected schedule slot when Go3 has assigned its recording ID after broadcast start. */
    suspend fun refreshProgramSlot(profileId: String, program: Program): List<Program> {
        val token = auth.accessToken()
        val freshPrograms = try {
            withTransientRetry(listOf(1_000L, 3_000L)) {
                withContext(Dispatchers.Default) {
                    gateway.programs(
                        token,
                        profileId,
                        program.startsAt.minus(Duration.ofMinutes(15)),
                        program.endsAt.plus(Duration.ofMinutes(15)),
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw Go3Failure.Unavailable("Saate andmete uuendamine: ${error.message ?: "tundmatu viga"}", error)
        }
        database.withTransaction {
            dao.deleteProgramSlot(program.channelId, program.startsAt.toEpochMilli(), program.endsAt.toEpochMilli())
            dao.replacePrograms(freshPrograms.map(Program::toEntity))
        }
        return freshPrograms
    }

    private suspend fun <T> withTransientRetry(
        retryDelaysMs: List<Long>,
        block: suspend () -> T,
    ): T {
        var lastError: Go3Failure.Unavailable? = null
        repeat(retryDelaysMs.size + 1) { attempt ->
            try {
                return block()
            } catch (error: Go3Failure.Unavailable) {
                lastError = error
                retryDelaysMs.getOrNull(attempt)?.let { delay(it) }
            }
        }
        throw lastError ?: Go3Failure.Unavailable("Go3 ühendus ebaõnnestus")
    }

    suspend fun liveTicket(profileId: String, channelId: String): PlaybackTicket =
        gateway.liveTicket(auth.accessToken(), profileId, channelId)

    suspend fun catchupTicket(profileId: String, programId: String): PlaybackTicket =
        gateway.catchupTicket(auth.accessToken(), profileId, programId)

    suspend fun closePlayback(sessionId: String?) {
        if (sessionId == null) return
        runCatching { gateway.closePlayback(auth.accessToken(), sessionId) }
    }

    suspend fun prolongPlayback(sessionId: String) = gateway.prolongPlayback(auth.accessToken(), sessionId)

    private companion object {
        val RETENTION: Duration = Duration.ofDays(8)
    }
}
