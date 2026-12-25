@file:androidx.media3.common.util.UnstableApi

package ee.local.go3tvplus.ui

import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.view.KeyEvent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import ee.local.go3tvplus.catalog.CatalogKind
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ee.local.go3tvplus.domain.Channel
import ee.local.go3tvplus.data.GuidePhase
import ee.local.go3tvplus.domain.DailyWeather
import ee.local.go3tvplus.domain.ForecastSlots
import ee.local.go3tvplus.domain.HourlyWeather
import ee.local.go3tvplus.domain.DeviceAuthState
import ee.local.go3tvplus.domain.Profile
import ee.local.go3tvplus.domain.Program
import ee.local.go3tvplus.domain.ProgramWindow
import ee.local.go3tvplus.domain.SeaCondition
import ee.local.go3tvplus.domain.SeaConditions
import ee.local.go3tvplus.domain.SeaForecast
import ee.local.go3tvplus.domain.SeaHour
import ee.local.go3tvplus.domain.StationObservation
import ee.local.go3tvplus.domain.number
import ee.local.go3tvplus.domain.TransitDeparture
import ee.local.go3tvplus.domain.TransitStopSelection
import ee.local.go3tvplus.domain.WeatherForecast
import ee.local.go3tvplus.domain.WeatherGroup
import ee.local.go3tvplus.domain.weatherGroup
import ee.local.go3tvplus.domain.WeatherLocation
import ee.local.go3tvplus.R
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun Go3TvApp(viewModel: TvViewModel, player: Player) {
    val state by viewModel.state.collectAsState()
    MaterialTheme {
        Box(Modifier.fillMaxSize().background(Go3Colors.AppBackground)) {
            when {
                state.auth == DeviceAuthState.Restoring -> StartupScreen()
                state.auth != DeviceAuthState.Approved -> PairingScreen(state.auth, viewModel::startPairing)
                state.selectedProfileId == null && state.profiles.isEmpty() && state.error != null ->
                    StartupErrorScreen(state.error.orEmpty(), viewModel::retry)
                state.selectedProfileId == null && state.profiles.isEmpty() -> StartupScreen()
                state.selectedProfileId == null -> ProfileScreen(state.profiles, viewModel::selectProfile)
                else -> PlayerScreen(
                    state = state,
                    player = player,
                    onWeatherQueryChange = viewModel::updateWeatherSearchQuery,
                    onWeatherSearch = viewModel::searchWeatherLocations,
                    onTransitStopQueryChange = viewModel::updateTransitStopSearchQuery,
                    onTransitStopSearch = viewModel::searchTransitStops,
                    onSearchInputKey = viewModel::handleFocusedSearchKey,
                )
            }
            ee.local.go3tvplus.catalog.CatalogOverlay(viewModel.catalog)
            if (state.isDemo) DemoBadge()
        }
    }
}

@Composable
private fun StartupScreen() {
    // Same backdrop as the player's startup state, so the cold-start splash
    // transitions into playback without a layout jump.
    PlaybackStartupBackdrop(loading = false)
}

@Composable
private fun StartupErrorScreen(message: String, onRetry: () -> Unit) {
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(message) {
        delay(150)
        retryFocus.requestFocus()
    }
    Box(
        Modifier.fillMaxSize().background(Go3Brushes.fullscreenRadial),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Go3 Air", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Text(message, color = Go3Colors.ErrorText, fontSize = 20.sp)
            Button(onClick = onRetry, modifier = Modifier.focusRequester(retryFocus)) {
                Text("Proovi uuesti")
            }
        }
    }
}

@Composable
private fun PairingScreen(auth: DeviceAuthState, onStart: () -> Unit) {
    val actionFocus = remember { FocusRequester() }
    LaunchedEffect(auth) {
        if (auth == DeviceAuthState.Idle || auth == DeviceAuthState.Expired || auth is DeviceAuthState.Failed) {
            repeat(4) { attempt ->
                delay(if (attempt == 0) 150 else 350)
                runCatching { actionFocus.requestFocus() }
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Go3Brushes.fullscreenRadial),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Go3 Air", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            when (auth) {
                DeviceAuthState.Restoring -> Unit
                DeviceAuthState.Idle -> {
                    Text("Seo oma Go3 konto telefoniga", color = Go3Colors.TextSecondary, fontSize = 22.sp)
                    Button(onClick = onStart, modifier = Modifier.focusRequester(actionFocus)) { Text("Alusta sidumist") }
                }
                DeviceAuthState.RequestingCode -> Text("Loon sidumiskoodi…", color = Color.White, fontSize = 22.sp)
                is DeviceAuthState.AwaitingApproval -> {
                    val qr = remember(auth.qrPayload) { qrCode(auth.qrPayload) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        Image(qr, "Go3 sidumise QR-kood", Modifier.size(250.dp).background(Color.White).padding(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Skänni QR-kood telefoniga", color = Color.White, fontSize = 25.sp)
                            Text("või ava", color = Go3Colors.TextFaint, fontSize = 18.sp)
                            Text(auth.verificationUrl, color = Go3Colors.TextSecondary, fontSize = 18.sp)
                            Text(auth.deviceCode, color = Go3Colors.Accent, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                            Text("Ootan telefonis kinnitamist…", color = Go3Colors.TextSecondary, fontSize = 17.sp)
                        }
                    }
                }
                DeviceAuthState.Approved -> Unit
                DeviceAuthState.Expired -> {
                    Text("Sidumiskood aegus", color = Color.White, fontSize = 22.sp)
                    Button(onClick = onStart, modifier = Modifier.focusRequester(actionFocus)) { Text("Loo uus kood") }
                }
                is DeviceAuthState.Failed -> {
                    Text(auth.message, color = Go3Colors.ErrorText, fontSize = 20.sp)
                    Button(onClick = onStart, modifier = Modifier.focusRequester(actionFocus)) { Text("Proovi uuesti") }
                }
            }
        }
    }
}

@Composable
private fun ProfileScreen(profiles: List<Profile>, onSelect: (Profile) -> Unit) {
    val firstProfileFocus = remember { FocusRequester() }
    LaunchedEffect(profiles) {
        if (profiles.isNotEmpty()) firstProfileFocus.requestFocus()
    }
    Box(
        Modifier.fillMaxSize().background(Go3Brushes.fullscreenRadial),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("GO3 PROFIIL", color = Go3Colors.Cyan, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Kes vaatab?", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold)
            Text(
                "Vali vaatamisprofiil",
                color = Go3Colors.TextHint,
                fontSize = 16.sp,
            )
            if (profiles.isEmpty()) {
                Text("Laadin profiile…", color = Go3Colors.TextSecondary, fontSize = 20.sp)
            } else {
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    profiles.forEachIndexed { index, profile ->
                        Button(
                            onClick = { onSelect(profile) },
                            modifier = Modifier.width(280.dp).height(104.dp)
                                .then(if (index == 0) Modifier.focusRequester(firstProfileFocus) else Modifier),
                            colors = ButtonDefaults.colors(
                                containerColor = Go3Colors.RowIdle,
                                contentColor = Go3Colors.TextSecondary,
                                focusedContainerColor = Go3Colors.Accent,
                                focusedContentColor = Color.White,
                            ),
                            shape = ButtonDefaults.shape(
                                shape = RoundedCornerShape(Go3Radii.L),
                                focusedShape = RoundedCornerShape(Go3Radii.L),
                            ),
                            scale = ButtonDefaults.scale(focusedScale = 1.04f),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                ProfileAvatar(profile, selected = true, size = 54.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(profile.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (profile.isKids) "LASTE PROFIIL" else "VAATAMISPROFIIL",
                                        color = Go3Colors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
                KeyHintRow("◀▶" to "vali", "OK" to "kinnita", modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun PlayerScreen(
    state: TvUiState,
    player: Player,
    onWeatherQueryChange: (String) -> Unit,
    onWeatherSearch: () -> Unit,
    onTransitStopQueryChange: (String) -> Unit,
    onTransitStopSearch: () -> Unit,
    onSearchInputKey: (Int) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize().focusable(),
            factory = { context ->
                SubtitlePlayerView(context).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    setKeepContentOnPlayerReset(true)
                    setShutterBackgroundColor(android.graphics.Color.rgb(5, 11, 20))
                }
            },
            update = {
                it.appearance = state.subtitleAppearance
                it.player = player
            },
            onRelease = { it.player = null },
        )

        if (!state.videoVisible) {
            PlaybackStartupBackdrop(state.loading)
        }

        when (state.overlay) {
            Overlay.CHANNEL_RAIL -> ChannelRail(state)
            Overlay.GUIDE -> GuideOverlay(state)
            Overlay.APP_SETTINGS -> AppSettingsOverlay(state)
            Overlay.CHANNEL_SETTINGS -> ChannelSettingsOverlay(state)
            Overlay.PROFILE_SETTINGS -> ProfileSettingsOverlay(state)
            Overlay.LANGUAGE_SETTINGS -> LanguageSettingsOverlay(state)
            Overlay.LOCATIONS_SETTINGS -> LocationsSettingsOverlay(state)
            Overlay.SEA_SETTINGS -> SeaSettingsOverlay(state.seaSettings)
            Overlay.SEA_STATION_PICKER -> SeaStationPicker(state.seaSettings)
            Overlay.DISPLAY_SETTINGS -> DisplaySettingsOverlay(state)
            Overlay.WEATHER_LOCATION -> WeatherLocationOverlay(
                search = state.weather.search,
                currentLocation = state.weather.location,
                onQueryChange = onWeatherQueryChange,
                onSearch = onWeatherSearch,
                onInputKey = onSearchInputKey,
            )
            Overlay.WEATHER -> WeatherOverlay(state.weather)
            Overlay.TRANSIT_STOP_SETTINGS -> TransitStopSettingsOverlay(
                search = state.transit.search,
                currentStop = state.transit.stop,
                onQueryChange = onTransitStopQueryChange,
                onSearch = onTransitStopSearch,
                onInputKey = onSearchInputKey,
            )
            Overlay.TRANSIT -> TransitOverlay(state.transit)
            Overlay.TONIGHT -> TonightOverlay(state)
            Overlay.SEEK -> SeekOverlay(state)
            Overlay.NONE -> Unit
        }

        if (state.numberInput.isNotEmpty()) {
            Text(
                state.numberInput,
                modifier = Modifier.align(Alignment.TopEnd).padding(54.dp)
                    .background(Go3Colors.PanelDark, RoundedCornerShape(Go3Radii.M)).padding(horizontal = 28.dp, vertical = 16.dp),
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        if (
            state.showClock && state.videoVisible && !state.loading &&
            state.overlay == Overlay.NONE && state.numberInput.isEmpty() && state.error == null
        ) {
            PlaybackClock(Modifier.align(Alignment.TopEnd).padding(top = 34.dp, end = 38.dp))
        }

        if (state.loading && state.videoVisible && (state.channels.isEmpty() || state.overlay == Overlay.NONE)) {
            val firstLoad = state.channels.isEmpty()
            Text(
                if (firstLoad) "Laadin…" else "Ühendan kanalit…",
                modifier = Modifier
                    .align(if (firstLoad) Alignment.Center else Alignment.TopEnd)
                    .padding(if (firstLoad) 0.dp else 32.dp)
                    .background(Go3Colors.SoftPanel, RoundedCornerShape(Go3Radii.L))
                    .padding(horizontal = if (firstLoad) 20.dp else 14.dp, vertical = if (firstLoad) 20.dp else 8.dp),
                color = Color.White,
                fontSize = if (firstLoad) 20.sp else 14.sp,
            )
        }

        state.notice?.let { notice ->
            Text(
                notice,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 38.dp)
                    .background(Go3Colors.NoticeSurface, RoundedCornerShape(Go3Radii.L))
                    .border(1.dp, Go3Colors.Cyan.copy(alpha = 0.7f), RoundedCornerShape(Go3Radii.L))
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        state.error?.let { message ->
            ErrorBanner(message, state.errorActionIndex)
        }
    }
}

@Composable
private fun PlaybackStartupBackdrop(loading: Boolean) {
    Box(
        Modifier.fillMaxSize().background(Go3Colors.AppBackground),
    ) {
        Image(
            painter = painterResource(R.drawable.splash_air),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        // The wordmark is part of the same image Android shows before Compose starts.
        // Only the live loading status is overlaid, so the identity never jumps.
        if (loading) {
            Text(
                "Ühendan kanalit…",
                color = Go3Colors.TextSecondary,
                fontSize = 17.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp),
            )
        }
    }
}

@Composable
private fun PlaybackClock(modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val waitMs = 60_000L - (System.currentTimeMillis() % 60_000L)
            delay(waitMs.coerceAtLeast(1_000L))
            now = Instant.now()
        }
    }
    Text(
        formatTime(now),
        modifier = modifier
            .background(Go3Colors.PanelDark.copy(alpha = 0.72f), RoundedCornerShape(Go3Radii.M))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        color = Color.White,
        fontSize = 21.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
internal fun SeekOverlay(state: TvUiState) {
    // Catalogue playback retains the background channel for TV restoration.
    // Its EPG and any earlier catch-up selection do not describe this video.
    val vod = state.vodItem
    val watching = state.catchupProgram.takeIf { vod == null }
    val channel = state.channels.firstOrNull { vod == null && it.id == (watching?.channelId ?: state.currentChannelId) }
    val playbackInstant = state.seek.liveOffsetMs
        ?.takeIf { state.seek.isLive }
        ?.let { Instant.now().minusMillis(it) }
        ?: Instant.now()
    val program = if (vod != null) null else watching ?: state.programsFor(state.currentChannelId)
        .firstOrNull { ProgramWindow.isCurrent(it, playbackInstant) }
    val canStartOver = watching == null && state.seek.isLive && program != null && (
        StartOverResolver.liveRewindMs(state.seek.positionMs, program.startsAt, playbackInstant) != null ||
            program.catchupAvailable
        )
    val timelineStart = if (watching != null && !state.seek.isLive) {
        watching.startsAt
    } else {
        playbackInstant.minusMillis(state.seek.positionMs.coerceAtLeast(0L))
    }
    val programBoundaries = if (vod != null) emptyList() else ProgramWindow.boundaryFractions(
        state.programsFor(channel?.id),
        timelineStart,
        state.seek.durationMs,
    )
    val progress = if (state.seek.durationMs > 0L) {
        (state.seek.positionMs.toFloat() / state.seek.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val liveLabel = when {
        vod != null || !state.seek.isLive -> formatPlaybackDuration(state.seek.durationMs)
        (state.seek.liveOffsetMs ?: Long.MAX_VALUE) <= 5_000L -> "OTSE"
        else -> "−${formatPlaybackDuration(state.seek.liveOffsetMs ?: 0L)} OTSEST"
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth(0.82f)
                .padding(bottom = 42.dp)
                .clip(RoundedCornerShape(Go3Radii.L))
                .background(Go3Brushes.seekPanel)
                .padding(horizontal = 26.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (vod != null) {
                        listOfNotNull(if (vod.kind == CatalogKind.MOVIE) "FILM" else "SERIAAL", vod.episode?.let { "$it. osa" }).joinToString("  •  ")
                    } else "${channel?.number ?: ""}  ${channel?.name.orEmpty()}" +
                        if (watching != null) "  •  ${formatDate(watching.startsAt)} ${formatTime(watching.startsAt)}" else "",
                    color = Go3Colors.Cyan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (state.seek.playing) "▶" else "Ⅱ",
                        color = if (state.seek.playing) Go3Colors.Cyan else Color.White,
                        fontSize = 20.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                vod?.title ?: program?.title ?: "Ajanihe",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (vod != null) {
                val metadata = listOfNotNull(vod.year?.toString(), vod.age?.let { "$it+" }, vod.durationSeconds?.takeIf { it > 0 }?.let { "${it / 60} min" }).joinToString("  •  ")
                if (metadata.isNotEmpty()) Text(metadata, color = Go3Colors.Cyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (!vod.description.isNullOrBlank()) Text(vod.description, color = Go3Colors.TextSecondary, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            program?.let {
                Text(
                    "${formatTime(it.startsAt)}–${formatTime(it.endsAt)}  •  ${formatProgramDuration(ProgramWindow.durationMinutes(it))}",
                    color = Go3Colors.Cyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!it.description.isNullOrBlank()) {
                    Text(
                        it.description,
                        color = Go3Colors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(14.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(8.dp).align(Alignment.Center)
                        .background(Go3Colors.ProgressTrack, RoundedCornerShape(Go3Radii.XS)),
                ) {
                    if (progress > 0f) {
                        Box(
                            Modifier.fillMaxWidth(progress).fillMaxHeight()
                                .background(Go3Brushes.progressFill, RoundedCornerShape(Go3Radii.XS)),
                        )
                    }
                }
                programBoundaries.forEach { fraction ->
                    Box(
                        Modifier
                            .testTag("seek-program-boundary")
                            .offset(
                                x = (maxWidth * fraction - 1.dp)
                                    .coerceIn(0.dp, (maxWidth - 2.dp).coerceAtLeast(0.dp)),
                            )
                            .align(Alignment.CenterStart)
                            .width(2.dp)
                            .height(14.dp)
                            .background(Color.White.copy(alpha = 0.82f), RoundedCornerShape(1.dp)),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatPlaybackDuration(state.seek.positionMs), color = Color.White, fontSize = 14.sp)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    if (canStartOver) {
                        KeyHintRow("▲" to "algusest", "◀▶" to "${state.seekStepSeconds} s", "OK" to "esita/paus", "BACK" to "sulge")
                    } else {
                        KeyHintRow("◀▶" to "${state.seekStepSeconds} s", "OK" to "esita/paus", "BACK" to "sulge")
                    }
                }
                Text(liveLabel, color = if (liveLabel == "OTSE") Go3Colors.Cyan else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChannelRail(state: TvUiState) {
    val railChannels = state.visibleChannels
    val selectedIndex = state.railIndex.coerceIn(0, railChannels.lastIndex.coerceAtLeast(0))
    val first = (selectedIndex - 3).coerceAtLeast(0)
    val visible = railChannels.drop(first).take(6)
    Box(
        Modifier.fillMaxHeight().width(430.dp)
            .background(Go3Brushes.railPanel)
            .padding(horizontal = 32.dp, vertical = 38.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state.favoritesOnly) "KANALID  •  LEMMIKUD" else "KANALID  •  KÕIK",
                    color = Go3Colors.Accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (state.favoritesOnly) "◀  ★ Lemmikud" else "◀  ☆ Näita lemmikuid",
                    modifier = Modifier
                        .background(
                            if (state.favoritesOnly) Go3Colors.Accent else Go3Colors.ChipIdle,
                            RoundedCornerShape(Go3Radii.L),
                        )
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (state.favoritesOnly) FontWeight.Bold else FontWeight.Normal,
                )
            }
            if (railChannels.isEmpty()) {
                Text("Lemmikkanaleid pole veel valitud", color = Color.White, fontSize = 18.sp)
                Text("Lisa lemmik täisekraanil ◀ seadistusest", color = Go3Colors.TextSecondary, fontSize = 14.sp)
            }
            visible.forEachIndexed { offset, channel ->
                val index = first + offset
                val selected = index == selectedIndex
                val now = state.programsFor(channel.id).nowProgram()
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (selected) Go3Colors.Accent else Color.Transparent, RoundedCornerShape(Go3Radii.S))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${channel.number}", color = if (selected) Color.White else Go3Colors.TextFaint, fontSize = 18.sp, modifier = Modifier.width(42.dp))
                    Column {
                        Text(channel.displayName, color = Color.White, fontSize = 21.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                        Text(now?.title ?: "Saatekava puudub", color = if (selected) Color.White else Go3Colors.TextSecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            KeyHintRow("▶" to "telekava", "OK" to "vali")
        }
    }
}

@Composable
internal fun GuideOverlay(state: TvUiState) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(30_000L)
        }
    }
    val guideChannels = state.visibleChannels
    val selectedChannel = guideChannels.getOrNull(state.guideChannelIndex)
    val selectedProgram = state.selectedScheduleProgram
    val anchor = state.guideAnchor ?: now
    val windowStart = state.guideWindowStart
        ?: ProgramWindow.guideWindowStart(anchor, ZoneId.systemDefault())
    val windowEnd = windowStart.plus(ProgramWindow.GUIDE_WINDOW_DURATION)
    val visibleCount = ee.local.go3tvplus.domain.GuideViewport.CHANNEL_ROWS
    val first = ee.local.go3tvplus.domain.GuideViewport.firstChannelIndex(state.guideChannelIndex, guideChannels.size)
    val visibleChannels = guideChannels.drop(first).take(visibleCount)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.82f)
                .clip(RoundedCornerShape(topStart = Go3Radii.XL, topEnd = Go3Radii.XL))
                .background(Go3Brushes.guideSheet),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TELEKAVA", color = Go3Colors.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (state.favoritesOnly) "  ★ LEMMIKUD" else "  ☆ KÕIK",
                            color = if (state.favoritesOnly) Go3Colors.Favorite else Go3Colors.TextHint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    GuideDayBadge(anchor, now)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            selectedChannel?.name.orEmpty(),
                            modifier = Modifier.weight(1f),
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.guideLoad.loading) {
                            Text(
                                if (state.guideLoad.phase == GuidePhase.TODAY) "Laadin telekava…" else "Laadin teisi päevi…",
                                color = Go3Colors.TextHint, fontSize = 12.sp,
                            )
                        }
                    }
                    KeyHintRow("◀▶" to "aeg", "▲▼" to "kanal", "OK" to "vaata • hoia: lemmikud")
                }
            }

            Row(Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("KANAL", color = Go3Colors.TextFaint, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(206.dp))
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    val halfHourSlots = 8
                    repeat(halfHourSlots + 1) { slot ->
                        val slotTime = windowStart.plus(ProgramWindow.GUIDE_WINDOW_STEP.multipliedBy(slot.toLong()))
                        val x = maxWidth * (slot.toFloat() / halfHourSlots)
                        if (slotTime.atZone(ZoneId.systemDefault()).minute == 0) {
                            val labelWidth = 48.dp
                            Text(
                                formatTime(slotTime),
                                modifier = Modifier
                                    .width(labelWidth)
                                    .offset(x = (x - labelWidth / 2).coerceIn(0.dp, (maxWidth - labelWidth).coerceAtLeast(0.dp)))
                                    .align(Alignment.CenterStart),
                                color = Go3Colors.TextHint,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            Box(
                                Modifier
                                    .offset(x = (x - 0.5.dp).coerceIn(0.dp, (maxWidth - 1.dp).coerceAtLeast(0.dp)))
                                    .align(Alignment.CenterStart)
                                    .width(1.dp)
                                    .height(6.dp)
                                    .background(Go3Colors.TextFaint.copy(alpha = 0.7f)),
                            )
                        }
                    }
                    if (!now.isBefore(windowStart) && now.isBefore(windowEnd)) {
                        val totalMillis = Duration.between(windowStart, windowEnd).toMillis().coerceAtLeast(1).toFloat()
                        val nowFraction = (Duration.between(windowStart, now).toMillis() / totalMillis).coerceIn(0f, 1f)
                        val badgeWidth = 54.dp
                        val badgeX = (maxWidth * nowFraction - badgeWidth / 2)
                            .coerceIn(0.dp, (maxWidth - badgeWidth).coerceAtLeast(0.dp))
                        Text(
                            formatTime(now),
                            modifier = Modifier
                                .offset(x = badgeX)
                                .align(Alignment.CenterStart)
                                .background(Go3Colors.NowBadge, RoundedCornerShape(Go3Radii.S))
                                .border(1.dp, Go3Colors.Cyan.copy(alpha = 0.75f), RoundedCornerShape(Go3Radii.S))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            visibleChannels.forEachIndexed { offset, channel ->
                val channelIndex = first + offset
                key(channel.id) {
                    GuideChannelRow(
                        channel = channel,
                        channelIndex = channelIndex,
                        selectedChannelIndex = state.guideChannelIndex,
                        selectedProgramId = selectedProgram?.id,
                        programs = state.programsFor(channel.id),
                        windowStart = windowStart,
                        windowEnd = windowEnd,
                        now = now,
                        scheduledReminderIds = state.scheduledReminderIds,
                        scheduledAutoTuneIds = state.scheduledAutoTuneIds,
                    )
                }
                if (offset < visibleChannels.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Go3Colors.GridLine))
                }
            }

            Row(
                Modifier.fillMaxWidth().height(62.dp)
                    .background(Go3Colors.InfoBar)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedProgram == null) {
                    Text(
                        when {
                            state.guideLoad.loading -> if (state.guideLoad.covers(windowStart, windowEnd)) "Värskendan telekava…" else "Laadin telekava…"
                            state.guideLoad.phase == GuidePhase.NOT_STARTED -> "Telekava pole veel laaditud"
                            state.guideLoad.phase == GuidePhase.FAILED -> "Telekava laadimine ebaõnnestus. Proovi mõne aja pärast uuesti."
                            else -> "Valitud ajavahemikus saatekava puudub"
                        },
                        color = Go3Colors.TextHint, fontSize = 16.sp,
                    )
                } else {
                    Column(Modifier.width(112.dp)) {
                        Text("${formatTime(selectedProgram.startsAt)}–${formatTime(selectedProgram.endsAt)}", color = Go3Colors.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(formatDate(selectedProgram.startsAt), color = Go3Colors.TextFaint, fontSize = 11.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(selectedProgram.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(selectedProgram.description.orEmpty(), color = Go3Colors.TextSecondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    val status = when {
                        ProgramWindow.isCurrent(selectedProgram, now) -> "OTSE"
                        selectedProgram.endsAt.isBefore(now) && selectedProgram.catchupAvailable -> "JÄRELVAATAMINE"
                        selectedProgram.endsAt.isBefore(now) -> "LÕPPENUD"
                        else -> "TULEKUL"
                    }
                    Text(
                        status,
                        modifier = Modifier.padding(start = 14.dp).background(Go3Colors.StatusChip, RoundedCornerShape(Go3Radii.L)).padding(horizontal = 11.dp, vertical = 5.dp),
                        color = if (status == "OTSE") Go3Colors.Cyan else Go3Colors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            GuideLegend(
                reminderActive = selectedProgram != null && selectedProgram.id in state.scheduledReminderIds,
                autoTuneActive = selectedProgram != null && selectedProgram.id in state.scheduledAutoTuneIds,
            )
        }
    }
}

@Composable
private fun GuideLegend(reminderActive: Boolean, autoTuneActive: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(30.dp)
            .background(Go3Colors.InfoBar)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        LegendItem(Go3Colors.KeyRed, "eelmine päev")
        LegendItem(Go3Colors.KeyGreen, "järgmine päev")
        LegendItem(Go3Colors.KeyYellow, "meeldetuletus", active = reminderActive)
        LegendItem(Go3Colors.KeyBlue, "lülitu kanalile", active = autoTuneActive)

    }
}


@Composable
private fun LegendItem(dotColor: Color, label: String, active: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(
            Modifier.size(9.dp).background(dotColor, RoundedCornerShape(50)).then(
                if (active) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(50)) else Modifier,
            ),
        )
        Text(
            label,
            color = if (active) Color.White else Go3Colors.TextHint,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun GuideDayBadge(anchor: Instant, now: Instant) {
    val zone = ZoneId.systemDefault()
    val dayDiff = anchor.atZone(zone).toLocalDate().toEpochDay() - now.atZone(zone).toLocalDate().toEpochDay()
    val label = when (dayDiff) {
        0L -> "TÄNA"
        1L -> "HOMME"
        -1L -> "EILE"
        else -> null
    }
    val text = if (label != null) "$label  •  ${formatDate(anchor)}" else formatDate(anchor)
    if (dayDiff == 0L) {
        Text(text, color = Go3Colors.TextHint, fontSize = 12.sp)
    } else {
        // Away from today: highlight the badge so the jumped-to day is obvious.
        Text(
            text,
            modifier = Modifier
                .background(Go3Colors.Accent, RoundedCornerShape(Go3Radii.XS))
                .padding(horizontal = 6.dp, vertical = 1.dp),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun GuideChannelRow(
    channel: Channel,
    channelIndex: Int,
    selectedChannelIndex: Int,
    selectedProgramId: String?,
    programs: List<Program>,
    windowStart: Instant,
    windowEnd: Instant,
    now: Instant,
    scheduledReminderIds: Set<String>,
    scheduledAutoTuneIds: Set<String>,
) {
    val selectedChannel = channelIndex == selectedChannelIndex
    val rowColor = if (selectedChannel) Go3Colors.SelectedRow else Go3Colors.GuideRowTint
    Row(
        Modifier.fillMaxWidth().height(44.dp).background(rowColor),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.width(220.dp).padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${channel.number}",
                modifier = Modifier.width(40.dp).background(if (selectedChannel) Go3Colors.Accent else Go3Colors.ChipIdle, RoundedCornerShape(Go3Radii.XS)).padding(vertical = 4.dp),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                channel.displayName,
                modifier = Modifier.padding(start = 9.dp).weight(1f),
                color = if (selectedChannel) Color.White else Go3Colors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = if (selectedChannel) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        GuideTimelineCanvas(
            programs = programs,
            selectedProgramId = if (selectedChannel) selectedProgramId else null,
            windowStart = windowStart,
            windowEnd = windowEnd,
            now = now,
            scheduledReminderIds = scheduledReminderIds,
            scheduledAutoTuneIds = scheduledAutoTuneIds,
            modifier = Modifier.weight(1f).fillMaxHeight().background(Go3Colors.TimelineBackground),
        )
    }
}

@Composable
private fun GuideTimelineCanvas(
    programs: List<Program>,
    selectedProgramId: String?,
    windowStart: Instant,
    windowEnd: Instant,
    now: Instant,
    scheduledReminderIds: Set<String>,
    scheduledAutoTuneIds: Set<String>,
    modifier: Modifier,
) {
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val borderPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val timePaint = remember { TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD } }
    val titlePaint = remember { TextPaint(Paint.ANTI_ALIAS_FLAG) }
    val linePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val gridPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val progressTrackPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val progressPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val actionHaloPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val reminderPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val autoTunePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val drawingPrograms = remember(programs, selectedProgramId, windowStart, windowEnd) {
        programs
            .filter { ProgramWindow.overlaps(it, windowStart, windowEnd) }
            .sortedBy { if (it.id == selectedProgramId) 1 else 0 }
    }

    Canvas(modifier) {
        val canvas = drawContext.canvas.nativeCanvas
        val totalMillis = Duration.between(windowStart, windowEnd).toMillis().coerceAtLeast(1).toFloat()
        val horizontalPadding = 8.dp.toPx()
        val minimumWidth = 30.dp.toPx()
        timePaint.textSize = 11.sp.toPx()
        titlePaint.textSize = 13.sp.toPx()
        borderPaint.strokeWidth = 2.dp.toPx()
        borderPaint.color = Go3Colors.CellHighlightBorder.toArgb()
        linePaint.color = Go3Colors.Cyan.copy(alpha = 0.45f).toArgb()
        gridPaint.color = Go3Colors.GridLine.toArgb()
        progressTrackPaint.color = Go3Colors.InkShadow.toArgb()
        progressPaint.color = Go3Colors.Cyan.toArgb()
        actionHaloPaint.color = Go3Colors.InkShadow.toArgb()
        reminderPaint.color = Go3Colors.KeyYellow.toArgb()
        autoTunePaint.color = Go3Colors.KeyBlue.toArgb()

        drawingPrograms.forEach { program ->
                val clippedStart = if (program.startsAt.isBefore(windowStart)) windowStart else program.startsAt
                val clippedEnd = if (program.endsAt.isAfter(windowEnd)) windowEnd else program.endsAt
                val startFraction = (Duration.between(windowStart, clippedStart).toMillis() / totalMillis).coerceIn(0f, 1f)
                val endFraction = (Duration.between(windowStart, clippedEnd).toMillis() / totalMillis).coerceIn(0f, 1f)
                val left = size.width * startFraction
                val naturalRight = size.width * endFraction
                val right = naturalRight.coerceAtLeast(left + minimumWidth).coerceAtMost(size.width)
                if (right <= left) return@forEach
                val selected = program.id == selectedProgramId
                fillPaint.color = when {
                    selected -> Go3Colors.Accent.toArgb()
                    ProgramWindow.isCurrent(program, now) -> Go3Colors.ProgramCellLive.toArgb()
                    else -> Go3Colors.ProgramCell.toArgb()
                }
                val rect = RectF(left, 0f, right, size.height)
                canvas.drawRect(rect, fillPaint)
                if (selected) {
                    val inset = 1.dp.toPx()
                    canvas.drawRect(RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset), borderPaint)
                } else {
                    // Table look: cells separated by a hairline instead of a gap.
                    canvas.drawRect(right - 1.dp.toPx(), rect.top, right, rect.bottom, gridPaint)
                }

                val availableTextWidth = (right - left - horizontalPadding * 2).coerceAtLeast(1f)
                timePaint.color = if (selected) Color.White.toArgb() else Go3Colors.TextSecondary.toArgb()
                titlePaint.color = Color.White.toArgb()
                val timeBaseline = 4.dp.toPx() + timePaint.textSize
                canvas.drawText(formatTime(program.startsAt), left + horizontalPadding, timeBaseline, timePaint)
                val titleWidth = availableTextWidth.coerceAtLeast(1f)
                val title = TextUtils.ellipsize(program.title, titlePaint, titleWidth, TextUtils.TruncateAt.END).toString()
                canvas.drawText(title, left + horizontalPadding, timeBaseline + titlePaint.textSize + 2.dp.toPx(), titlePaint)

                if (ProgramWindow.isCurrent(program, now)) {
                    val durationMillis = Duration.between(program.startsAt, program.endsAt).toMillis().coerceAtLeast(1).toFloat()
                    val progress = (Duration.between(program.startsAt, now).toMillis() / durationMillis).coerceIn(0f, 1f)
                    val barInset = 6.dp.toPx()
                    val barHeight = 3.dp.toPx()
                    val barLeft = left + barInset
                    val barRight = (right - barInset).coerceAtLeast(barLeft)
                    val barBottom = rect.bottom - 3.dp.toPx()
                    val track = RectF(barLeft, barBottom - barHeight, barRight, barBottom)
                    canvas.drawRoundRect(track, barHeight / 2, barHeight / 2, progressTrackPaint)
                    if (progress > 0f) {
                        val filled = RectF(barLeft, track.top, barLeft + (barRight - barLeft) * progress, barBottom)
                        canvas.drawRoundRect(filled, barHeight / 2, barHeight / 2, progressPaint)
                    }
                }

            }

        // With a gapless table the current-time marker must sit above the cells;
        // it crosses them as a thin translucent line, under the action markers.
        if (!now.isBefore(windowStart) && now.isBefore(windowEnd)) {
            val nowFraction = (Duration.between(windowStart, now).toMillis() / totalMillis).coerceIn(0f, 1f)
            val lineX = size.width * nowFraction
            canvas.drawRect(lineX, 0f, lineX + 1.dp.toPx(), size.height, linePaint)
        }

        // Draw programme actions in a dedicated top layer. Short programme cards
        // may overlap because of their minimum width, but must never hide a marker.
        drawingPrograms.forEach { program ->
            val hasReminder = program.id in scheduledReminderIds
            val hasAutoTune = program.id in scheduledAutoTuneIds
            if (!hasReminder && !hasAutoTune) return@forEach

            val clippedStart = if (program.startsAt.isBefore(windowStart)) windowStart else program.startsAt
            val clippedEnd = if (program.endsAt.isAfter(windowEnd)) windowEnd else program.endsAt
            val startFraction = (Duration.between(windowStart, clippedStart).toMillis() / totalMillis).coerceIn(0f, 1f)
            val endFraction = (Duration.between(windowStart, clippedEnd).toMillis() / totalMillis).coerceIn(0f, 1f)
            val left = size.width * startFraction
            val right = (size.width * endFraction)
                .coerceAtLeast(left + minimumWidth)
                .coerceAtMost(size.width)
            if (right <= left) return@forEach

            val dotRadius = 3.5.dp.toPx()
            val haloRadius = dotRadius + 1.5.dp.toPx()
            val dotGap = 3.dp.toPx()
            val dotY = 7.dp.toPx()
            val rightDotX = right - 8.dp.toPx()
            val reminderX = if (hasReminder && hasAutoTune) rightDotX - dotRadius * 2 - dotGap else rightDotX
            if (hasReminder) {
                canvas.drawCircle(reminderX, dotY, haloRadius, actionHaloPaint)
                canvas.drawCircle(reminderX, dotY, dotRadius, reminderPaint)
            }
            if (hasAutoTune) {
                canvas.drawCircle(rightDotX, dotY, haloRadius, actionHaloPaint)
                canvas.drawCircle(rightDotX, dotY, dotRadius, autoTunePaint)
            }

        }
    }
}

@Composable
private fun AppSettingsOverlay(state: TvUiState) {
    fun subtitle(setting: AppSetting): String = when (setting) {
        AppSetting.PROFILE -> state.profiles.firstOrNull { it.id == state.selectedProfileId }?.name ?: "Praegune Go3 profiil"
        AppSetting.PACKAGE_ONLY -> when {
            !state.rightsKnown -> "Vaatamisõigused kontrollimata"
            state.packageOnly -> "Näitan ${state.channels.size} kanalit"
            else -> "Kõik ${state.channels.size} kanalit • lukuga kanalid ei kuulu paketti"
        }
        AppSetting.CHANNELS -> "Lemmikud, numbrid ja järjekord"
        AppSetting.LANGUAGES -> "Heli: ${languageLabel(AUDIO_LANGUAGE_OPTIONS, state.audioLanguagePreference)} • subtiitrid: ${languageLabel(SUBTITLE_LANGUAGE_OPTIONS, state.subtitleLanguagePreference)}"
        AppSetting.DISPLAY ->
            "Kell ${if (state.showClock) "sees" else "väljas"} • info ${state.channelInfoSeconds} s • kerimine ${state.seekStepSeconds} s"
        AppSetting.LOCATIONS -> "Ilm: ${state.weather.location.name} • peatus: ${state.transit.stop.name} • mereilm"
        AppSetting.REFRESH_PACKAGE -> "Kontrolli kanalite nimekirja ja vaatamisõigusi uuesti"
        AppSetting.UPDATES -> "Kontrolli Go3 Airi uut versiooni"
    }
    val rows = AppSetting.entries
    val listState = rememberLazyListState()
    LaunchedEffect(state.appSettingsIndex) {
        listState.followSelection(state.appSettingsIndex.coerceIn(rows.indices))
    }
    CompositionLocalProvider(LocalSettingsSurface provides true) {
        SettingsFrame {
            Box(Modifier.fillMaxWidth()) {
                OverlayHeader(
                    "GO3 AIR",
                    "Seaded",
                    keyHints = listOf("▲▼" to "vali", "OK" to "ava", "◀" to "peamenüü", "BACK" to "tagasi"),
                )
                Text(
                    "v${ee.local.go3tvplus.BuildConfig.VERSION_NAME}",
                    modifier = Modifier.align(Alignment.TopEnd),
                    color = Go3Colors.TextFaint,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(2.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
            ) {
                itemsIndexed(rows) { index, setting ->
                    val selected = index == state.appSettingsIndex
                    SettingsRow(selected, verticalPadding = 8.dp) {
                        Column(Modifier.weight(1f)) {
                            Text(setting.title, color = Color.White, fontSize = 18.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
                            Text(subtitle(setting), color = if (selected) Color.White else Go3Colors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (setting == AppSetting.PACKAGE_ONLY) {
                            Text(if (state.packageOnly) "Sees" else "Väljas", color = Color.White, fontSize = 18.sp)
                        } else {
                            Text("›", color = if (selected) Color.White else Go3Colors.TextFaint, fontSize = 30.sp)
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun DisplaySettingsOverlay(state: TvUiState) {
    CenteredMenuPanel(width = 760.dp) {
        OverlayHeader(
            "VAATAMISE EELISTUSED",
            "Vaatamisvaate eelistused",
            "Sinine nupp lülitab kella ka otse täisekraanvaates",
            keyHints = listOf("◀▶" to "muuda", "OK" to "muuda", "BACK" to "tagasi"),
        )
        Spacer(Modifier.height(6.dp))
        DisplaySetting.entries.forEachIndexed { index, setting ->
            SettingsRow(selected = state.menuIndex == index, verticalPadding = 8.dp) {
                Column(Modifier.weight(1f)) {
                    Text(setting.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(setting.description, color = Go3Colors.TextSecondary, fontSize = 13.sp)
                }
                when (setting) {
                    DisplaySetting.AUTO_NEXT -> SettingToggle(state.autoplayNext)
                    DisplaySetting.CLOCK -> SettingToggle(state.showClock)
                    DisplaySetting.CHANNEL_INFO -> SettingValue("${state.channelInfoSeconds} s")
                    DisplaySetting.SEEK_OVERLAY -> SettingValue("${state.seekOverlaySeconds} s")
                    DisplaySetting.SEEK_STEP -> SettingValue("${state.seekStepSeconds} s")
                }
            }
        }
    }
}
@Composable
private fun WeatherLocationOverlay(
    search: SearchState<WeatherLocation>,
    currentLocation: WeatherLocation,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onInputKey: (Int) -> Unit,
) {
    CenteredMenuPanel(width = 760.dp) {
        OverlayHeader(
            "ILMA ASUKOHT",
            "Otsi asulat",
            "Valik salvestatakse sellesse telerisse",
            keyHints = listOf("▲▼" to "vali", "OK" to "kinnita/otsi", "BACK" to "tagasi"),
        )
        Spacer(Modifier.height(6.dp))
        SearchInput(
            query = search.query,
            placeholder = "Näiteks Suurupi või Muraste",
            accent = Go3Colors.Cyan,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onInputKey = onInputKey,
        )
        SearchStatus(search, searching = "Otsin asukohta…", idle = "Kirjuta asula nimi ja vali klaviatuuril Otsi")
        search.results.take(5).forEachIndexed { index, location ->
            val selected = index == search.index
            SettingsRow(selected, verticalPadding = 9.dp) {
                Column(Modifier.weight(1f)) {
                    Text(location.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(location.area ?: "Eesti", color = Go3Colors.TextSecondary, fontSize = 13.sp)
                }
                if (location == currentLocation) RowBadge("PRAEGUNE", selected)
                else Text("›", color = if (selected) Color.White else Go3Colors.TextFaint, fontSize = 28.sp)
            }
        }
    }
}

@Composable
private fun TransitStopSettingsOverlay(
    search: SearchState<TransitStopSelection>,
    currentStop: TransitStopSelection,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onInputKey: (Int) -> Unit,
) {
    CenteredMenuPanel(width = 760.dp) {
        OverlayHeader(
            "BUSSIPEATUSE VALIK",
            "Otsi peatust nime järgi",
            "Vaikimisi kasutatakse Muraste mõlemat sõidusuunda",
            keyHints = listOf("▲▼" to "vali", "OK" to "kinnita/otsi", "BACK" to "tagasi"),
        )
        Spacer(Modifier.height(6.dp))
        SearchInput(
            query = search.query,
            placeholder = "Näiteks Muraste või Tabasalu",
            accent = Go3Colors.KeyGreen,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onInputKey = onInputKey,
        )
        SearchStatus(search, searching = "Otsin peatusi…", idle = "Kirjuta peatuse nimi ja vali klaviatuuril Otsi")
        search.results.take(6).forEachIndexed { index, stop ->
            val selected = index == search.index
            SettingsRow(selected, verticalPadding = 8.dp) {
                Column(Modifier.weight(1f)) {
                    Text(stop.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Peatused ${stop.platforms.joinToString { it.code.ifBlank { it.id.substringAfter(':') } }}",
                        color = Go3Colors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (stop == currentStop) RowBadge("PRAEGUNE", selected)
                else Text("›", color = if (selected) Color.White else Go3Colors.TextFaint, fontSize = 28.sp)
            }
        }
    }
}

/** Tekstiväli puldiklaviatuuri jaoks: fookus ja klaviatuur avanevad ise, nooled ja OK lähevad view modelile. */
@Composable
private fun SearchInput(
    query: String,
    placeholder: String,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onInputKey: (Int) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(250)
        focusRequester.requestFocus()
        keyboard?.show()
    }
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .searchInputKeyHandler(onInputKey) { keyboard?.hide() }
            .background(Go3Colors.RowIdle, RoundedCornerShape(Go3Radii.M))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(Go3Radii.M))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 20.sp),
        singleLine = true,
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboard?.hide()
            onSearch()
        }),
        decorationBox = { inner ->
            Box {
                if (query.isBlank()) Text(placeholder, color = Go3Colors.TextFaint, fontSize = 20.sp)
                inner()
            }
        },
    )
}

@Composable
private fun SearchStatus(search: SearchState<*>, searching: String, idle: String) {
    when {
        search.loading -> Text(searching, color = Go3Colors.TextSecondary, fontSize = 16.sp)
        search.error != null -> Text(search.error, color = Go3Colors.ErrorText, fontSize = 15.sp)
        search.results.isEmpty() -> Text(idle, color = Go3Colors.TextSecondary, fontSize = 15.sp)
    }
}
private fun Modifier.searchInputKeyHandler(
    onInputKey: (Int) -> Unit,
    hideKeyboard: () -> Unit,
): Modifier = onPreviewKeyEvent { composeEvent ->
    val event = composeEvent.nativeKeyEvent
    val handled = event.keyCode == KeyEvent.KEYCODE_DPAD_UP ||
        event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
        event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        event.keyCode == KeyEvent.KEYCODE_ENTER ||
        event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
    if (handled && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
        hideKeyboard()
        onInputKey(event.keyCode)
    }
    handled
}

@Composable
private fun WeatherOverlay(weather: WeatherState) {
    val seaPage = weather.page == WeatherPage.SEA
    Box(Modifier.fillMaxSize().background(Go3Colors.Scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(Go3Radii.XL))
                .background(Go3Brushes.menuCard)
                .border(1.dp, Go3Colors.Cyan.copy(alpha = 0.24f), RoundedCornerShape(Go3Radii.XL))
                .padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (seaPage) SeaPageContent(weather) else WeatherPageContent(weather)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (seaPage) "Andmed: Ilmateenistus (jaamad), Open-Meteo Marine (lained)" else "Andmed: Open-Meteo",
                    color = Go3Colors.TextFaint,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                KeyHintRow("◀▶" to (if (seaPage) "ilm" else "mereilm"), "OK" to "värskenda")
                Spacer(Modifier.width(16.dp))
                ColorKeyDot(Go3Colors.KeyYellow, "või BACK sulgeb")
            }
        }
    }
}

@Composable
private fun ColumnScope.WeatherPageContent(weather: WeatherState) {
    val forecast = weather.forecast
    if (forecast == null) {
        OverlayHeader("ILM", weather.location.name)
        Text(
            weather.error ?: if (weather.loading) "Värskendan ilmateadet…" else "Ilmateade pole veel saadaval",
            color = if (weather.error == null) Go3Colors.TextSecondary else Go3Colors.ErrorText,
            fontSize = 18.sp,
        )
        return
    }
    WeatherCurrent(forecast)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("PRAEGU", color = Go3Colors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        forecast.sunrise?.let { Text("Päikesetõus ${it.format(WEATHER_HOUR_FORMAT)}", color = Go3Colors.TextSecondary, fontSize = 12.sp) }
        forecast.sunset?.let { Text("Päikeseloojang ${it.format(WEATHER_HOUR_FORMAT)}", color = Go3Colors.TextSecondary, fontSize = 12.sp) }
        if (weather.loading) Text("Värskendan…", color = Go3Colors.TextFaint, fontSize = 11.sp)
    }
    weather.error?.let {
        Text("Värskendamine ebaõnnestus • näitan viimaseid andmeid. OK proovib uuesti.", color = Go3Colors.ErrorText, fontSize = 12.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WeatherMetric("TAJUTAV", formatTemperature(forecast.current.apparentTemperatureC), Modifier.weight(1f))
        WeatherMetric(
            "TUUL",
            "${oneDecimal(forecast.current.windSpeedMs)} m/s ${windDirection(forecast.current.windDirectionDegrees)}",
            Modifier.weight(1f),
            windFromDegrees = forecast.current.windDirectionDegrees,
        )
        WeatherMetric("PUHANGUD", "${oneDecimal(forecast.current.windGustMs)} m/s", Modifier.weight(1f))
        WeatherMetric("NIISKUS", "${forecast.current.humidityPercent}%", Modifier.weight(1f))
        WeatherMetric("SADEMED", "${oneDecimal(forecast.current.precipitationMm)} mm", Modifier.weight(1f))
    }
    // Iga kahe tunni tagant, aga ilmamuutuse ajal tihedamalt.
    val slots = remember(forecast) {
        ForecastSlots.select(forecast.hours, maxCount = 6, baseStepHours = 2, timeOf = HourlyWeather::time, notableChange = ForecastSlots::notableWeatherChange)
    }
    Text("LÄHITUNNID", color = Go3Colors.TextFaint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        slots.forEach { hour ->
            Column(
                Modifier.weight(1f)
                    .background(Go3Colors.RowIdle, RoundedCornerShape(Go3Radii.M))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(hour.time.format(WEATHER_HOUR_FORMAT), color = Go3Colors.TextSecondary, fontSize = 13.sp)
                Image(
                    painter = painterResource(weatherKind(hour.weatherCode, isDay = hour.isDay).vectorRes),
                    contentDescription = weatherDescription(hour.weatherCode),
                    modifier = Modifier.size(42.dp),
                    colorFilter = ColorFilter.tint(Color.White),
                )
                Text(formatTemperature(hour.temperatureC), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    WindArrow(hour.windDirectionDegrees, Modifier.size(13.dp), Go3Colors.TextSecondary)
                    Text("${hour.windSpeedMs.roundToInt()} m/s", color = Go3Colors.TextSecondary, fontSize = 12.sp)
                }
                Text(weatherDescription(hour.weatherCode), color = Go3Colors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Saju võimalus ${hour.precipitationProbability}%", color = if (hour.precipitationProbability >= 50) Go3Colors.Cyan else Go3Colors.TextFaint, fontSize = 10.sp)
            }
        }
    }
}

/** Kaatrisõiduks: sadama ja sihtkoha ilmajaamad, avamere prognoos ning sõiduhinnang. */
@Composable
private fun ColumnScope.SeaPageContent(weather: WeatherState) {
    val sea = weather.sea
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("MEREILM KAATRILE", color = Go3Colors.Cyan, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(sea?.route?.title ?: "Mereprognoos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        sea?.let { Text("Uuendatud ${formatTime(it.fetchedAt)}", color = Go3Colors.TextFaint, fontSize = 11.sp) }
    }
    if (sea == null) {
        Text(
            weather.seaError ?: if (weather.seaLoading) "Laen mereprognoosi…" else "Mereprognoos pole veel saadaval",
            color = if (weather.seaError == null) Go3Colors.TextSecondary else Go3Colors.ErrorText,
            fontSize = 18.sp,
        )
        return
    }
    val now = sea.hours.firstOrNull()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StationCard(sea.route.harbour.name, sea.harbourObservation, Modifier.weight(1f))
        StationCard(sea.route.destination.name, sea.destinationObservation, Modifier.weight(1f))
        SeaNowCard(sea, now, Modifier.weight(1.25f))
    }
    val slots = remember(sea) {
        ForecastSlots.select(sea.hours, maxCount = 8, baseStepHours = 2, timeOf = SeaHour::time, notableChange = ForecastSlots::notableSeaChange)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        slots.forEach { hour -> SeaHourCard(hour, Modifier.weight(1f)) }
    }
    val rating = now?.let(SeaConditions::rate)
    val ratingColor = conditionColor(rating)
    Row(
        Modifier.fillMaxWidth()
            .background(ratingColor.copy(alpha = 0.14f), RoundedCornerShape(Go3Radii.M))
            .border(1.dp, ratingColor.copy(alpha = 0.5f), RoundedCornerShape(Go3Radii.M))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(12.dp).background(ratingColor, RoundedCornerShape(6.dp)))
        Text(rating?.label ?: "–", color = ratingColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(SeaConditions.summary(sea.hours), color = Color.White, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
    weather.seaError?.let { Text(it, color = Go3Colors.ErrorText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun StationCard(name: String, observation: StationObservation?, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Go3Colors.RowIdle.copy(alpha = 0.78f), RoundedCornerShape(Go3Radii.M)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name.uppercase(ESTONIAN), color = Go3Colors.TextFaint, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            observation?.let { Text("ilmajaam ${formatTime(it.observedAt)}", color = Go3Colors.TextFaint, fontSize = 10.sp) }
        }
        if (observation == null) {
            Text("Ilmajaama andmed puuduvad", color = Go3Colors.TextSecondary, fontSize = 14.sp)
            return
        }
        WindReading(observation.windSpeedMs, observation.windGustMs, observation.windDirectionDegrees)
        val details = listOfNotNull(
            observation.airTemperatureC?.let { "õhk ${formatTemperature(it)}" },
            observation.waterTemperatureC?.let { "vesi ${formatTemperature(it)}" },
            observation.waterLevelCm?.let { "veetase ${if (it > 0) "+$it" else "$it"} cm" },
            observation.visibilityKm?.let { "nähtavus ${visibilityLabel(it)}" },
        )
        Text(details.joinToString(" · ").ifBlank { " " }, color = Go3Colors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SeaNowCard(sea: SeaForecast, now: SeaHour?, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Go3Colors.RowIdle.copy(alpha = 0.78f), RoundedCornerShape(Go3Radii.M)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("AVAMERI PRAEGU • PROGNOOS", color = Go3Colors.TextFaint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (now == null) {
            Text("Prognoos puudub", color = Go3Colors.TextSecondary, fontSize = 14.sp)
            return
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            WindReading(now.windSpeedMs, now.windGustMs, now.windDirectionDegrees)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("laine", color = Go3Colors.TextSecondary, fontSize = 12.sp)
                    Text(now.waveHeightM?.let { "${oneDecimal(it)} m" } ?: "–", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    now.waveDirectionDegrees?.let { WindArrow(it, Modifier.size(16.dp), Go3Colors.Cyan) }
                }
                Text(
                    listOfNotNull(
                        now.wavePeriodS?.let { "periood ${oneDecimal(it)} s" },
                        sea.seaSurfaceTemperatureC?.let { "vesi ${formatTemperature(it)}" },
                    ).joinToString(" · "),
                    color = Go3Colors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        Text(
            listOfNotNull(
                now.visibilityKm?.let { "nähtavus ${visibilityLabel(it)}" },
                sea.sunrise?.let { rise -> "päike ${rise.format(WEATHER_HOUR_FORMAT)}–${sea.sunset?.format(WEATHER_HOUR_FORMAT) ?: "?"}" },
                "õhk ${formatTemperature(now.temperatureC)}",
            ).joinToString(" · "),
            color = Go3Colors.TextSecondary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Nool näitab, kuhu tuul puhub; kompassitäht ütleb, kust. */
@Composable
private fun WindReading(speedMs: Double?, gustMs: Double?, fromDegrees: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (fromDegrees != null) WindArrow(fromDegrees, Modifier.size(34.dp), Go3Colors.Cyan)
        Column {
            Text(speedMs?.let { "${oneDecimal(it)} m/s" } ?: "–", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(
                listOfNotNull(gustMs?.let { "puhang ${oneDecimal(it)}" }, fromDegrees?.let(::windDirection)).joinToString(" · "),
                color = Go3Colors.TextSecondary,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun SeaHourCard(hour: SeaHour, modifier: Modifier = Modifier) {
    val color = conditionColor(SeaConditions.rate(hour))
    Column(
        modifier.background(Go3Colors.RowIdle, RoundedCornerShape(Go3Radii.M)).padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(hour.time.format(WEATHER_HOUR_FORMAT), color = Go3Colors.TextSecondary, fontSize = 12.sp)
        WindArrow(hour.windDirectionDegrees, Modifier.size(22.dp), Color.White)
        Text("${hour.windSpeedMs.roundToInt()} (${hour.windGustMs.roundToInt()}) m/s", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(hour.waveHeightM?.let { "${oneDecimal(it)} m" } ?: "– m", color = Go3Colors.Cyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Image(
            painter = painterResource(weatherKind(hour.weatherCode, isDay = hour.isDay).vectorRes),
            contentDescription = weatherDescription(hour.weatherCode),
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(Go3Colors.TextSecondary),
        )
        Box(Modifier.fillMaxWidth().height(4.dp).background(color, RoundedCornerShape(2.dp)))
    }
}

private fun conditionColor(condition: SeaCondition?): Color = when (condition) {
    SeaCondition.CALM -> Go3Colors.KeyGreen
    SeaCondition.MODERATE -> Go3Colors.KeyYellow
    SeaCondition.ROUGH -> Go3Colors.KeyRed
    null -> Go3Colors.TextFaint
}

private fun visibilityLabel(km: Double): String = if (km >= 10) "${km.roundToInt()} km" else "${oneDecimal(km)} km"

/** Nool joonistatakse põhja suunas ja pööratakse sinna, kuhu tuul puhub (meteoroloogiline suund + 180°). */
@Composable
private fun WindArrow(fromDegrees: Int, modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier.rotate(((fromDegrees + 180) % 360).toFloat())) {
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w / 2, h * 0.94f), Offset(w / 2, h * 0.3f), strokeWidth = h * 0.13f, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w / 2, 0f)
            lineTo(w * 0.16f, h * 0.44f)
            lineTo(w * 0.84f, h * 0.44f)
            close()
        }
        drawPath(head, color)
    }
}
@Composable
private fun WeatherCurrent(forecast: WeatherForecast) {
    val current = forecast.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AnimatedWeatherIcon(current.weatherCode, current.isDay, Modifier.size(122.dp))
        Spacer(Modifier.width(20.dp))
        Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                forecast.location.name.uppercase(),
                color = Go3Colors.Cyan,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(formatTemperature(current.temperatureC), color = Color.White, fontSize = 58.sp, fontWeight = FontWeight.Bold)
            Text(weatherDescription(current.weatherCode), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
            forecast.location.area?.let { Text(it, color = Go3Colors.TextSecondary, fontSize = 14.sp) }
        }
        Spacer(Modifier.width(18.dp))
        WeatherDailySummary(
            days = forecast.days.drop(1).take(4),
            fetchedAt = forecast.fetchedAt,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WeatherDailySummary(days: List<DailyWeather>, fetchedAt: Instant, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "JÄRGMISED PÄEVAD",
                color = Go3Colors.TextFaint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (fetchedAt != Instant.EPOCH) {
                Text("Uuendatud ${formatTime(fetchedAt)}", color = Go3Colors.TextFaint, fontSize = 10.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            days.forEach { day ->
                Column(
                    Modifier
                        .weight(1f)
                        .background(Go3Colors.RowIdle.copy(alpha = 0.72f), RoundedCornerShape(Go3Radii.M))
                        .padding(horizontal = 5.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        weatherDayLabel(day),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Image(
                        painter = painterResource(weatherKind(day.weatherCode, isDay = true).vectorRes),
                        contentDescription = weatherDescription(day.weatherCode),
                        modifier = Modifier.size(35.dp),
                        colorFilter = ColorFilter.tint(Color.White),
                    )
                    Text("${formatTemperature(day.maximumTemperatureC)}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("min ${formatTemperature(day.minimumTemperatureC)}", color = Go3Colors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TransitOverlay(transit: TransitState) {
    val board = transit.board
    val departures = transit.visibleDepartures
    // Jooksev kell: sekundi kaupa, et paneel näitaks selgelt, kui palju aega väljumiseni on.
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(1_000L - (System.currentTimeMillis() % 1_000L))
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(transit.directionIndex, transit.departureIndex, departures.size) {
        if (departures.isNotEmpty()) {
            listState.followSelection(transit.departureIndex.coerceIn(departures.indices))
        }
    }
    Box(Modifier.fillMaxSize().background(Go3Colors.Scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth(0.82f)
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(Go3Radii.XL))
                .background(Go3Brushes.menuCard)
                .border(1.dp, Go3Colors.KeyGreen.copy(alpha = 0.28f), RoundedCornerShape(Go3Radii.XL))
                .padding(horizontal = 28.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("JÄRGMISED BUSSID", color = Go3Colors.KeyGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        (board?.stopName ?: transit.stop.name).uppercase(),
                        color = Color.White,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(formatClock(now), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Text(
                        board?.takeIf { it.fetchedAt != Instant.EPOCH }?.let { "väljumised uuendatud ${formatTime(it.fetchedAt)}" }
                            ?: if (transit.loading) "laen väljumisi…" else "",
                        color = Go3Colors.TextFaint,
                        fontSize = 11.sp,
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                transit.stop.platforms.forEachIndexed { index, platform ->
                    val platformDepartures = board?.departures.orEmpty().filter { it.stopCode == platform.code }
                    val labels = transitDirectionLabels(transit.stop.name, platform.code, platformDepartures, index)
                    TransitDirectionTab(
                        title = labels.first,
                        subtitle = labels.second,
                        selected = transit.directionIndex == index,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            when {
                board == null && transit.loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Laadin ${transit.stop.name} väljumisi…", color = Go3Colors.TextSecondary, fontSize = 20.sp)
                }
                board == null && transit.error != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(transit.error, color = Go3Colors.ErrorText, fontSize = 18.sp, textAlign = TextAlign.Center)
                }
                departures.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Selles suunas rohkem väljumisi ei leitud", color = Go3Colors.TextSecondary, fontSize = 18.sp)
                }
                else -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(
                        departures,
                        key = { _, departure -> "${departure.stopCode}-${departure.routeShortName}-${departure.scheduledAt}" },
                    ) { index, departure ->
                        TransitDepartureRow(
                            departure = departure,
                            now = now,
                            selected = index == transit.departureIndex,
                        )
                    }
                }
            }

            transit.error?.takeIf { board != null }?.let {
                Text(it, color = Go3Colors.ErrorText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Andmed: Peatus.ee / ÜTRIS • uueneb iga minut", color = Go3Colors.TextFaint, fontSize = 11.sp, modifier = Modifier.weight(1f))
                KeyHintRow("◀▶" to "suund", "▲▼" to "väljumine", "OK" to "värskenda")
                Spacer(Modifier.width(16.dp))
                ColorKeyDot(Go3Colors.KeyGreen, "või BACK sulgeb")
            }
        }
    }
}
@Composable
private fun TransitDirectionTab(title: String, subtitle: String, selected: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(if (selected) Go3Colors.SelectedRow else Go3Colors.RowIdle, RoundedCornerShape(Go3Radii.M))
            .then(
                if (selected) Modifier.border(1.dp, Go3Colors.KeyGreen.copy(alpha = 0.8f), RoundedCornerShape(Go3Radii.M))
                else Modifier,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(title, color = if (selected) Color.White else Go3Colors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = if (selected) Go3Colors.KeyGreen else Go3Colors.TextFaint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TransitDepartureRow(departure: TransitDeparture, now: Instant, selected: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Go3Colors.Accent else Go3Colors.RowIdle, RoundedCornerShape(Go3Radii.M))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.width(84.dp)) {
            Text(formatTime(departure.departureAt), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(transitDateLabel(departure.departureAt), color = if (selected) Color.White else Go3Colors.TextFaint, fontSize = 10.sp)
        }
        Box(
            Modifier.width(60.dp)
                .background(if (selected) Color.White.copy(alpha = 0.18f) else Go3Colors.StatusChip, RoundedCornerShape(Go3Radii.S))
                .padding(vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(departure.routeShortName, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(
                "${departure.origin}  →  ${departure.destination}",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    departure.cancelled -> "Väljumine tühistatud"
                    departure.realtime -> "Reaalaja prognoos"
                    else -> "Sõiduplaani aeg"
                },
                color = when {
                    selected -> Color.White
                    departure.cancelled -> Go3Colors.ErrorText
                    departure.realtime -> Go3Colors.KeyGreen
                    else -> Go3Colors.TextFaint
                },
                fontSize = 10.sp,
            )
        }
        Text(
            relativeTimeLabel(departure.departureAt, now),
            color = if (selected) Color.White else Go3Colors.KeyGreen,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(96.dp),
        )
    }
}

private fun transitDirectionLabels(
    stopName: String,
    stopCode: String,
    departures: List<TransitDeparture>,
    index: Int,
): Pair<String, String> {
    val destinations = departures.map(TransitDeparture::destination).distinct().take(2)
    val origins = departures.map(TransitDeparture::origin).distinct().take(2)
    val title = when {
        stopName.equals("Muraste", ignoreCase = true) && stopCode == "21524-1" -> "TALLINNA POOLE"
        stopName.equals("Muraste", ignoreCase = true) && stopCode == "21525-1" -> "VÄÄNA-JÕESUU POOLE"
        destinations.isNotEmpty() -> destinations.joinToString(" · ").uppercase(ESTONIAN)
        else -> "SUUND ${index + 1}"
    }
    val subtitle = when {
        origins.isNotEmpty() -> "Saabub: ${origins.joinToString(" · ")}"
        destinations.isNotEmpty() -> destinations.joinToString(" · ")
        else -> "Peatus $stopCode"
    }
    return title to subtitle
}

private fun transitDateLabel(instant: Instant): String {
    val date = instant.atZone(ZoneId.systemDefault()).toLocalDate()
    val today = java.time.LocalDate.now()
    return when (date) {
        today -> "TÄNA"
        today.plusDays(1) -> "HOMME"
        else -> date.format(SHORT_DATE_FORMAT).uppercase(ESTONIAN)
    }
}
private fun relativeTimeLabel(instant: Instant, now: Instant = Instant.now()): String {
    val minutes = Duration.between(now, instant).toMinutes().coerceAtLeast(0)
    return when {
        minutes <= 1 -> "KOHE"
        minutes < 60 -> "$minutes min"
        minutes < 24 * 60 -> "${minutes / 60} h ${minutes % 60} min"
        else -> "${minutes / (24 * 60)} päeva"
    }
}

/** Kerib LazyColumni nii, et valitud rida jääb alati nähtavale (ka pikkadel hüpetel). */
private suspend fun LazyListState.followSelection(selectedIndex: Int) {
    val layout = layoutInfo
    val visibleItems = layout.visibleItemsInfo
    val selectedItem = visibleItems.firstOrNull { it.index == selectedIndex }
    when {
        selectedItem != null && selectedItem.offset < layout.viewportStartOffset ->
            animateScrollBy((selectedItem.offset - layout.viewportStartOffset).toFloat())

        selectedItem != null && selectedItem.offset + selectedItem.size > layout.viewportEndOffset ->
            animateScrollBy((selectedItem.offset + selectedItem.size - layout.viewportEndOffset).toFloat())

        visibleItems.isNotEmpty() && selectedIndex < visibleItems.first().index ->
            animateScrollToItem(selectedIndex)

        visibleItems.isNotEmpty() && selectedIndex > visibleItems.last().index -> {
            val rowHeight = visibleItems.last().size
            val visibleHeight = layout.viewportEndOffset - layout.viewportStartOffset
            val rowTopAtBottom = (visibleHeight - rowHeight).coerceAtLeast(0)
            animateScrollToItem(selectedIndex, scrollOffset = -rowTopAtBottom)
        }
    }
}

@Composable
private fun TonightOverlay(state: TvUiState) {
    val entries = state.tonight.entries
    val now = if (state.tonight.now == Instant.EPOCH) Instant.now() else state.tonight.now
    val listState = rememberLazyListState()
    LaunchedEffect(state.tonight.index, entries.size) {
        if (entries.isNotEmpty()) {
            listState.followSelection(state.tonight.index.coerceIn(entries.indices))
        }
    }
    Box(Modifier.fillMaxSize().background(Go3Colors.Scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth(0.82f)
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(Go3Radii.XL))
                .background(Go3Brushes.menuCard)
                .border(1.dp, Go3Colors.KeyRed.copy(alpha = 0.28f), RoundedCornerShape(Go3Radii.XL))
                .padding(horizontal = 28.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("TÄNA ÕHTUL", color = Go3Colors.KeyRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(tonightDateLabel(now), color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (state.favoriteChannelIds.isEmpty()) "Kõik kanalid" else "Lemmikkanalid",
                    color = Go3Colors.TextFaint,
                    fontSize = 11.sp,
                )
            }

            if (entries.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Tänase õhtu kava pole veel laaditud", color = Go3Colors.TextSecondary, fontSize = 20.sp)
                        Text(
                            "Telekava uueneb taustal — proovi hetke pärast uuesti",
                            color = Go3Colors.TextFaint,
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(
                        entries,
                        key = { _, entry -> "${entry.channel.id}-${entry.program.id}" },
                    ) { index, entry ->
                        TonightProgramRow(
                            entry = entry,
                            now = now,
                            selected = index == state.tonight.index,
                            reminderSet = entry.program.id in state.scheduledReminderIds,
                            autoTuneSet = entry.program.id in state.scheduledAutoTuneIds,
                        )
                    }
                }
                val description = entries.getOrNull(state.tonight.index)?.program?.description
                    ?.takeIf(String::isNotBlank)
                Text(
                    description ?: "Sellel saatel kirjeldus puudub",
                    color = if (description != null) Go3Colors.TextSecondary else Go3Colors.TextFaint,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Go3Colors.GuideRowTint, RoundedCornerShape(Go3Radii.M))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (entries.isEmpty()) "" else "${entries.size} saadet",
                    color = Go3Colors.TextFaint,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                KeyHintRow("▲▼" to "vali", "OK" to "vaata / tuleta meelde")
                Spacer(Modifier.width(14.dp))
                ColorKeyDot(Go3Colors.KeyYellow, "meeldetuletus")
                Spacer(Modifier.width(10.dp))
                ColorKeyDot(Go3Colors.KeyBlue, "automaatlülitus")
                Spacer(Modifier.width(10.dp))
                ColorKeyDot(Go3Colors.KeyRed, "või BACK sulgeb")
            }
        }
    }
}

@Composable
private fun TonightProgramRow(
    entry: TonightEntry,
    now: Instant,
    selected: Boolean,
    reminderSet: Boolean,
    autoTuneSet: Boolean,
) {
    val program = entry.program
    val live = ProgramWindow.isCurrent(program, now)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Go3Colors.Accent else Go3Colors.RowIdle, RoundedCornerShape(Go3Radii.M))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.width(78.dp)) {
            Text(formatTime(program.startsAt), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(
                "kuni ${formatTime(program.endsAt)}",
                color = if (selected) Color.White.copy(alpha = 0.8f) else Go3Colors.TextFaint,
                fontSize = 10.sp,
            )
        }
        Box(
            Modifier
                .width(128.dp)
                .background(
                    if (selected) Color.White.copy(alpha = 0.18f) else Go3Colors.StatusChip,
                    RoundedCornerShape(Go3Radii.S),
                )
                .padding(horizontal = 8.dp, vertical = 5.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                "${entry.channel.number} ${entry.channel.displayName}",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                program.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (live) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.3f) else Go3Colors.ProgressTrack),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(programProgress(program, now))
                                .background(if (selected) Color.White else Go3Colors.KeyGreen),
                        )
                    }
                    Text(
                        "lõpeb ${formatTime(program.endsAt)}",
                        color = if (selected) Color.White else Go3Colors.TextFaint,
                        fontSize = 10.sp,
                    )
                }
            } else {
                Text(
                    program.description?.takeIf(String::isNotBlank) ?: " ",
                    color = if (selected) Color.White.copy(alpha = 0.85f) else Go3Colors.TextFaint,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (reminderSet) TonightActionChip("TULETA MEELDE", Go3Colors.KeyYellow, selected)
        if (autoTuneSet) TonightActionChip("LÜLITUB", Go3Colors.KeyBlue, selected)
        Text(
            if (live) "KÄIB" else relativeTimeLabel(program.startsAt),
            color = when {
                selected -> Color.White
                live -> Go3Colors.KeyGreen
                else -> Go3Colors.Cyan
            },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp),
        )
    }
}

@Composable
private fun TonightActionChip(text: String, color: Color, selected: Boolean) {
    Text(
        text,
        color = if (selected) Color.White else color,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background((if (selected) Color.White else color).copy(alpha = 0.18f), RoundedCornerShape(Go3Radii.XS))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun ColorKeyDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(5.dp)))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Go3Colors.TextHint, fontSize = 13.sp)
    }
}

private fun tonightDateLabel(now: Instant): String =
    now.atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", ESTONIAN))
        .replaceFirstChar { it.titlecase(ESTONIAN) }
private fun programProgress(program: Program, now: Instant): Float {
    val total = Duration.between(program.startsAt, program.endsAt).toMillis().coerceAtLeast(1)
    val elapsed = Duration.between(program.startsAt, now).toMillis().coerceIn(0, total)
    return elapsed.toFloat() / total
}

@Composable
private fun AnimatedWeatherIcon(code: Int, isDay: Boolean, modifier: Modifier = Modifier) {
    val kind = weatherKind(code, isDay)
    val animationRes = kind.animationRes
    if (animationRes == null) {
        if (kind == WeatherKind.PARTLY_DAY || kind == WeatherKind.PARTLY_NIGHT) {
            val motion = rememberInfiniteTransition(label = "weather-cloud")
            val drift by motion.animateFloat(-2f, 2f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "cloud-drift")
            Image(painterResource(kind.vectorRes), weatherDescription(code), modifier.graphicsLayer { translationY = drift })
        } else Image(painterResource(kind.vectorRes), weatherDescription(code), modifier)
        return
    }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(animationRes))
    val progress by animateLottieCompositionAsState(composition, iterations = LottieConstants.IterateForever)
    if (composition == null) Image(painterResource(kind.vectorRes), weatherDescription(code), modifier)
    else LottieAnimation(composition = composition, progress = { progress }, modifier = modifier)
}

@Composable
private fun WeatherMetric(label: String, value: String, modifier: Modifier = Modifier, windFromDegrees: Int? = null) {
    Column(
        modifier.background(Go3Colors.RowIdle.copy(alpha = 0.78f), RoundedCornerShape(Go3Radii.M))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, color = Go3Colors.TextFaint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (windFromDegrees != null) WindArrow(windFromDegrees, Modifier.size(18.dp), Go3Colors.Cyan)
            Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
/** Open-Meteo WMO koodid rühmitatuna ikoonideks; sama rühm annab nii vektori kui animatsiooni. */
internal enum class WeatherKind(val vectorRes: Int, val animationRes: Int?) {
    CLEAR_DAY(R.drawable.weather_clear_day, R.raw.weather_clear_day),
    CLEAR_NIGHT(R.drawable.weather_clear_night, R.raw.weather_clear_night),
    FOG(R.drawable.weather_fog, R.raw.weather_fog),
    RAIN(R.drawable.weather_rain, R.raw.weather_rain),
    SNOW(R.drawable.weather_snow, R.raw.weather_snow),
    THUNDERSTORMS(R.drawable.weather_thunderstorms, R.raw.weather_thunderstorms),
    CLOUDY(R.drawable.weather_cloudy, R.raw.weather_cloudy),
    PARTLY_DAY(R.drawable.weather_partly_day, null),
    PARTLY_NIGHT(R.drawable.weather_partly_night, null),
    UNKNOWN(R.drawable.weather_unknown, null),
}

internal fun weatherKind(code: Int, isDay: Boolean?): WeatherKind = when (code) {
    0 -> when (isDay) { true -> WeatherKind.CLEAR_DAY; false -> WeatherKind.CLEAR_NIGHT; null -> WeatherKind.UNKNOWN }
    1, 2 -> when (isDay) { true -> WeatherKind.PARTLY_DAY; false -> WeatherKind.PARTLY_NIGHT; null -> WeatherKind.CLOUDY }
    3 -> WeatherKind.CLOUDY
    45, 48 -> WeatherKind.FOG
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherKind.SNOW
    95, 96, 99 -> WeatherKind.THUNDERSTORMS
    else -> WeatherKind.UNKNOWN
}
private fun weatherDescription(code: Int): String = when (code) {
    0 -> "Selge"
    1 -> "Peamiselt selge"
    2 -> "Vahelduv pilvisus"
    3 -> "Pilvine"
    45, 48 -> "Udu"
    51 -> "Nõrk uduvihm"
    53, 55 -> "Uduvihm"
    56, 57 -> "Jäätuv uduvihm"
    61 -> "Nõrk vihm"
    63 -> "Vihm"
    65 -> "Tugev vihm"
    66, 67 -> "Jäätuv vihm"
    71 -> "Nõrk lumesadu"
    73, 77 -> "Lumesadu"
    75 -> "Tugev lumesadu"
    80, 81 -> "Vihmahood"
    82 -> "Tugevad vihmahood"
    85, 86 -> "Lumehood"
    95 -> "Äike"
    96, 99 -> "Äike ja rahe"
    else -> "Ilmaolud teadmata"
}

private fun formatTemperature(value: Double) = "${value.roundToInt()}°"
private fun weatherDayLabel(day: DailyWeather): String = when (day.date.dayOfWeek.value) {
    1 -> "E"
    2 -> "T"
    3 -> "K"
    4 -> "N"
    5 -> "R"
    6 -> "L"
    else -> "P"
}
private fun oneDecimal(value: Double) = String.format(Locale.US, "%.1f", value)
private fun windDirection(degrees: Int): String {
    val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    return directions[((degrees.mod(360) + 22) / 45).mod(8)]
}

private val WEATHER_HOUR_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun SettingToggle(checked: Boolean) {
    Box(
        Modifier
            .width(52.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (LocalSettingsSurface.current) {
                if (checked) NavigationStyle.Accent else Color.White.copy(alpha = .12f)
            } else if (checked) Go3Colors.Cyan else Go3Colors.ChipIdle)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(22.dp).background(if (checked && LocalSettingsSurface.current) NavigationStyle.Background else Color.White, RoundedCornerShape(11.dp)))
    }
}

@Composable
private fun SettingValue(value: String) {
    Text(
        "‹  $value  ›",
        modifier = Modifier
            .background(if (LocalSettingsSurface.current) Color.White.copy(alpha = .08f) else Go3Colors.ChipIdle, RoundedCornerShape(Go3Radii.L))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun ProfileSettingsOverlay(state: TvUiState) {
    CenteredMenuPanel {
        OverlayHeader(
            "GO3 PROFIIL",
            "Kes vaatab?",
            "Profiili vahetamine värskendab sinu kanalipaketti",
        )
        Spacer(Modifier.height(12.dp))
        if (state.profiles.isEmpty()) {
            Text("Laadin Go3 profiile…", color = Go3Colors.TextSecondary, fontSize = 18.sp)
        }
        state.profiles.forEachIndexed { index, profile ->
            val selected = index == state.menuIndex
            val active = profile.id == state.selectedProfileId
            SettingsRow(selected, verticalPadding = 12.dp) {
                ProfileAvatar(profile, selected, size = 48.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        profile.name,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    )
                    Text(
                        if (profile.isKids) "Laste profiil" else "Vaatamisprofiil",
                        color = if (selected) Color.White.copy(alpha = 0.78f) else Go3Colors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
                if (active) RowBadge("PRAEGUNE", selected)
                else Text("›", color = if (selected) Color.White else Go3Colors.TextFaint, fontSize = 30.sp)
            }
        }
        KeyHintRow("▲▼" to "vali", "OK" to "kinnita", "BACK" to "sulge", modifier = Modifier.align(Alignment.End))
    }
}

@Composable
private fun ProfileAvatar(profile: Profile, selected: Boolean, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).background(
            if (selected) Color.White.copy(alpha = 0.16f) else Go3Colors.ChipIdle,
            RoundedCornerShape(Go3Radii.M),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            profile.name.trim().firstOrNull()?.uppercase() ?: "•",
            color = if (selected) Color.White else Go3Colors.Cyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ChannelSettingsOverlay(state: TvUiState) {
    val selectedIndex = state.menuIndex.coerceIn(0, state.channels.lastIndex.coerceAtLeast(0))
    val first = (selectedIndex - 3).coerceAtLeast(0)
    val visible = state.channels.drop(first).take(7)
    CenteredMenuPanel(width = 700.dp) {
        OverlayHeader(
            "KANALID",
            "Kanalite seadistus",
            keyHints = listOf("▲▼" to "vali", "◀▶" to "muuda numbrit", "OK" to "lemmik", "0–9" to "uus number"),
        )
        Spacer(Modifier.height(4.dp))
        visible.forEachIndexed { offset, channel ->
            val index = first + offset
            val selected = index == selectedIndex
            SettingsRow(selected, verticalPadding = 10.dp) {
                Text("${channel.number}", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(70.dp))
                Text(channel.displayName, color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text(if (channel.id in state.favoriteChannelIds) "★ Lemmik" else "☆", color = if (channel.id in state.favoriteChannelIds) Go3Colors.Favorite else Go3Colors.TextSecondary, fontSize = 18.sp)
            }
        }
        KeyHintRow("BACK" to "sulge", modifier = Modifier.align(Alignment.End))
    }
}

@Composable
private fun ErrorBanner(message: String, selectedAction: Int) {
    Row(
        Modifier.fillMaxWidth().background(Go3Colors.ErrorSurface).padding(horizontal = 30.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(message, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
        ErrorAction("Proovi uuesti", selectedAction == 0)
        ErrorAction("Sulge", selectedAction == 1)
    }
}

@Composable
private fun ErrorAction(label: String, selected: Boolean) {
    Text(
        label,
        modifier = Modifier
            .background(if (selected) Go3Colors.Accent else Go3Colors.ChipIdle, RoundedCornerShape(Go3Radii.L))
            .padding(horizontal = 18.dp, vertical = 8.dp),
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
    )
}

@Composable
private fun DemoBadge() {
    Text(
        "DEMO – Go3 API pole ühendatud",
        modifier = Modifier.padding(14.dp).background(Go3Colors.NoticeSurface, RoundedCornerShape(Go3Radii.S)).padding(horizontal = 12.dp, vertical = 7.dp),
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
}

private fun List<Program>.nowProgram(): Program? {
    val now = Instant.now()
    return firstOrNull { ProgramWindow.isCurrent(it, now) }
}

private val ESTONIAN: Locale = Locale.forLanguageTag("et-EE")
private val SHORT_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d. MMM", ESTONIAN)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())
private fun formatClock(instant: Instant): String = clockFormatter.format(instant)
private val dateFormatter = SHORT_DATE_FORMAT.withZone(ZoneId.systemDefault())
private fun formatTime(instant: Instant): String = timeFormatter.format(instant)
private fun formatDate(instant: Instant): String = dateFormatter.format(instant).uppercase(ESTONIAN)

private fun formatPlaybackDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1_000L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}

private fun formatProgramDuration(totalMinutes: Long): String {
    val minutes = totalMinutes.coerceAtLeast(0L)
    val hours = minutes / 60L
    val remainingMinutes = minutes % 60L
    return when {
        hours == 0L -> "$remainingMinutes min"
        remainingMinutes == 0L -> "$hours h"
        else -> "$hours h $remainingMinutes min"
    }
}

private val Channel.displayName: String get() = if (entitled) name else "🔒 $name"
