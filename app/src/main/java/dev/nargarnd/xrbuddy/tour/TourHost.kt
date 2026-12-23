package dev.nargarnd.xrbuddy.tour

import dev.nargarnd.xrbuddy.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nargarnd.xrbuddy.XrBuddyApp
import dev.nargarnd.xrbuddy.ui.theme.TourSpotlight
import kotlinx.coroutines.delay

/** A screen's [tour] while the screen shows: where its controls are now ([tourAnchor]). */
@Stable
class TourState internal constructor(val tour: Tour) {
    /** The controls on the screen now, by step id, in the root's coordinates (empty: scrolled out of view). */
    internal val anchors = mutableStateMapOf<String, Rect>()
    internal val requesters = HashMap<String, BringIntoViewRequester>()

    /** The steps still to show whose controls are on the screen now. */
    fun pending(prefs: TourPrefs): List<TourStep> = pendingSteps(tour, prefs, anchors.keys)
}

@Composable
fun rememberTourState(tour: Tour): TourState = remember(tour) { TourState(tour) }

private val LocalTour = staticCompositionLocalOf<TourState?> { null }

/** The control of tour step [id] (`<tour key>.<name>`) in the [TourHost] around it; nothing outside one. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tourAnchor(id: String): Modifier = composed {
    val tour = LocalTour.current ?: return@composed Modifier
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(tour, id) {
        tour.requesters[id] = requester
        onDispose { tour.requesters.remove(id); tour.anchors.remove(id) }
    }
    Modifier.bringIntoViewRequester(requester).onGloballyPositioned { c ->
        val r = c.boundsInRoot()
        if (tour.anchors[id] != r) tour.anchors[id] = r
    }
}

/**
 * [content] with the tour of [state] over it (#122; none: a screen with no tour): one step at a time, each pointing at its control
 * ([TourSpotlight]). "Next" (or a tap anywhere) marks the step seen, "Skip tour" (or Back) every step
 * of this tour. A control that does not come into view gets no popup. A step shows only while [enabled] and while this window has the focus: a dialog (a
 * permission request, our own) takes the focus, and the step waits under it.
 */
@Composable
fun TourHost(state: TourState?, enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val prefs by app.tours.state.collectAsStateWithLifecycle()
    val focused = LocalWindowInfo.current.isWindowFocused
    var host by remember { mutableStateOf(Rect.Zero) }
    Box(modifier.onGloballyPositioned { host = it.boundsInRoot() }) {
        CompositionLocalProvider(LocalTour provides state) { content() }
        if (state == null) return@Box

        // The screen shows a moment before its tour starts, and again after a dialog closes.
        val live = enabled && focused
        // Per tour: the trackpad changes its tour when XR Space opens or closes.
        var settled by remember(state) { mutableStateOf(false) }
        LaunchedEffect(live, state) {
            settled = false
            if (live) { delay(SETTLE_MS); settled = true }
        }
        val pending = state.pending(prefs)
        val step = pending.firstOrNull()
        // "n of N": the steps shown here so far, and those left.
        val shown = remember(state) { mutableStateListOf<String>() }
        // The popup covers the trackpad's surface too: TalkBack's touch handling must reach it (#172).
        dev.nargarnd.xrbuddy.trackpad.CoverTouchPassthrough(step != null && settled)
        if (step != null && settled) {
            var ready by remember(step.id) { mutableStateOf(false) }
            LaunchedEffect(step.id) {
                // A control out of view (a long page) scrolls into it first.
                state.requesters[step.id]?.bringIntoView()
                delay(SCROLL_MS)
                if (step.id !in shown) shown += step.id
                ready = true
                app.log.log("Tour: ${state.tour.key} shows ${step.id}")
            }
            val target = state.anchors[step.id]
            val skip = { app.tours.markSeen(state.tour.ids); app.log.log("Tour: ${state.tour.key} skipped") }
            // Between two steps (the next one scrolls into view) the screen stays dim and takes no
            // taps: a quick second tap on Next must not reach the control under it.
            if (!ready) {
                BackHandler { skip() }
                TourSpotlight(target = null, text = "", step = 0, steps = 0, onNext = {}, onSkip = skip)
            } else if (target != null && target.width > 0f && target.height > 0f) {
                BackHandler { skip() }
                TourSpotlight(
                    target = target.translate(-host.left, -host.top),
                    text = tourStepText(step),
                    step = shown.indexOf(step.id) + 1, steps = shown.size - 1 + pending.size,
                    onNext = { app.tours.markSeen(listOf(step.id)) },
                    onSkip = skip,
                )
            }
        }
    }
}

private const val SETTLE_MS = 700L
private const val SCROLL_MS = 300L


@Composable
private fun tourStepText(step: TourStep): String = when (step.id) {
    "main.session" -> stringResource(R.string.tour_main_session)
    "main.video" -> stringResource(R.string.tour_main_video)
    "main.camera" -> stringResource(R.string.tour_main_camera)
    "main.glasses" -> stringResource(R.string.tour_main_glasses)
    "trackpad.surface" -> stringResource(R.string.tour_trackpad_surface)
    "trackpad.lock" -> stringResource(R.string.tour_trackpad_lock)
    "trackpad.mode" -> stringResource(R.string.tour_trackpad_mode)
    "trackpad.type" -> stringResource(R.string.tour_trackpad_type)
    "trackpad.glasses" -> stringResource(R.string.tour_trackpad_glasses)
    "trackpad.app" -> stringResource(R.string.tour_trackpad_app)
    "trackpad.nav" -> stringResource(R.string.tour_trackpad_nav)
    "space.windows" -> stringResource(R.string.tour_space_windows)
    "space.surface" -> stringResource(R.string.tour_space_surface)
    "space.recenter" -> stringResource(R.string.tour_space_recenter)
    "space.settings" -> stringResource(R.string.tour_space_settings)
    "space.lock" -> stringResource(R.string.tour_space_lock)
    "space.exit" -> stringResource(R.string.tour_space_exit)
    "film.volume" -> stringResource(R.string.tour_film_volume)
    "film.tracks" -> stringResource(R.string.tour_film_tracks)
    "film.lock" -> stringResource(R.string.tour_film_lock)
    "film.play" -> stringResource(R.string.tour_film_play)
    "sbs.video" -> stringResource(R.string.tour_sbs_video)
    "sbs.format" -> stringResource(R.string.tour_sbs_format)
    "setup.items" -> stringResource(R.string.tour_setup_items)
    "settings.tour" -> stringResource(R.string.tour_settings_tour)
    "diagnostics.report" -> stringResource(R.string.tour_diagnostics_report)
    "settings_display.density" -> stringResource(R.string.tour_settings_display_density)
    "settings_sound.link" -> stringResource(R.string.tour_settings_sound_link)
    "space_settings.calibrate" -> stringResource(R.string.tour_space_settings_calibrate)
    "advanced.card" -> stringResource(R.string.tour_advanced_card)
    else -> step.text
}
