package dev.nargarnd.xrbuddy.ui

import androidx.annotation.StringRes
import dev.nargarnd.xrbuddy.R
import dev.nargarnd.xrbuddy.tour.Tour
import dev.nargarnd.xrbuddy.tour.Tours

/** The main screen's pages. Settings and its subsections are listed in [SETTINGS_SECTIONS]. */
internal enum class Screen {
    Home, Sbs, Setup, Wizard, Settings,
    Settings3D, SettingsCamera, Diagnostics, SettingsDisplay, SettingsHud, SettingsSession, SettingsSound, SettingsTrackpad,
    SpaceSettings, SpaceCalibrate, Advanced, SettingsTour, HeadCheck,
}

/** A row of Settings: the subsection it opens, its title, and what is inside (shown on its right). */
internal data class SettingsSection(
    val screen: Screen,
    val title: String,
    val inside: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val insideRes: Int,
)

/**
 * Settings' rows: A to Z, then Advanced at the end (#120). The hints are short, to fit at the
 * default font size in the phone layout; a longer one ends with "…"
 * ([dev.nargarnd.xrbuddy.ui.theme.ChevronRow]).
 */
internal val SETTINGS_SECTIONS = listOf(
    SettingsSection(Screen.Settings3D, "3D", "Depth, NPU", R.string.settings_nav_3d, R.string.settings_nav_3d_inside),
    SettingsSection(Screen.SettingsTour, "App tour", "Skip, reset", R.string.settings_nav_tour, R.string.settings_nav_tour_inside),
    SettingsSection(Screen.SettingsCamera, "Camera", "Smoother camera", R.string.settings_nav_camera, R.string.settings_nav_camera_inside),
    SettingsSection(Screen.Diagnostics, "Diagnostics & logs", "Log, tools", R.string.settings_nav_diagnostics, R.string.settings_nav_diagnostics_inside),
    SettingsSection(Screen.SettingsDisplay, "Display", "120 Hz, density, cursor", R.string.settings_nav_display, R.string.settings_nav_display_inside),
    SettingsSection(Screen.SettingsHud, "HUD", "Colour, fill, glow, strokes", R.string.settings_nav_hud, R.string.settings_nav_hud_inside),
    SettingsSection(Screen.SettingsSession, "Session", "Start, trackpad, head tracking, app", R.string.settings_nav_session, R.string.settings_nav_session_inside),
    SettingsSection(Screen.SettingsSound, "Sound", "Display link audio", R.string.settings_nav_sound, R.string.settings_nav_sound_inside),
    SettingsSection(Screen.SettingsTrackpad, "Trackpad", "Pointer, scroll, mouse", R.string.settings_nav_trackpad, R.string.settings_nav_trackpad_inside),
    SettingsSection(Screen.SpaceSettings, "XR Space", "Calibrate, text size", R.string.settings_nav_space, R.string.settings_nav_space_inside),
    SettingsSection(Screen.Advanced, "Advanced", "USB, SDK log, picture", R.string.settings_nav_advanced, R.string.settings_nav_advanced_inside),
)

/**
 * The tour of [screen] (#122). The guided setup, the calibration and the head tracking check (each a
 * list of steps already) and Settings › App tour have none, nor do the Settings subsections whose labels and captions say
 * all there is to say (3D, Camera, HUD, Session, Trackpad).
 */
internal fun tourOf(screen: Screen): Tour? = when (screen) {
    Screen.Home -> Tours.Main
    Screen.Sbs -> Tours.Sbs
    Screen.Setup -> Tours.Setup
    Screen.Settings -> Tours.Settings
    Screen.Diagnostics -> Tours.Diagnostics
    Screen.SettingsDisplay -> Tours.SettingsDisplay
    Screen.SettingsSound -> Tours.SettingsSound
    Screen.SpaceSettings -> Tours.SpaceSettings
    Screen.Advanced -> Tours.Advanced
    Screen.Wizard, Screen.SpaceCalibrate, Screen.SettingsTour, Screen.HeadCheck -> null
    Screen.Settings3D, Screen.SettingsCamera, Screen.SettingsHud, Screen.SettingsSession, Screen.SettingsTrackpad -> null
}

/** Where Back goes from [screen]: a subsection returns to Settings, the calibration to XR Space, the head tracking check to Diagnostics, the rest to Home. */
internal fun parentOf(screen: Screen): Screen = when {
    screen == Screen.SpaceCalibrate -> Screen.SpaceSettings
    screen == Screen.HeadCheck -> Screen.Diagnostics
    SETTINGS_SECTIONS.any { it.screen == screen } -> Screen.Settings
    else -> Screen.Home
}
