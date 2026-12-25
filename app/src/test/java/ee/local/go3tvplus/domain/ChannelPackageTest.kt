package ee.local.go3tvplus.domain

import org.junit.Assert.*
import org.junit.Test

class ChannelPackageTest {
    private val channels = listOf("open", "timed", "locked", "new").map { Channel(it, it) }
    private val filter = ChannelPackage(true, 1000, ChannelPackage.deadlines(
        setOf("open", "timed", "locked"), mapOf("open" to null, "timed" to 2000L, "movie" to null),
    ))

    @Test fun rightsAreLimitedToChannelsAndRespectExpiry() {
        assertFalse("movie" in filter.until)
        assertEquals(listOf(true, true, false, true), filter.applyTo(channels, 1999).map { it.entitled })
        assertEquals(listOf(true, false, false, true), filter.applyTo(channels, 2000).map { it.entitled })
        assertEquals(channels.map { it.id }, filter.applyTo(channels, 2000).map { it.id })
    }

    @Test fun staleOrFutureSnapshotDoesNotHideChannels() {
        assertEquals(channels, filter.applyTo(channels, 999))
        assertEquals(channels, filter.applyTo(channels, 1000 + 6 * 3600_000L))
    }
}
