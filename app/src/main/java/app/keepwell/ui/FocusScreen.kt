package app.keepwell.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.keepwell.core.Actions
import app.keepwell.core.GameState
import app.keepwell.core.Village
import app.keepwell.ui.kit.BackButton
import app.keepwell.ui.kit.ButtonSize
import app.keepwell.ui.kit.ButtonTone
import app.keepwell.ui.kit.FramedPanel
import app.keepwell.ui.kit.Kw
import app.keepwell.ui.kit.KwButton
import app.keepwell.ui.kit.KwColors
import app.keepwell.ui.kit.KwFill
import app.keepwell.ui.kit.KwIcon
import app.keepwell.ui.kit.KwTextShadow
import app.keepwell.ui.kit.LabeledProgressBar
import app.keepwell.ui.kit.SectionLabel
import app.keepwell.ui.kit.SegmentedChoice

/**
 * A focus session puts the builders to work: every minute is one ember, with a bonus for finishing.
 * Switching to another app ends the session early at half the minutes; locking the phone does not.
 * Nothing earned is taken away.
 */
@Composable
fun FocusScreen(vm: GameUi, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        World(see = true) {
            VillageScene(vm.state, Modifier.fillMaxSize(), rememberIsoCam(centre = Village.SIZE / 2f + 1f, half = 9f, reach = Village.OPEN.last() / 2f))
        }
        Mist(bottom = 360.dp)
        FocusHud(vm, onBack)
    }
}

/** The session over the village: the clock while it runs, the lengths to pick while it does not. */
@Composable
fun FocusHud(vm: GameUi, onBack: () -> Unit) {
    val left = vm.focusSecondsLeft
    val running = left != null
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            BasicText(
                if (running) "Builders at work" else "Focus",
                Modifier.padding(start = 14.dp),
                style = Kw.type.display.copy(fontSize = Kw.type.display.fontSize * 0.85f, color = KwColors.LightCream, shadow = KwTextShadow.Embossed),
            )
        }
        // Before a start the picker below explains the session, so the notes up here are only for a running one.
        if (running) {
            LightNote("Lock the phone if you like. Switching apps ends the session early, at half the embers.", Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp))
            builderLine(vm.state, true)?.let { LightNote(it, Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp)) }
        }
        Spacer(Modifier.weight(1f))
        if (left != null) {
            val total = vm.focusMinutes * 60
            BasicText(
                "%d:%02d".format(left / 60, left % 60),
                Modifier.fillMaxWidth(),
                style = Kw.type.hero.copy(
                    fontFamily = Kw.type.title.fontFamily, fontSize = Kw.type.hero.fontSize * 1.2f, lineHeight = Kw.type.hero.lineHeight * 1.2f,
                    color = Color(0xFFFFF3D6), textAlign = TextAlign.Center, shadow = Shadow(Color(0xFF3A1A0A), Offset(0f, 6f), 0f),
                ),
            )
            FramedPanel(Modifier.padding(16.dp).fillMaxWidth()) {
                val earned = (total - left) / 60
                LabeledProgressBar(1f - left.toFloat() / total, if (earned == 0) "The first ember comes after a minute" else "$earned embers so far", fill = KwFill.Embers)
                Spacer(Modifier.height(12.dp))
                KwButton("Leave early", vm::leaveFocus, Modifier.fillMaxWidth(), tone = ButtonTone.Gold)
            }
        } else {
            FramedPanel(Modifier.padding(16.dp).fillMaxWidth()) { FocusPicker(vm, onOpen = {}) }
        }
    }
}

/**
 * The lengths and the start. While a session runs it offers the way back to it. [onOpen] shows
 * the session; it also runs right after a start.
 */
@Composable
fun ColumnScope.FocusPicker(vm: GameUi, onOpen: () -> Unit) {
    // The countdown notification needs this. A no still lets the session run, with no notification.
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.startFocus() }
    val begin = {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.startFocus() else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        onOpen()
    }
    val left = vm.focusSecondsLeft
    if (left != null) {
        SectionLabel("A session is running")
        Note("%d:%02d left. Builders work %d× faster until it ends.".format(left / 60, left % 60, Village.FOCUS_BUILD_SPEED), Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(12.dp))
        KwButton("Back to the session", onOpen, Modifier.fillMaxWidth(), tone = ButtonTone.Ember, icon = KwIcon.Focus)
        return
    }
    SectionLabel("Focus session")
    Note("Each minute is 1 ember for your builders, +20% if you finish.", Modifier.padding(horizontal = 4.dp))
    builderLine(vm.state, false)?.let { Note(it, Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp), color = KwColors.InkSoft) }
    Spacer(Modifier.height(10.dp))
    val lengths = if (vm.debug) listOf(1, 25, 50) else listOf(10, 25, 50)
    SegmentedChoice(
        lengths.map { if (it == 1) "1 min (demo)" else "$it min" },
        lengths.indexOf(vm.focusPlanned).coerceAtLeast(0),
        { vm.focusPlanned = lengths[it] },
    )
    Spacer(Modifier.height(12.dp))
    KwButton("Start · ${vm.focusPlanned} min", begin, Modifier.fillMaxWidth(), tone = ButtonTone.Ember, size = ButtonSize.Large, icon = KwIcon.Focus)
}

/** What the builders are on and when the first site is done at focus speed, or null when idle. */
private fun builderLine(s: GameState, running: Boolean): String? {
    val first = s.sites.minByOrNull { it.left } ?: return null
    val speed = Village.FOCUS_BUILD_SPEED
    val ready = shortTime(Actions.timeLeft(s, first, true))
    val what = if (first.upgrade) "level ${first.level} of the ${first.kind.label.lowercase()}" else "the ${first.kind.label.lowercase()}"
    val others = if (s.sites.size > 1) " ${s.sites.size - 1} more under way." else ""
    return if (running) "Builders work ${speed}× faster now: $what is ready in $ready.$others"
    else "Builders work ${speed}× faster while you focus: $what would be ready in $ready.$others"
}
