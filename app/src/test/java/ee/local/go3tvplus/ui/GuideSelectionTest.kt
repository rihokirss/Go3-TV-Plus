package ee.local.go3tvplus.ui

import ee.local.go3tvplus.domain.Channel
import ee.local.go3tvplus.domain.Program
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class GuideSelectionTest {
    private val now = Instant.parse("2026-11-28T10:00:00Z")
    private val cached = Program("old", "channel", "Vana saade", null, now.minusSeconds(86400), now.minusSeconds(82800), true)
    private val state = TvUiState(
        overlay = Overlay.GUIDE, channels = listOf(Channel("channel", "ETV")),
        guideAnchor = now, guideWindowStart = now.minusSeconds(1800),
        programsByChannel = mapOf("channel" to listOf(cached)),
    )

    @Test fun staleCachedSelectionOutsideTheVisibleWindowIsNotPreservedOnRefresh() {
        assertNull(state.selectedScheduleProgram)
    }

    @Test fun selectedOverlappingProgrammeSurvivesAnUnrelatedHistoryUpdate() {
        val programme = cached.copy(id = "current", startsAt = now.minusSeconds(7200), endsAt = now.plusSeconds(600))
        assertEquals(programme, state.copy(programsByChannel = mapOf("channel" to listOf(programme))).selectedScheduleProgram)
    }
}
