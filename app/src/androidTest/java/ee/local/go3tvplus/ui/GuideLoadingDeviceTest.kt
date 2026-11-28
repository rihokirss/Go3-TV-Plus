package ee.local.go3tvplus.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.tv.material3.MaterialTheme
import ee.local.go3tvplus.data.GuideLoadState
import ee.local.go3tvplus.data.GuidePhase
import ee.local.go3tvplus.domain.Channel
import ee.local.go3tvplus.domain.Program
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class GuideLoadingDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loadingIsExplicitAndPublishedProgrammesRemainVisibleDuringBackgroundWork() {
        val now = Instant.now()
        val current = mutableStateOf(TvUiState(
            overlay = Overlay.GUIDE, channels = listOf(Channel("channel", "ETV", serverNumber = 1)),
            guideAnchor = now, guideWindowStart = now.minusSeconds(1800),
            guideLoad = GuideLoadState(phase = GuidePhase.TODAY),
        ))
        compose.setContent { MaterialTheme { GuideOverlay(current.value) } }
        compose.onAllNodesWithText("Laadin telekava…").assertCountEquals(2)
        compose.onNodeWithText("Selle kanali saatekava puudub").assertDoesNotExist()
        val programme = Program("now", "channel", "Praegune saade", null, now.minusSeconds(300), now.plusSeconds(1800), true)
        compose.runOnIdle {
            current.value = current.value.copy(
                programsByChannel = mapOf("channel" to listOf(programme)),
                guideLoad = GuideLoadState(phase = GuidePhase.OTHER_DAYS),
            )
        }
        compose.onNodeWithText("Praegune saade").assertIsDisplayed()
        compose.onNodeWithText("Laadin teisi päevi…").assertIsDisplayed()
        compose.runOnIdle { current.value = current.value.copy(guideLoad = GuideLoadState(phase = GuidePhase.FAILED, failure = IOException("offline"))) }
        compose.onNodeWithText("Praegune saade").assertIsDisplayed()
        compose.runOnIdle { current.value = current.value.copy(programsByChannel = emptyMap()) }
        compose.onNodeWithText("Telekava laadimine ebaõnnestus. Proovi mõne aja pärast uuesti.").assertIsDisplayed()
        compose.runOnIdle { current.value = current.value.copy(guideLoad = GuideLoadState(phase = GuidePhase.READY)) }
        compose.onNodeWithText("Valitud ajavahemikus saatekava puudub").assertIsDisplayed()
    }
}
