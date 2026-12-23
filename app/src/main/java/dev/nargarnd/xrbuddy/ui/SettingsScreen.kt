package dev.nargarnd.xrbuddy.ui

import android.app.LocaleManager
import android.content.ComponentName
import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import dev.nargarnd.xrbuddy.session.PicturePath
import dev.nargarnd.xrbuddy.session.SessionManager
import dev.nargarnd.xrbuddy.ui.theme.Xr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.nargarnd.xrbuddy.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nargarnd.xrbuddy.XrBuddyApp
import dev.nargarnd.xrbuddy.home.AppCatalog
import dev.nargarnd.xrbuddy.home.AppEntry
import dev.nargarnd.xrbuddy.ui.theme.ChevronRow
import dev.nargarnd.xrbuddy.ui.theme.Divider
import dev.nargarnd.xrbuddy.ui.theme.SectionLabel
import dev.nargarnd.xrbuddy.ui.theme.Segmented
import dev.nargarnd.xrbuddy.ui.theme.SubScreenHeader
import dev.nargarnd.xrbuddy.ui.theme.ToggleRow
import dev.nargarnd.xrbuddy.ui.theme.ValueRow
import dev.nargarnd.xrbuddy.ui.theme.ValueSlider
import dev.nargarnd.xrbuddy.ui.theme.XrCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.nargarnd.xrbuddy.ui.theme.AvailableWhen
import dev.nargarnd.xrbuddy.tour.Tours
import dev.nargarnd.xrbuddy.tour.tourAnchor
import dev.nargarnd.xrbuddy.ui.theme.Pill
import dev.nargarnd.xrbuddy.ui.theme.XrType
import androidx.compose.ui.semantics.Role

/** Glasses display densities worth offering; 240 is the "Calm cockpit" design density. */
private val DENSITIES = listOf(200, 240, 280, 320)

/** Settings ("Calm cockpit" A): one row a subsection, A to Z, then Advanced ([SETTINGS_SECTIONS]). */
@Composable
internal fun SettingsScreen(onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    SettingsPage(stringResource(R.string.settings_title), onBack) {
        XrCard {
            SectionLabel(stringResource(R.string.settings_section_language))
            Spacer(Modifier.height(10.dp))
            val localeManager = remember(context) { context.getSystemService(LocaleManager::class.java) }
            val currentTag = remember(context.resources.configuration.locales) {
                val locales = localeManager.applicationLocales
                if (locales.isEmpty) "" else locales[0].toLanguageTag()
            }
            val selectedLang = when {
                currentTag.isEmpty() -> 0
                currentTag.startsWith("zh", ignoreCase = true) -> 1
                else -> 2
            }
            Segmented(
                listOf(
                    0 to stringResource(R.string.settings_language_system),
                    1 to stringResource(R.string.settings_language_zh_cn),
                    2 to stringResource(R.string.settings_language_en),
                ),
                selected = selectedLang,
            ) { pick ->
                val target = when (pick) {
                    1 -> LocaleList.forLanguageTags("zh-CN")
                    2 -> LocaleList.forLanguageTags("en")
                    else -> LocaleList.getEmptyLocaleList()
                }
                localeManager.applicationLocales = target
            }
            Text(stringResource(R.string.settings_language_caption), color = Xr.TextDim, fontSize = XrType.Caption, modifier = Modifier.padding(top = 6.dp))
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Xr.Surface)) {
            SETTINGS_SECTIONS.forEachIndexed { i, s ->
                Box(if (s.screen == Screen.SettingsTour) Modifier.tourAnchor("settings.tour") else Modifier) {
                    ChevronRow(stringResource(s.titleRes), trailing = stringResource(s.insideRes), divider = i < SETTINGS_SECTIONS.lastIndex) { onOpen(s.screen) }
                }
            }
        }
    }
}

/** A Settings subsection: its header and a scrolling column of cards. */
@Composable
private fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SubScreenHeader(title, onBack)
        content()
    }
}

/** Settings › 3D: the depth of the 3D desktop and AI 3D video, and AI 3D on the NPU. */
@Composable
internal fun Settings3DScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    SettingsPage(stringResource(R.string.settings_nav_3d), onBack) {
        XrCard {
            DepthControls(app)
            Divider()
            NpuControls(app)
        }
    }
}

/** Settings › Camera. */
@Composable
internal fun CameraSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    val caps by app.glasses.capabilities.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.settings_nav_camera), onBack) {
        XrCard {
            // The Beast's camera lowers its frame rate to expose longer, even in a lit room (#53).
            AvailableWhen(if (caps.camera) null else stringResource(R.string.settings_no_camera)) {
                ToggleRow(stringResource(R.string.settings_smoother_camera), settings.cameraSmooth, caption = stringResource(R.string.settings_smoother_camera_caption)) { v ->
                    app.session.updateSettings { it.copy(cameraSmooth = v) }
                }
            }
        }
    }
}

/** Settings › Display: the glasses display, the phone's screen during a session, and the cursor. */
@Composable
internal fun DisplaySettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    val caps by app.glasses.capabilities.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.settings_nav_display), onBack) {
        XrCard {
            AvailableWhen(if (caps.refresh120) null else stringResource(R.string.settings_refresh_120_unavailable)) {
                ToggleRow(stringResource(R.string.settings_refresh_120), settings.refresh120, caption = stringResource(R.string.settings_refresh_120_caption)) { v -> app.session.setRefresh120(v) }
            }
            Divider()
            // Android 17 keeps its own value whatever is set; the switch then shows that value.
            val letterboxForced by app.session.letterboxForced.collectAsStateWithLifecycle()
            AvailableWhen(if (letterboxForced != null) stringResource(R.string.settings_letterbox_android) else null) {
                ToggleRow(stringResource(R.string.settings_letterbox), letterboxForced ?: settings.display.ignoreOrientation, caption = stringResource(R.string.settings_letterbox_caption)) { v ->
                    app.session.updateSettings { it.copy(display = it.display.copy(ignoreOrientation = v)) }
                }
            }
            Divider()
            Column(Modifier.tourAnchor("settings_display.density")) {
                ValueRow(stringResource(R.string.settings_density), stringResource(R.string.settings_density_value, settings.display.density), mono = true)
                Segmented(
                    DENSITIES.map { it to "$it" }, selected = settings.display.density,
                    modifier = Modifier.padding(bottom = 10.dp),
                ) { d -> app.session.updateSettings { it.copy(display = it.display.copy(density = d)) } }
            }
            Divider()
            ToggleRow(stringResource(R.string.settings_dim_phone), settings.dimTrackpad, caption = stringResource(R.string.settings_dim_phone_caption)) { v -> app.session.updateSettings { it.copy(dimTrackpad = v) } }
            Divider()
            ToggleRow(stringResource(R.string.settings_draw_cursor), settings.drawCursor, caption = stringResource(R.string.settings_draw_cursor_caption)) { v -> app.session.updateSettings { it.copy(drawCursor = v) } }
        }
    }
}

/** Settings › HUD: the HUD's look. */
@Composable
internal fun HudSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    SettingsPage(stringResource(R.string.settings_nav_hud), onBack) {
        XrCard { HudControls(app) }
    }
}

/** Settings › Session: what a session does when it starts. */
@Composable
internal fun SessionSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = XrBuddyApp.from(context)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    val caps by app.glasses.capabilities.collectAsStateWithLifecycle()
    var pickApp by remember { mutableStateOf(false) }
    SettingsPage(stringResource(R.string.settings_nav_session), onBack) {
        XrCard {
            ToggleRow(stringResource(R.string.settings_auto_start), settings.autoStart) { v -> app.session.updateSettings { it.copy(autoStart = v) } }
            Divider()
            ToggleRow(stringResource(R.string.settings_open_trackpad_on_start), settings.openTrackpadOnStart) { v -> app.session.updateSettings { it.copy(openTrackpadOnStart = v) } }
            Divider()
            AvailableWhen(if (caps.dof) null else stringResource(R.string.settings_needs_viture)) {
                ToggleRow(stringResource(R.string.settings_head_tracking_start), settings.applyGlassesMode, caption = stringResource(R.string.settings_head_tracking_start_caption)) { v -> app.session.updateSettings { it.copy(applyGlassesMode = v) } }
            }
            Divider()
            val launchLabel = remember(settings.launchOnConnect) {
                settings.launchOnConnect?.let { flat ->
                    ComponentName.unflattenFromString(flat)?.let { c -> runCatching { context.packageManager.getActivityInfo(c, 0).loadLabel(context.packageManager).toString() }.getOrNull() }
                }
            }
            ValueRow(stringResource(R.string.settings_open_on_connect), launchLabel ?: stringResource(R.string.common_nothing), onClick = { pickApp = true })
        }
    }

    if (pickApp) {
        val apps by produceState<List<AppEntry>>(emptyList()) { value = withContext(Dispatchers.IO) { AppCatalog.load(context) } }
        AlertDialog(
            onDismissRequest = { pickApp = false },
            title = { Text(stringResource(R.string.settings_open_on_connect)) },
            text = {
                LazyColumn(Modifier.height(400.dp)) {
                    item {
                        Text(stringResource(R.string.common_nothing), Modifier.fillMaxWidth().padding(vertical = 12.dp).clickable(role = Role.Button) {
                            app.session.updateSettings { it.copy(launchOnConnect = null) }; pickApp = false
                        })
                    }
                    items(apps) { a ->
                        Text(a.label, Modifier.fillMaxWidth().padding(vertical = 12.dp).clickable(role = Role.Button) {
                            app.session.updateSettings { it.copy(launchOnConnect = a.component.flattenToString()) }; pickApp = false
                        })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickApp = false }) { Text(stringResource(R.string.common_close)) } },
        )
    }
}

/** Settings › Sound. */
@Composable
internal fun SoundSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.settings_nav_sound), onBack) {
        XrCard(Modifier.tourAnchor("settings_sound.link")) {
            // The Beast's USB audio crackles on some phones, its DisplayPort audio doesn't.
            val displayAudio by app.session.audio.displayAudio.collectAsStateWithLifecycle()
            val glassesDisplay by app.displays.display.collectAsStateWithLifecycle()
            AvailableWhen(if (displayAudio != null || glassesDisplay == null) null else stringResource(R.string.settings_display_audio_unavailable)) {
                ToggleRow(stringResource(R.string.settings_display_audio), settings.displayAudio, caption = stringResource(R.string.settings_display_audio_caption)) { v ->
                    app.session.updateSettings { it.copy(displayAudio = v) }
                }
            }
        }
    }
}

/** Settings › Trackpad: the pointer's and the scroll's speed. */
@Composable
internal fun TrackpadSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.settings_nav_trackpad), onBack) {
        XrCard {
            ValueSlider(stringResource(R.string.settings_pointer_speed), settings.pointerSpeed, 0.5f..2f, 14, { "%.1f×".format(it) }) { v -> app.session.updateSettings { it.copy(pointerSpeed = v) } }
            Spacer(Modifier.height(8.dp))
            ValueSlider(stringResource(R.string.settings_scroll_speed), settings.scrollSpeed, 0.5f..2f, 14, { "%.1f×".format(it) }) { v -> app.session.updateSettings { it.copy(scrollSpeed = v) } }
            Spacer(Modifier.height(8.dp))
            // An external mouse moves the same pointer, at a speed of its own; its wheel uses the scroll speed.
            ValueSlider(stringResource(R.string.settings_mouse_speed), settings.mouseSpeed, 0.5f..2f, 14, { "%.1f×".format(it) }) { v -> app.session.updateSettings { it.copy(mouseSpeed = v) } }
        }
    }
}

/** Settings › Advanced: link policy, SDK log level and experiments. */
@Composable
internal fun AdvancedSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.settings_nav_advanced), onBack) {
        XrCard(Modifier.tourAnchor("advanced.card")) {
            // The USB link and SDK log are VITURE's.
            val vitureOnly = if (app.viture != null) null else stringResource(R.string.settings_viture_only)
            AvailableWhen(vitureOnly) { Column {
            // The selector under a row says its value: the row does not say it again (#154).
            ValueRow(stringResource(R.string.settings_usb_link), "")
            Segmented(
                SessionManager.LinkPolicy.entries.map { it.ordinal to stringResource(when (it) { SessionManager.LinkPolicy.OnDemand -> R.string.settings_usb_on_demand; SessionManager.LinkPolicy.DuringSession -> R.string.settings_usb_in_session; SessionManager.LinkPolicy.Always -> R.string.settings_usb_always }) },
                selected = settings.linkPolicy.ordinal,
            ) { i -> app.session.updateSettings { it.copy(linkPolicy = SessionManager.LinkPolicy.entries[i]) } }
            Text(
                stringResource(R.string.settings_usb_caption),
                color = Xr.TextDim, fontSize = XrType.Caption, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            )
            Divider()
            ValueRow(stringResource(R.string.settings_sdk_log), "")
            Segmented(
                listOf(0 to stringResource(R.string.settings_log_off), 1 to stringResource(R.string.settings_log_errors), 2 to stringResource(R.string.settings_log_info), 3 to stringResource(R.string.settings_log_debug)),
                selected = settings.sdkLogLevel,
                modifier = Modifier.padding(bottom = 10.dp),
            ) { v -> app.session.updateSettings { it.copy(sdkLogLevel = v) } }
            } }
            Divider()
            ValueRow(stringResource(R.string.settings_glasses_picture), "")
            // Up to Android 16 apps run on the glasses display itself; the work display there was only
            // tried through diag `workdisplay:on`, never tested as a setting.
            AvailableWhen(if (android.os.Build.VERSION.SDK_INT >= 37) null else stringResource(R.string.settings_android_17_only)) {
                Column {
                    Segmented(
                        PicturePath.entries.map { it.ordinal to pictureLabel(it) },
                        selected = settings.picturePath.ordinal,
                    ) { i -> app.session.setPicturePath(PicturePath.entries[i]) }
                    Text(
                        pictureCaption(settings.picturePath),
                        color = Xr.TextDim, fontSize = XrType.Caption, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                    )
                }
            }
            Divider()
            AvailableWhen(if (dev.nargarnd.xrbuddy.session.PhoneProfile.hasXiaomiRecents) null else "Xiaomi phones only") { ToggleRow("Xiaomi Recents on the glasses", settings.useXiaomiRecents, caption = "Experimental; replaces the running-apps overlay") { v -> app.session.updateSettings { it.copy(useXiaomiRecents = v) } } }
        }
    }
}

/** The label of a [PicturePath] in Settings. */
@Composable
private fun pictureLabel(path: PicturePath) = stringResource(when (path) {
    PicturePath.Auto -> R.string.settings_picture_auto
    PicturePath.Composed -> R.string.settings_picture_composed
    PicturePath.Mirror -> R.string.settings_picture_mirror
})

/** What a [PicturePath] does, under the choice. */
@Composable
private fun pictureCaption(path: PicturePath) = stringResource(when (path) {
    PicturePath.Auto -> R.string.settings_picture_auto_caption
    PicturePath.Composed -> R.string.settings_picture_composed_caption
    PicturePath.Mirror -> R.string.settings_picture_mirror_caption
})

/** Settings › App tour (#122): stop the tours that are left, or show all of them again. */
@Composable
internal fun TourSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val tours by app.tours.state.collectAsStateWithLifecycle()
    val steps = remember { Tours.all.flatMap { it.ids } }
    SettingsPage(stringResource(R.string.settings_nav_tour), onBack) {
        XrCard {
            Text(
                stringResource(R.string.settings_tour_desc),
                color = Xr.TextMuted, fontSize = XrType.Body,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (tours.skipAll) stringResource(R.string.settings_tour_off) else stringResource(R.string.settings_tour_seen, steps.count { it in tours.seen }, steps.size),
                color = Xr.TextDim, fontSize = XrType.Small,
            )
        }
        XrCard {
            Text(stringResource(R.string.settings_tour_skip_title), color = Xr.Text, fontSize = XrType.Body)
            Text(stringResource(R.string.settings_tour_skip_caption), color = Xr.TextDim, fontSize = XrType.Caption, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            Pill(stringResource(if (tours.skipAll) R.string.settings_tour_skipped else R.string.settings_tour_skip_all), selected = !tours.skipAll) { if (!tours.skipAll) app.tours.skipAll() }
            Divider(Modifier.padding(vertical = 14.dp))
            Text(stringResource(R.string.settings_tour_reset_title), color = Xr.Text, fontSize = XrType.Body)
            Text(
                stringResource(R.string.settings_tour_reset_caption),
                color = Xr.TextDim, fontSize = XrType.Caption, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            Pill(stringResource(R.string.settings_tour_reset_all), selected = true) { app.tours.resetAll() }
        }
    }
}
