package app.keepwell.ui

import android.Manifest
import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.keepwell.core.Goal
import app.keepwell.core.Habit
import app.keepwell.core.Res
import app.keepwell.core.Schedule
import app.keepwell.core.Step
import app.keepwell.core.Task
import app.keepwell.core.NightWatch
import app.keepwell.ui.kit.BackButton
import app.keepwell.ui.kit.BoxShadow
import app.keepwell.ui.kit.ButtonTone
import app.keepwell.ui.kit.ChoiceCard
import app.keepwell.ui.kit.CloseButton
import app.keepwell.ui.kit.Corners
import app.keepwell.ui.kit.FieldLabel
import app.keepwell.ui.kit.GhostButton
import app.keepwell.ui.kit.Kw
import app.keepwell.ui.kit.KwBrush
import app.keepwell.ui.kit.KwColors
import app.keepwell.ui.kit.KwIcon
import app.keepwell.ui.kit.KwIconImage
import app.keepwell.ui.kit.KwRadius
import app.keepwell.ui.kit.KwStepper
import app.keepwell.ui.kit.KwToggle
import app.keepwell.ui.kit.Ring
import app.keepwell.ui.kit.RowText
import app.keepwell.ui.kit.SealState
import app.keepwell.ui.kit.SegmentedChoice
import app.keepwell.ui.kit.SheetFoot
import app.keepwell.ui.kit.WaxSeal
import app.keepwell.ui.kit.kwFrame
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import app.keepwell.core.Window

/** What the editor sheet is working on. A new draft can switch between habit and task. */
sealed interface Draft {
    val isNew: Boolean

    data class HabitDraft(val habit: Habit, override val isNew: Boolean) : Draft
    data class TaskDraft(val task: Task, override val isNew: Boolean) : Draft
}

/**
 * One sheet for adding and editing habits and tasks. Saving is the one gold action; deleting
 * needs a second tap, because it cannot be undone (what the habit earned stays either way).
 */
@Composable
fun EditorSheet(
    visible: Boolean,
    start: Draft?,
    newId: () -> String,
    onSaveHabit: (Habit) -> Unit,
    onSaveTask: (Task) -> Unit,
    onDelete: (Draft) -> Unit,
    onClose: () -> Unit,
    /** A word from the first-run tour over the fields, or null. */
    tip: (@Composable () -> Unit)? = null,
) {
    var draft by remember(start) { mutableStateOf(start) }
    val d = draft
    if (d == null) { Sheet(visible, onClose, "") {}; return }
    val kind = if (d is Draft.HabitDraft) "habit" else "task"
    val valid = when (d) {
        is Draft.HabitDraft -> d.habit.name.isNotBlank()
        is Draft.TaskDraft -> d.task.name.isNotBlank() && d.task.steps.any { it.text.isNotBlank() }
    }
    var armed by remember(d.isNew, d is Draft.HabitDraft, start) { mutableStateOf(false) }
    Sheet(
        visible, onClose,
        when {
            d is Draft.HabitDraft && d.isNew -> "New habit"
            d is Draft.HabitDraft -> "Edit habit"
            d.isNew -> "New task"
            else -> "Edit task"
        },
        leading = { BackButton(onClose, Modifier.semantics { role = Role.Button; contentDescription = "Back" }) },
        closable = false,
        bottomBar = {
            SheetFoot {
                if (!d.isNew) GhostButton(if (armed) "Sure?" else "Delete", { if (armed) onDelete(d) else armed = true }, Modifier.semantics { role = Role.Button })
                ActButton(
                    if (d.isNew) "Add $kind" else "Save $kind",
                    {
                        when (d) {
                            is Draft.HabitDraft -> onSaveHabit(d.habit)
                            is Draft.TaskDraft -> onSaveTask(d.task)
                        }
                    },
                    Modifier.weight(1f), tone = ButtonTone.Gold, enabled = valid,
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(KwColors.Crimson, KwColors.Crimson.copy(alpha = 0.3f))) {
            if (tip != null && d is Draft.HabitDraft) {
                Spacer(Modifier.height(10.dp))
                tip()
            }
            if (d.isNew) {
                Spacer(Modifier.height(10.dp))
                SegmentedChoice(listOf("Habit", "Task"), if (d is Draft.HabitDraft) 0 else 1, { i ->
                    draft = if (i == 0) Draft.HabitDraft(Habit(newId(), nameOf(d)), true)
                    else Draft.TaskDraft(Task(newId(), nameOf(d), listOf(Step(""))), true)
                })
            }
            when (d) {
                is Draft.HabitDraft -> HabitFields(d.habit) { draft = d.copy(habit = it) }
                is Draft.TaskDraft -> TaskFields(d.task) { draft = d.copy(task = it) }
            }
            if (armed) Warning("Tap Sure? to delete. What it earned stays.", Modifier.padding(top = 10.dp, start = 4.dp))
        }
    }
}

private fun nameOf(d: Draft) = when (d) {
    is Draft.HabitDraft -> d.habit.name
    is Draft.TaskDraft -> d.task.name
}

@Composable
private fun ColumnScope.HabitFields(h: Habit, onChange: (Habit) -> Unit) {
    FieldLabel("Name")
    EditWell(h.name, "Read, stretch, water the plants") { onChange(h.copy(name = it)) }
    FieldLabel("Brings the village")
    val yields = Res.FromHabits
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in yields) {
            ChoiceCard(
                r.icon, r.label.capitalised(), h.yields == r, { onChange(h.copy(yields = r)) },
                Modifier.weight(1f).semantics { role = Role.RadioButton },
            )
        }
    }
    Note(
        when (h.yields) {
            Res.Timber -> "Builds every building, tower and wall."
            else -> "Trains your troops and pays for the hearth and forge research."
        },
        Modifier.padding(top = 4.dp, start = 4.dp), small = true,
    )
    FieldLabel("How often")
    val times = (h.schedule as? Schedule.TimesPerWeek)?.times
    SegmentedChoice(listOf("Every day", "Times a week"), if (times == null) 0 else 1, { i ->
        onChange(h.copy(schedule = if (i == 0) Schedule.Daily else Schedule.TimesPerWeek(times ?: 3)))
    })
    if (times != null) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RowText("$times ${if (times == 1) "time" else "times"} a week", "Any days", Modifier.weight(1f))
            KwStepper(
                "$times",
                { onChange(h.copy(schedule = Schedule.TimesPerWeek(times - 1))) },
                { onChange(h.copy(schedule = Schedule.TimesPerWeek(times + 1))) },
                canDecrement = times > 1, canIncrement = times < 6,
            )
        }
    }
    FieldLabel("Goal")
    // Four cards fit a row only with short names; a second tap on the chosen one clears it.
    val short = mapOf(Goal.Sleep to "Sleep", Goal.Exercise to "Exercise", Goal.Study to "Study", Goal.Other to "Other")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (g in Goal.entries) {
            ChoiceCard(
                g.kind.icon, short.getValue(g), h.goal == g, { onChange(h.copy(goal = if (h.goal == g) null else g)) },
                Modifier.weight(1f).semantics { role = Role.RadioButton },
            )
        }
    }
    Note(
        h.goal?.let { "${it.label}: a ${it.kind.label.lowercase()} stands in the village and grows as you keep it. Tap it again for no goal." }
            ?: "A goal gives the village a building that grows with it.",
        Modifier.padding(top = 4.dp, start = 4.dp), small = true,
    )
    Spacer(Modifier.height(12.dp))
    // A new window brings a reminder at its opening, unless the owner already chose a time.
    WindowRow(h.window) { w -> onChange(h.copy(window = w, remindAt = h.remindAt ?: w?.opens)) }
    Spacer(Modifier.height(12.dp))
    ReminderRow(h.remindAt) { onChange(h.copy(remindAt = it)) }
}

/** Off, or a time of day. The reminder only comes on days the habit is still open. */
@Composable
private fun ReminderRow(at: LocalTime?, onChange: (LocalTime?) -> Unit) {
    val context = LocalContext.current
    val h24 = DateFormat.is24HourFormat(context)
    var picking by remember { mutableStateOf(false) }
    // Reminders are notifications; a no leaves the time saved and the alarm silent.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    TapRow({ picking = true }, clickLabel = "Pick a reminder time") {
        KwIconImage(KwIcon.Notify, 30.dp)
        RowText("Remind me", at?.let { "At ${format(it, h24)}, on days it is still open" } ?: "No reminder", Modifier.weight(1f))
        KwToggle(at != null, { on -> if (on) picking = true else onChange(null) }, Modifier.semantics { role = Role.Switch; contentDescription = "Reminder" })
    }
    if (picking) {
        TimeDialog(at ?: LocalTime.of(8, 0), h24, onDismiss = { picking = false }) {
            picking = false
            onChange(it)
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

/**
 * Off, or a target time with a window round it. A timed habit can only be kept inside its window,
 * and while the window is open the trader's cart stands by the Hearth.
 */
@Composable
private fun ColumnScope.WindowRow(w: Window?, onChange: (Window?) -> Unit) {
    val h24 = DateFormat.is24HourFormat(LocalContext.current)
    var picking by remember { mutableStateOf(false) }
    TapRow({ picking = true }, clickLabel = "Pick a target time") {
        KwIconImage(KwIcon.Timer, 30.dp)
        RowText(
            "Time window",
            w?.let { "At ${format(it.at, h24)}, open ${format(it.opens, h24)} to ${format(it.closes, h24)}" } ?: "Any time of day",
            Modifier.weight(1f),
        )
        KwToggle(w != null, { on -> if (on) picking = true else onChange(null) }, Modifier.semantics { role = Role.Switch; contentDescription = "Time window" })
    }
    if (w != null) {
        val widths = listOf(10, 15, 30)
        SegmentedChoice(
            widths.map { "± $it min" }, widths.indexOf(w.early).coerceAtLeast(0),
            { i -> onChange(w.copy(early = widths[i], late = widths[i]).fitted()) },
            Modifier.padding(top = 8.dp),
        )
    }
    Note(
        if (w != null && !w.at.isBefore(NightWatch.BEDTIME)) "Only counts inside the window. A bedtime habit keeps the night watch: wisps guard the village and one joins the next defence."
        else if (w != null) "Only counts inside the window. The trader comes while it is open."
        else "Set a time to keep it at. The trader comes while its window is open.",
        Modifier.padding(top = 4.dp, start = 4.dp), small = true,
    )
    if (picking) {
        TimeDialog(w?.at ?: LocalTime.of(7, 0), h24, onDismiss = { picking = false }) {
            picking = false
            onChange((w ?: Window(it)).copy(at = it).fitted())
        }
    }
}

private fun format(t: LocalTime, h24: Boolean) = t.format(DateTimeFormatter.ofPattern(if (h24) "HH:mm" else "h:mm a"))

/** Material's clock picker, in parchment and crimson. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(start: LocalTime, h24: Boolean, onDismiss: () -> Unit, onSet: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(start.hour, start.minute, is24Hour = h24)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwColors.Parchment,
        confirmButton = { TextButton(onClick = { onSet(LocalTime.of(state.hour, state.minute)) }) { Text("Set", color = KwColors.Crimson, style = Kw.type.button) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = KwColors.InkMuted, style = Kw.type.button) } },
        text = {
            TimePicker(
                state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = KwColors.ParchmentLo,
                    clockDialSelectedContentColor = Color.White,
                    clockDialUnselectedContentColor = KwColors.Ink,
                    selectorColor = KwColors.Crimson,
                    periodSelectorSelectedContainerColor = KwColors.SelectedLo,
                    periodSelectorUnselectedContainerColor = KwColors.ParchmentHi,
                    periodSelectorSelectedContentColor = KwColors.Ink,
                    periodSelectorUnselectedContentColor = KwColors.InkMuted,
                    periodSelectorBorderColor = KwColors.Bronze,
                    timeSelectorSelectedContainerColor = KwColors.SelectedLo,
                    timeSelectorUnselectedContainerColor = KwColors.ParchmentHi,
                    timeSelectorSelectedContentColor = KwColors.Ink,
                    timeSelectorUnselectedContentColor = KwColors.InkMuted,
                ),
            )
        },
    )
}

@Composable
private fun ColumnScope.TaskFields(t: Task, onChange: (Task) -> Unit) {
    FieldLabel("Name")
    EditWell(t.name, "Tax letter, call the bank") { onChange(t.copy(name = it)) }
    FieldLabel("Steps")
    Note("Make the first one tiny: “Open the envelope”, not “Do taxes”.", Modifier.padding(start = 4.dp, bottom = 6.dp), small = true)
    t.steps.forEachIndexed { i, step ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step.done) {
                Row(Modifier.weight(1f).height(40.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WaxSeal(SealState.Kept, size = 26.dp)
                    BasicText(step.text, style = Kw.type.body.copy(color = KwColors.InkFaint, textDecoration = TextDecoration.LineThrough))
                }
            } else {
                EditWell(step.text, if (i == 0) "Open the envelope" else "Next step", Modifier.weight(1f)) { text ->
                    onChange(t.copy(steps = t.steps.mapIndexed { j, s -> if (j == i) s.copy(text = text) else s }))
                }
            }
            if (t.steps.size > 1) {
                CloseButton(
                    { onChange(t.copy(steps = t.steps.filterIndexed { j, _ -> j != i })) },
                    Modifier.semantics { role = Role.Button; contentDescription = "Remove step ${i + 1}" }, size = 30.dp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    TapRow({ onChange(t.copy(steps = t.steps + Step(""))) }, clickLabel = "Add a step", vertical = 6.dp) {
        Medal(KwIcon.Plus, 32.dp)
        RowText("Add a step", null, Modifier.weight(1f))
    }
}

/** An editable parchment well, framed like the kit's FieldWell. */
@Composable
private fun EditWell(value: String, placeholder: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    val style = Kw.type.titleSmall.copy(fontWeight = FontWeight.Bold, color = KwColors.Ink)
    BasicTextField(
        value, onChange,
        modifier,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(KwColors.Crimson),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().height(42.dp)
                    .kwFrame(
                        Corners(KwRadius.Field), KwBrush.vertical(Color(0xD9FFFCF2), Color(0xD9FFFCF2)),
                        rings = listOf(Ring(1.dp, Color(0x4D7A5320))),
                        shadows = listOf(BoxShadow(y = 2.dp, blur = 3.dp, color = Color(0x407A5320), inset = true)),
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) BasicText(placeholder, style = style.copy(color = KwColors.InkFaint.copy(alpha = 0.6f), fontWeight = FontWeight.Medium))
                inner()
            }
        },
    )
}
