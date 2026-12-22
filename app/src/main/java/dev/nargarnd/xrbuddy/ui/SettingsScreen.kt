package dev.nargarnd.xrbuddy.ui

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.sp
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
import android.app.LocaleManager
import android.content.Intent
import android.os.LocaleList
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.nargarnd.xrbuddy.R
import dev.nargarnd.xrbuddy.session.SessionService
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

/** Glasses display densities worth offering; 240 is the "Calm cockpit" design density. */
private val DENSITIES = listOf(200, 240, 280, 320)

/** Settings ("Calm cockpit" A): everyday choices first; setup, diagnostics and the technical knobs a row away. */
@Composable
internal fun SettingsScreen(onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val app = XrBuddyApp.from(context)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    val setup = rememberSetupStatus()
    var pickApp by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SubScreenHeader(stringResource(R.string.settings_title), onBack)
        val caps by app.glasses.capabilities.collectAsStateWithLifecycle()

        XrCard {
            SectionLabel(stringResource(R.string.settings_section_language))
        XrCard {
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
                if (app.session.state.value is SessionManager.State.Active || app.displays.display.value != null) {
                    runCatching {
                        context.startService(Intent(context, SessionService::class.java).setAction(SessionService.ACTION_REFRESH_NOTIFICATION))
                    }
                }
            }
            Text(stringResource(R.string.settings_language_caption), color = Xr.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        SectionLabel(stringResource(R.string.settings_section_session))
            Spacer(Modifier.height(4.dp))
            ToggleRow(stringResource(R.string.settings_auto_start), settings.autoStart) { v -> app.session.updateSettings { it.copy(autoStart = v) } }
            Divider()
            ToggleRow(stringResource(R.string.settings_open_trackpad_on_start), settings.openTrackpadOnStart) { v -> app.session.updateSettings { it.copy(openTrackpadOnStart = v) } }
            Divider()
            AvailableWhen(if (caps.dof) null else stringResource(R.string.settings_needs_viture)) {
                ToggleRow(stringResource(R.string.settings_native_3dof), settings.applyGlassesMode, caption = stringResource(R.string.settings_native_3dof_caption)) { v -> app.session.updateSettings { it.copy(applyGlassesMode = v) } }
            }
            Divider()
            val launchLabel = remember(settings.launchOnConnect) {
                settings.launchOnConnect?.let { flat ->
                    ComponentName.unflattenFromString(flat)?.let { c -> runCatching { context.packageManager.getActivityInfo(c, 0).loadLabel(context.packageManager).toString() }.getOrNull() }
                }
            }
            ValueRow(stringResource(R.string.settings_open_on_connect), launchLabel ?: stringResource(R.string.common_nothing), onClick = { pickApp = true })
        }

        XrCard {
            SectionLabel(stringResource(R.string.settings_section_3d_hud))
            Spacer(Modifier.height(12.dp))
            DepthAndHudControls(app)
            Divider()
            NpuControls(app)
        }

        XrCard {
            SectionLabel(stringResource(R.string.settings_section_trackpad))
            Spacer(Modifier.height(12.dp))
            ValueSlider(stringResource(R.string.settings_pointer_speed), settings.pointerSpeed, 0.5f..2f, 14, { "%.1f×".format(it) }) { v -> app.session.updateSettings { it.copy(pointerSpeed = v) } }
            Spacer(Modifier.height(8.dp))
            ValueSlider(stringResource(R.string.settings_scroll_speed), settings.scrollSpeed, 0.5f..2f, 14, { "%.1f×".format(it) }) { v -> app.session.updateSettings { it.copy(scrollSpeed = v) } }
            Spacer(Modifier.height(4.dp))
            ToggleRow(stringResource(R.string.settings_dim_phone), settings.dimTrackpad, caption = stringResource(R.string.settings_dim_phone_caption)) { v -> app.session.updateSettings { it.copy(dimTrackpad = v) } }
        }

        XrCard {
            SectionLabel(stringResource(R.string.settings_section_glasses_display))
            Spacer(Modifier.height(4.dp))
            AvailableWhen(if (caps.refresh120) null else stringResource(R.string.settings_refresh_120_unavailable)) {
                ToggleRow(stringResource(R.string.settings_refresh_120), settings.refresh120, caption = stringResource(R.string.settings_refresh_120_caption)) { v -> app.session.setRefresh120(v) }
            }
            Divider()
            // The Beast's USB audio crackles on some phones, its DisplayPort audio doesn't.
            val displayAudio by app.session.audio.displayAudio.collectAsStateWithLifecycle()
            val glassesDisplay by app.displays.display.collectAsStateWithLifecycle()
            AvailableWhen(if (displayAudio != null || glassesDisplay == null) null else stringResource(R.string.settings_display_audio_unavailable)) {
                ToggleRow(stringResource(R.string.settings_display_audio), settings.displayAudio, caption = stringResource(R.string.settings_display_audio_caption)) { v ->
                    app.session.updateSettings { it.copy(displayAudio = v) }
                }
            }
            Divider()
            // The Beast's camera lowers its frame rate to expose longer, even in a lit room (#53).
            AvailableWhen(if (caps.camera) null else stringResource(R.string.settings_camera_unavailable)) {
                ToggleRow(stringResource(R.string.settings_camera_smooth), settings.cameraSmooth, caption = stringResource(R.string.settings_camera_smooth_caption)) { v ->
                    app.session.updateSettings { it.copy(cameraSmooth = v) }
                }
            }
            Divider()
            // Android 17 keeps its own value whatever is set; the switch then shows that value.
            val letterboxForced by app.session.letterboxForced.collectAsStateWithLifecycle()
            AvailableWhen(if (letterboxForced != null) stringResource(R.string.settings_letterbox_forced) else null) {
                ToggleRow(stringResource(R.string.settings_letterbox), letterboxForced ?: settings.display.ignoreOrientation, caption = stringResource(R.string.settings_letterbox_caption)) { v ->
                    app.session.updateSettings { it.copy(display = it.display.copy(ignoreOrientation = v)) }
                }
            }
            Divider()
            ValueRow(stringResource(R.string.settings_density), stringResource(R.string.settings_density_value, settings.display.density), mono = true)
            Segmented(
                DENSITIES.map { it to "$it" }, selected = settings.display.density,
                modifier = Modifier.padding(bottom = 10.dp),
            ) { d -> app.session.updateSettings { it.copy(display = it.display.copy(density = d)) } }
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Xr.Surface)) {
            ChevronRow(
                stringResource(R.string.main_row_setup),
                trailing = if (setup.missing == 0) stringResource(R.string.main_setup_all_good) else stringResource(R.string.main_setup_to_fix, setup.missing),
                trailingColor = if (setup.missing == 0) Xr.Good else Xr.Warn,
            ) { onOpen(Screen.Setup) }
            ChevronRow(stringResource(R.string.settings_row_diagnostics)) { onOpen(Screen.Diagnostics) }
            ChevronRow(stringResource(R.string.settings_row_advanced), trailing = stringResource(R.string.settings_row_advanced_trailing), divider = false) { onOpen(Screen.Advanced) }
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
                        Text(stringResource(R.string.common_nothing), Modifier.fillMaxWidth().padding(vertical = 12.dp).clickable {
                            app.session.updateSettings { it.copy(launchOnConnect = null) }; pickApp = false
                        })
                    }
                    items(apps) { a ->
                        Text(a.label, Modifier.fillMaxWidth().padding(vertical = 12.dp).clickable {
                            app.session.updateSettings { it.copy(launchOnConnect = a.component.flattenToString()) }; pickApp = false
                        })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickApp = false }) { Text(stringResource(R.string.common_close)) } },
        )
    }
}

/** Settings › Advanced: link policy, SDK log level and experiments. */
@Composable
internal fun AdvancedSettingsScreen(onBack: () -> Unit) {
    val app = XrBuddyApp.from(LocalContext.current)
    val settings by app.session.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SubScreenHeader(stringResource(R.string.settings_advanced_title), onBack)
        XrCard {
            // The USB link and SDK log are VITURE's.
            val vitureOnly = if (app.viture != null) null else stringResource(R.string.settings_viture_only)
            AvailableWhen(vitureOnly) { Column {
            ValueRow(
                stringResource(R.string.settings_usb_link),
                when (settings.linkPolicy) {
                    SessionManager.LinkPolicy.OnDemand -> stringResource(R.string.settings_usb_link_on_demand)
                    SessionManager.LinkPolicy.DuringSession -> stringResource(R.string.settings_usb_link_held_session)
                    SessionManager.LinkPolicy.Always -> stringResource(R.string.settings_usb_link_always_held)
                },
            )
            Segmented(
                SessionManager.LinkPolicy.entries.map { it.ordinal to stringResource(when (it) { SessionManager.LinkPolicy.OnDemand -> R.string.settings_usb_link_seg_on_demand; SessionManager.LinkPolicy.DuringSession -> R.string.settings_usb_link_seg_session; SessionManager.LinkPolicy.Always -> R.string.settings_usb_link_seg_always }) },
                selected = settings.linkPolicy.ordinal,
            ) { i -> app.session.updateSettings { it.copy(linkPolicy = SessionManager.LinkPolicy.entries[i]) } }
            Text(
                stringResource(R.string.settings_usb_link_caption),
                color = Xr.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            )
            Divider()
            ValueRow(stringResource(R.string.settings_sdk_log), listOf(stringResource(R.string.settings_sdk_log_off), stringResource(R.string.settings_sdk_log_errors), stringResource(R.string.settings_sdk_log_info), stringResource(R.string.settings_sdk_log_debug)).getOrElse(settings.sdkLogLevel) { "?" })
            Segmented(
                listOf(0 to stringResource(R.string.settings_sdk_log_off), 1 to stringResource(R.string.settings_sdk_log_errors), 2 to stringResource(R.string.settings_sdk_log_info), 3 to stringResource(R.string.settings_sdk_log_debug)),
                selected = settings.sdkLogLevel,
                modifier = Modifier.padding(bottom = 10.dp),
            ) { v -> app.session.updateSettings { it.copy(sdkLogLevel = v) } }
            } }
            Divider()
            ToggleRow(stringResource(R.string.settings_draw_cursor), settings.drawCursor, caption = stringResource(R.string.settings_draw_cursor_caption)) { v -> app.session.updateSettings { it.copy(drawCursor = v) } }
            Divider()
            ValueRow(stringResource(R.string.settings_glasses_picture), pictureLabel(settings.picturePath))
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
                        color = Xr.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                    )
                }
            }
            Divider()
            AvailableWhen(if (dev.nargarnd.xrbuddy.session.PhoneProfile.hasXiaomiRecents) null else stringResource(R.string.settings_xiaomi_only)) { ToggleRow(stringResource(R.string.settings_xiaomi_recents), settings.useXiaomiRecents, caption = stringResource(R.string.settings_xiaomi_recents_caption)) { v -> app.session.updateSettings { it.copy(useXiaomiRecents = v) } } }
        }
    }
}

/** The label of a [PicturePath] in Settings. */
@Composable
private fun pictureLabel(path: PicturePath): String = stringResource(when (path) {
    PicturePath.Auto -> R.string.settings_picture_auto
    PicturePath.Composed -> R.string.settings_picture_composed
    PicturePath.Mirror -> R.string.settings_picture_mirror
})

/** What a [PicturePath] does, under the choice. */
@Composable
private fun pictureCaption(path: PicturePath): String = stringResource(when (path) {
    PicturePath.Auto -> R.string.settings_picture_auto_caption
    PicturePath.Composed -> R.string.settings_picture_composed_caption
    PicturePath.Mirror -> R.string.settings_picture_mirror_caption
})
