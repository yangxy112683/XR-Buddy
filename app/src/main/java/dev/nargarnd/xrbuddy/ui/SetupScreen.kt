package dev.nargarnd.xrbuddy.ui

import androidx.compose.ui.res.stringResource
import dev.nargarnd.xrbuddy.R

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nargarnd.xrbuddy.XrBuddyApp
import dev.nargarnd.xrbuddy.session.KeyAccessibilityService
import dev.nargarnd.xrbuddy.setup.SetupModel
import dev.nargarnd.xrbuddy.shell.ShellClient
import dev.nargarnd.xrbuddy.ui.theme.Divider
import dev.nargarnd.xrbuddy.ui.theme.Pill
import dev.nargarnd.xrbuddy.ui.theme.SectionLabel
import dev.nargarnd.xrbuddy.ui.theme.StatusDot
import dev.nargarnd.xrbuddy.ui.theme.SubScreenHeader
import dev.nargarnd.xrbuddy.ui.theme.Xr
import dev.nargarnd.xrbuddy.ui.theme.XrCard

@Composable
internal fun SetupScreen(onBack: () -> Unit, onWizard: () -> Unit) {
    val context = LocalContext.current
    val app = XrBuddyApp.from(context)
    val shellState by app.shell.state.collectAsStateWithLifecycle()
    val display by app.displays.display.collectAsStateWithLifecycle()
    val setup = rememberSetupStatus()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val phoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { app.session.calls.start() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SubScreenHeader(stringResource(R.string.setup_title), onBack)
        XrCard {
            Text(stringResource(R.string.setup_wizard_intro), color = Xr.TextMuted, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Pill(stringResource(R.string.setup_run_wizard), selected = true, onClick = onWizard)
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Xr.Surface)) {
            SetupItem(
                stringResource(R.string.setup_shizuku_service), setup.shizuku,
                detail = when (val s = shellState) {
                    ShellClient.State.Unavailable -> stringResource(R.string.setup_shizuku_unavailable)
                    ShellClient.State.NeedsPermission -> stringResource(R.string.setup_shizuku_needs_perm)
                    ShellClient.State.Binding -> stringResource(R.string.setup_shizuku_binding)
                    is ShellClient.State.Ready -> stringResource(R.string.setup_shizuku_ready, s.uid)
                    is ShellClient.State.Failed -> stringResource(R.string.setup_shizuku_failed, s.reason)
                },
                action = stringResource(when (shellState) { ShellClient.State.NeedsPermission -> R.string.common_grant; else -> R.string.common_refresh }),
            ) { if (shellState == ShellClient.State.NeedsPermission) app.shell.requestPermission() else app.shell.refresh() }
            SetupItem(stringResource(R.string.setup_overlay_title), setup.overlay, detail = stringResource(R.string.setup_overlay_detail), action = stringResource(R.string.common_allow)) {
                context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
            }
            SetupItem(stringResource(R.string.setup_notifications_title), setup.notifications, detail = stringResource(R.string.setup_notifications_detail), action = stringResource(R.string.common_grant)) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val keysListed = KeyAccessibilityService.isListed(context)
            val keysConnected by KeyAccessibilityService.connected.collectAsStateWithLifecycle()
            SetupItem(
                stringResource(R.string.setup_keys_title), setup.keys && keysConnected,
                detail = when {
                    setup.keys && keysConnected -> stringResource(R.string.setup_keys_ok)
                    keysListed -> stringResource(R.string.setup_keys_listed_not_running, SetupModel.keysWhere(context))
                    KeyAccessibilityService.wasEnabledOnce(context) -> stringResource(R.string.setup_keys_dropped, SetupModel.keysWhere(context))
                    else -> stringResource(R.string.setup_keys_disabled, SetupModel.keysWhere(context))
                },
                action = stringResource(R.string.common_open_settings),
            ) {
                SetupModel.manualIntent(context, SetupModel.Item.Keys)?.let { context.startActivity(it) }
            }
            SetupItem(stringResource(R.string.setup_phone_title), setup.phone, detail = stringResource(R.string.setup_phone_detail), action = stringResource(R.string.common_grant), divider = false) {
                phoneLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS))
            }
        }

        XrCard {
            SectionLabel(stringResource(R.string.settings_section_glasses_display))
            Spacer(Modifier.height(8.dp))
            Text(
                display?.let { stringResource(R.string.setup_display_connected, it.displayId, it.productName.ifEmpty { it.name }, it.width, it.height) } ?: stringResource(R.string.setup_display_none),
                color = Xr.TextMuted, fontSize = 14.sp,
            )
        }

        XrCard {
            SectionLabel("Shizuku")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(stringResource(R.string.common_refresh)) { app.shell.refresh() }
                Pill(stringResource(R.string.setup_open_shizuku)) {
                    val i = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (i != null) context.startActivity(i) else app.log.log("Shizuku app not installed")
                }
            }
        }

        Text(
            stringResource(R.string.setup_usb_always_hint),
            color = Xr.TextDim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun SetupItem(title: String, ok: Boolean, detail: String, action: String, divider: Boolean = true, onAction: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusDot(if (ok) Xr.Good else Xr.Bad)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Xr.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, color = Xr.TextDim, fontSize = 13.sp)
            }
            if (!ok) { Spacer(Modifier.width(10.dp)); Pill(action, selected = true, onClick = onAction) }
        }
        if (divider) Divider(Modifier.padding(horizontal = 20.dp))
    }
}
