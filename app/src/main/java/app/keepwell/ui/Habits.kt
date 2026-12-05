package app.keepwell.ui

import androidx.compose.foundation.clickable
import app.keepwell.ui.kit.coachTarget
import app.keepwell.ui.kit.rowCard
import app.keepwell.ui.kit.KwIconImage
import app.keepwell.ui.kit.ButtonTone
import app.keepwell.ui.kit.KwButton
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.keepwell.core.Habit
import app.keepwell.core.Rules
import app.keepwell.core.Schedule
import app.keepwell.core.Step
import app.keepwell.core.Task
import app.keepwell.core.Trader
import app.keepwell.core.Window
import app.keepwell.ui.kit.Amount
import app.keepwell.ui.kit.BoxShadow
import app.keepwell.ui.kit.Corners
import app.keepwell.ui.kit.CssRadial
import app.keepwell.ui.kit.HeaderNote
import app.keepwell.ui.kit.Kw
import app.keepwell.ui.kit.KwBrush
import app.keepwell.ui.kit.KwColors
import app.keepwell.ui.kit.KwIcon
import app.keepwell.ui.kit.KwRadius
import app.keepwell.ui.kit.KwShadow
import app.keepwell.ui.kit.Ring
import app.keepwell.ui.kit.RowText
import app.keepwell.ui.kit.SealState
import app.keepwell.ui.kit.SectionLabel
import app.keepwell.ui.kit.SheetTab
import app.keepwell.ui.kit.SheetTabs
import app.keepwell.ui.kit.WaxSeal
import app.keepwell.ui.kit.kwFrame
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * The Today pill over the start banner: a seal per habit, kept or still open. A tap opens the
 * Today sheet, where habits are ticked.
 */
@Composable
fun TodayChip(vm: GameUi, onOpen: () -> Unit) {
    val habits = vm.state.habits
    val kept = habits.count { vm.today in it.doneOn }
    Row(
        Modifier
            .height(30.dp)
            .kwFrame(
                Corners(15.dp), CssRadial(0.5f, 0.3f, true, listOf(0f to Color(0xFFF8EDD2), 1f to Color(0xFFE6CF9E))),
                rings = listOf(Ring(1.5.dp, KwColors.Bronze)),
            )
            .clickable(role = Role.Button, onClickLabel = "Open today", onClick = onOpen)
            .semantics { contentDescription = "Today, $kept of ${habits.size} habits kept" }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        BasicText("Today", Modifier.padding(end = 3.dp), style = Kw.type.section.copy(color = KwColors.Crimson))
        for (h in habits.take(6)) WaxSeal(if (vm.today in h.doneOn) SealState.Kept else SealState.Open, size = 16.dp)
    }
}

/**
 * The next step of the now-task, two minutes at a time. With no task waiting it adds one instead.
 * Starting pays embers before anything is done.
 */
@Composable
fun StartBanner(vm: GameUi, onAddTask: () -> Unit) {
    val task = vm.nowTask
    val left = vm.startSecondsLeft
    val step = task?.nextStep?.text
    StartPill(
        kicker = when {
            task == null -> "Nothing waiting"
            left == null -> "Begin · +${Rules.START_BONUS} embers"
            left > 0 -> "%d:%02d left · tap when done".format(left / 60, left % 60)
            else -> "Time is up · tap when done"
        },
        title = if (task == null) "Add a task" else step ?: task.name,
        onClick = {
            when {
                task == null -> onAddTask()
                left == null -> vm.startNow()
                else -> vm.finishStep()
            }
        },
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
    )
}

/**
 * The kit's EmberPill, kept to one line: its title wraps, and a long step name then clips inside
 * the 58 dp pill. Here the kicker and the title each end in an ellipsis instead.
 */
@Composable
private fun StartPill(kicker: String, title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(58.dp)
            .kwFrame(
                Corners(KwRadius.Card), KwBrush.vertical(KwColors.EmberPillHi, KwColors.EmberLo),
                rings = KwShadow.TileRings.let { listOf(Ring(2.5.dp, KwColors.BronzeHi), it[1]) },
                shadows = listOf(BoxShadow(y = 0.dp, blur = 18.dp, color = Color(0x73FF8A1F))) + KwShadow.Gloss,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(16.dp).drawBehind {
                val p = Path().apply {
                    moveTo(size.width * 0.3f, size.height * 0.175f)
                    lineTo(size.width * 0.8f, size.height * 0.5f)
                    lineTo(size.width * 0.3f, size.height * 0.825f)
                    close()
                }
                drawPath(p, Color.White)
            },
        )
        Column {
            BasicText(kicker, style = Kw.type.caption.copy(color = Color(0xFFFFE1B0)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                title, style = Kw.type.title.copy(color = Color.White, shadow = Shadow(Color(0x4D000000), Offset(0f, 4f), 4f)),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A new task to add from the start banner. */
fun newTaskDraft(vm: GameUi) = Draft.TaskDraft(Task(vm.newId(), "", listOf(Step(""))), isNew = true)

/**
 * The day's list: habits to tick, tasks to start, and the focus session. A tap ticks a habit or
 * starts the now-task; a long press opens the editor.
 */
@Composable
fun TodaySheet(
    vm: GameUi,
    visible: Boolean,
    tab: Int,
    onTab: (Int) -> Unit,
    onClose: () -> Unit,
    onEdit: (Draft) -> Unit,
    onFocus: () -> Unit,
    onTrader: () -> Unit = {},
) {
    val s = vm.state
    val today = vm.today
    val open = s.tasks.filterNot { it.isDone }
    Sheet(
        visible, onClose, "Today",
        leading = { HeaderNote(dateLine(today)) },
        bottomBar = {
            SheetTabs(
                listOf(
                    SheetTab("${s.habits.count { today in it.doneOn }}/${s.habits.size}", "Habits"),
                    SheetTab("${open.size}", "Tasks"),
                    SheetTab(vm.focusSecondsLeft?.let { "%d:%02d".format(it / 60, it % 60) } ?: "${vm.focusPlanned} min", "Focus"),
                ),
                tab, onTab,
            )
        },
    ) {
        when (tab) {
            0 -> HabitList(vm, onEdit, onTrader)
            1 -> TaskList(vm, onEdit)
            else -> FocusPicker(vm, onOpen = onFocus)
        }
    }
}

@Composable
private fun ColumnScope.HabitList(vm: GameUi, onEdit: (Draft) -> Unit, onTrader: () -> Unit) {
    val today = vm.today
    val at = vm.timeOfDay
    val haptics = LocalHapticFeedback.current
    val habits = vm.state.habits
    // A timed habit whose window is open now leads the list on its own card: it is the one thing
    // that cannot wait.
    val live = habits.filter { it.window?.contains(at) == true && today !in it.doneOn }
    for (h in live) {
        Box(Modifier.coachTarget("habit:${h.id}")) { LiveHabit(vm, h, onEdit, onTrader) }
        Spacer(Modifier.height(10.dp))
    }
    SectionLabel("Habits · ${habits.count { today in it.doneOn }} of ${habits.size} kept")
    for (h in habits) {
        if (h in live) continue
        val done = today in h.doneOn
        val closed = !done && h.window != null && !h.window.contains(at)
        TapRow(
            onClick = { if (!done) { if (!closed) haptics.performHapticFeedback(HapticFeedbackType.Confirm); vm.checkHabit(h.id) } },
            clickLabel = if (done) "${h.name} is done today" else "Mark ${h.name} done",
            onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onEdit(Draft.HabitDraft(h, isNew = false)) },
            longClickLabel = "Edit ${h.name}",
            faded = done || closed, vertical = 6.dp,
            modifier = Modifier.coachTarget("habit:${h.id}"),
        ) {
            WaxSeal(if (done) SealState.Kept else SealState.Open)
            RowText(h.name, habitMeta(h, today, done, at), Modifier.weight(1f), titleColor = if (done || closed) KwColors.InkFaint else KwColors.Ink)
            val n = Rules.habitReward(h, today)
            Amount(h.yields.icon, "+$n", Modifier.clearAndSetSemantics { contentDescription = "brings $n ${h.yields.label}" })
        }
        Spacer(Modifier.height(6.dp))
    }
    // The day's list shows the now-task under the habits; the Tasks tab has the rest.
    vm.nowTask?.let {
        SectionLabel("Task")
        TaskRow(vm, it, now = true, onEdit)
        Spacer(Modifier.height(6.dp))
    }
    AddRow(vm, onEdit)
    Note("Long press a habit or task to change it.", Modifier.padding(top = 10.dp, start = 4.dp), small = true)
}

/**
 * A timed habit with its window open: what it brings, the time left and a button to keep it. While
 * the trader's cart stands by the Hearth, a line under it opens his sheet.
 */
@Composable
private fun LiveHabit(vm: GameUi, h: Habit, onEdit: (Draft) -> Unit, onTrader: () -> Unit) {
    val w = h.window ?: return
    val at = vm.timeOfDay
    val haptics = LocalHapticFeedback.current
    val left = Duration.between(at, w.closes).toMinutes().coerceAtLeast(0)
    Column(
        Modifier.fillMaxWidth().rowCard(live = true)
            .combinedClickable(
                onClick = {}, onLongClickLabel = "Edit ${h.name}",
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onEdit(Draft.HabitDraft(h, isNew = false)) },
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Medal(KwIcon.Timer)
            RowText(h.name, "Open ${clockText(w.opens)} to ${clockText(w.closes)} · $left min left", Modifier.weight(1f), large = true)
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val n = Rules.habitReward(h, vm.today)
                Amount(h.yields.icon, "+$n", Modifier.clearAndSetSemantics { contentDescription = "brings $n ${h.yields.label}" })
                Amount(KwIcon.Embers, "+${Rules.TIMED_EMBERS}", Modifier.clearAndSetSemantics { contentDescription = "and ${Rules.TIMED_EMBERS} embers for keeping it in its window" })
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WaxSeal(SealState.Now, size = 40.dp)
            KwButton(
                "Keep it now", { haptics.performHapticFeedback(HapticFeedbackType.Confirm); vm.checkHabit(h.id) },
                Modifier.weight(1f).semantics { role = Role.Button }, tone = ButtonTone.Ember,
            )
        }
        if (Trader.here(vm.state, at)) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(KwColors.RowLine))
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open the trader", onClick = onTrader).padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KwIconImage(KwIcon.Trader, 28.dp)
                Note("The trader stands by the Hearth until ${clockText(w.closes.plusMinutes(Trader.STAYS.toLong()))}", Modifier.weight(1f), small = true)
                KwIconImage(KwIcon.Forward, 22.dp)
            }
        }
    }
}

@Composable
private fun ColumnScope.TaskList(vm: GameUi, onEdit: (Draft) -> Unit) {
    val open = vm.state.tasks.filterNot { it.isDone }
    SectionLabel(if (open.size == 1) "Task" else "Tasks · ${open.size} open")
    open.forEachIndexed { i, t ->
        TaskRow(vm, t, now = i == 0, onEdit)
        Spacer(Modifier.height(6.dp))
    }
    if (open.isEmpty()) Note("No task waiting. Add one and start small.", Modifier.padding(4.dp))
    AddRow(vm, onEdit)
}

/** A task: the now-task starts on a tap, any other moves to the front. A long press edits it. */
@Composable
private fun TaskRow(vm: GameUi, t: Task, now: Boolean, onEdit: (Draft) -> Unit) {
    val haptics = LocalHapticFeedback.current
    TapRow(
        onClick = if (now) vm::startNow else ({ vm.pinTask(t.id) }),
        clickLabel = if (now) "Start ${t.name}" else "Do ${t.name} first",
        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onEdit(Draft.TaskDraft(t, isNew = false)) },
        longClickLabel = "Edit ${t.name}",
        faded = !now, vertical = 6.dp,
    ) {
        Medal(KwIcon.Begin, 36.dp)
        RowText(t.name, if (now) "Next step: ${t.nextStep?.text.orEmpty()}" else "Tap to do this first", Modifier.weight(1f))
        if (now) Amount(KwIcon.Embers, "+${Rules.START_BONUS}")
    }
}

@Composable
private fun AddRow(vm: GameUi, onEdit: (Draft) -> Unit) {
    TapRow({ onEdit(Draft.HabitDraft(Habit(vm.newId(), ""), isNew = true)) }, clickLabel = "Add a habit or task", vertical = 6.dp) {
        Medal(KwIcon.Plus, 36.dp)
        RowText("New habit or task", null, Modifier.weight(1f))
    }
}

/** "07:15", the way the habit editor shows times. */
fun clockText(t: LocalTime): String = t.format(DateTimeFormatter.ofPattern("HH:mm"))

/** Where a timed habit's window stands at [at]: before it, open, or closed for the day. */
private fun windowLine(w: Window, at: LocalTime): String = when {
    at.isBefore(w.opens) -> "Opens at ${clockText(w.opens)}"
    w.contains(at) -> "Open until ${clockText(w.closes)}"
    else -> "Closed today. Its window was ${clockText(w.opens)} to ${clockText(w.closes)}"
}

private fun habitMeta(h: Habit, today: LocalDate, done: Boolean, at: LocalTime): String = when (val s = h.schedule) {
    Schedule.Daily -> if (done) "Kept today" else h.window?.let { windowLine(it, at) } ?: "Every day"
    is Schedule.TimesPerWeek -> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = "${h.doneOn.count { !it.isBefore(monday) }} of ${s.times} this week"
        h.window?.takeIf { !done }?.let { "$week · ${windowLine(it, at)}" } ?: week
    }
}
