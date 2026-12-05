package app.keepwell.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** What a sample sits on: the dark village under its mist, or a parchment sheet. */
enum class Backdrop(val brush: Brush) {
    Village(Brush.verticalGradient(listOf(Color(0xFF2E3B26), Color(0xFF3F6A2C), Color(0xFF2A3A20)))),
    Sheet(KwBrush.Parchment),
    Night(Brush.radialGradient(listOf(Color(0xFF3A2416), Color(0xFF0C0806)))),
}

/**
 * One named sample of a component. The same list feeds the @Previews, the screenshot tests
 * and the contact sheet, so the three never drift apart.
 */
class KitSample(val name: String, val width: Dp, val backdrop: Backdrop, val content: @Composable () -> Unit)

private val noop: () -> Unit = {}

object KitSamples {
    val all: List<KitSample> = listOf(
        KitSample("framed_panel", 360.dp, Backdrop.Night) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FramedPanel(Modifier.fillMaxWidth()) {
                    RowText("Stone and slate", "Hearth, houses, towers and walls can reach level 4.")
                }
                FramedPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
                    BasicText("Trader at the hearth", style = Kw.type.title.copy(color = KwColors.LightWarm))
                    BasicText("Wake by 7:00, 12 min left", style = Kw.type.bodySmall.copy(color = KwColors.Soft))
                }
            }
        },
        KitSample("parchment_sheet", 390.dp, Backdrop.Village) {
            ParchmentSheet(
                "Today",
                onClose = noop,
                leading = { HeaderNote("Sat 5 Dec") },
                bottomBar = { SheetTabs(listOf(SheetTab("1/4", "Habits"), SheetTab("1", "Tasks"), SheetTab("25 min", "Focus")), 0, {}) },
            ) {
                SectionLabel("Habits, 1 of 4 kept")
                HabitRow("Cook", "Kept, 4 days running", KwIcon.Food, "+19", SealState.Kept, noop)
                Spacer(Modifier.height(6.dp))
                HabitRow("Walk", "Every day, 2 days running", KwIcon.Timber, "+15", SealState.Open, noop)
            }
        },
        KitSample("sheet_with_back_and_foot", 390.dp, Backdrop.Village) {
            ParchmentSheet(
                "Edit habit",
                leading = { BackButton(noop) },
                bottomBar = {
                    SheetFoot {
                        GhostButton("Delete", noop)
                        KwButton("Save habit", noop, Modifier.weight(1f), tone = ButtonTone.Gold)
                    }
                },
            ) {
                FieldLabel("Name")
                FieldWell("Wake up", emphasis = true)
            }
        },
        KitSample("sheet_tabs", 390.dp, Backdrop.Village) {
            SheetTabs(listOf(SheetTab("12/14", "Troops"), SheetTab("Lv 2", "Forge"), SheetTab("2", "Camps")), 0, {})
        },
        KitSample("buttons", 360.dp, Backdrop.Sheet) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                KwButton("Attack", noop, Modifier.fillMaxWidth(), tone = ButtonTone.Crimson, size = ButtonSize.Large, icon = KwIcon.Battle)
                KwButton("Onward", noop, Modifier.fillMaxWidth(), tone = ButtonTone.Gold)
                KwButton("Light the hearth", noop, Modifier.fillMaxWidth(), tone = ButtonTone.Ember, icon = KwIcon.Begin)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    KwButton("Raise", noop, Modifier.weight(1f), tone = ButtonTone.Off, costIcon = KwIcon.Embers, cost = "30")
                    KwButton("Trader", noop, tone = ButtonTone.Gold, icon = KwIcon.Trader)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    KwButton("60", noop, tone = ButtonTone.Gold, size = ButtonSize.Small, icon = KwIcon.Food)
                    KwButton("Defend", noop, tone = ButtonTone.Blue, size = ButtonSize.Small)
                    KwButton("Keep it now", noop, Modifier.weight(1f), tone = ButtonTone.Ember, size = ButtonSize.Small)
                }
            }
        },
        KitSample("ember_pill", 240.dp, Backdrop.Village) {
            EmberPill("Begin", "Tidy the desk", noop, Modifier.fillMaxWidth())
        },
        KitSample("corner_tiles", 260.dp, Backdrop.Village) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CornerTile("Battle", KwIcon.Battle, TileTone.Battle, noop, pipIcon = KwIcon.Flame)
                CornerTile("Build", KwIcon.Build, TileTone.Build, noop)
                CornerTile("12/14", KwIcon.Army, TileTone.Army, noop, pipCount = 2)
            }
        },
        KitSample("storage_bars", 180.dp, Backdrop.Village) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.End) {
                StorageBar(KwIcon.Food, "352", 0.70f, KwFill.Food)
                StorageBar(KwIcon.Timber, "179", 0.36f, KwFill.Timber)
                StorageBar(KwIcon.Stone, "175", 0.35f, KwFill.Stone)
                StorageBar(KwIcon.Work, "491", 0.82f, KwFill.Work)
                StorageBar(KwIcon.Embers, "18", 0.30f, KwFill.Embers)
            }
        },
        KitSample("profile_badge", 260.dp, Backdrop.Village) {
            ProfileBadge("Ember", "Hearth of the vale", 3)
        },
        KitSample("resource_chips", 300.dp, Backdrop.Village) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResourceChip(KwIcon.Battle, "Army 12")
                ResourceChip(KwIcon.Builder, "1/2")
                ResourceChip(KwIcon.Star, "6/21")
            }
        },
        KitSample("event_tray", 300.dp, Backdrop.Village) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EventTray(KwIcon.Trader, "Trader at the hearth", "Wake by 7:00, 12 min left", expanded = true, onToggle = noop)
                EventTray(KwIcon.Trader, "Trader at the hearth", "Wake by 7:00, 12 min left", expanded = false, onToggle = noop)
            }
        },
        KitSample("habit_rows", 360.dp, Backdrop.Sheet) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HabitRow("Cook", "Kept, 4 days running", KwIcon.Food, "+19", SealState.Kept, noop)
                HabitRow("Walk", "Every day, 2 days running", KwIcon.Timber, "+15", SealState.Open, noop)
                ListRow(noop, live = true) {
                    WaxSeal(SealState.Now, size = 40.dp)
                    RowText("Wake by 7:00", "Open 6:45 to 7:15, 12 min left", Modifier.weight(1f), large = true)
                    Amount(KwIcon.Stone, "+19")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SealState.entries.forEach { WaxSeal(it, size = 30.dp) }
                }
            }
        },
        KitSample("building_cards", 360.dp, Backdrop.Sheet) {
            val thumb = painterResource(KwIcon.Scriptorium.res)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BuildingCard("Farm", "Level 2 to 3, done in 7 min", thumb, "7 min", KwIcon.Work, "Focus 5", noop, state = BuildingState.Busy, progress = 0.62f)
                BuildingCard("House", "Level 1 to 2", painterResource(KwIcon.Yard.res), "6 min", KwIcon.Stone, "60", noop)
                BuildingCard("Watchtower", "Level 2 to 3", painterResource(KwIcon.Belltower.res), "12 min", KwIcon.Stone, "90", noop, state = BuildingState.Short)
                BuildingCard("Lumber camp", "Opens at Hearth 4", painterResource(KwIcon.Timber.res), "Hearth 4", KwIcon.Timber, "300", noop, state = BuildingState.Locked, lockLabel = "IV")
            }
        },
        KitSample("toggles", 200.dp, Backdrop.Sheet) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                KwToggle(true, {})
                KwToggle(false, {})
            }
        },
        KitSample("steppers", 300.dp, Backdrop.Sheet) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KwStepper("6", noop, noop)
                KwStepper("7:00", noop, noop, large = true)
                KwStepper("0", noop, noop, canDecrement = false)
            }
        },
        KitSample("segmented_choice", 340.dp, Backdrop.Sheet) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SegmentedChoice(listOf("Every day", "Times a week"), 0, {})
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceCard(KwIcon.Food, "Food", false, noop, Modifier.weight(1f))
                    ChoiceCard(KwIcon.Timber, "Timber", false, noop, Modifier.weight(1f))
                    ChoiceCard(KwIcon.Stone, "Stone", true, noop, Modifier.weight(1f))
                    ChoiceCard(KwIcon.Lore, "Lore", false, noop, Modifier.weight(1f))
                }
            }
        },
        KitSample("star_rating", 260.dp, Backdrop.Night) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StarRating(2, size = 58.dp, raisedMiddle = true)
                StarRating(1, size = 18.dp)
            }
        },
        KitSample("lock_badges", 200.dp, Backdrop.Sheet) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LockBadge("IV")
                LockBadge(null)
                LevelCoin(2, size = 30.dp)
            }
        },
        KitSample("place_markers", 360.dp, Backdrop.Village) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PlaceMarker("Old Mill", PlaceState.Taken, stars = 2)
                    PlaceMarker("Imp camp", PlaceState.Again, stars = 1)
                }
                PlaceMarker("Ford tower", PlaceState.Next)
            }
        },
        KitSample("stat_tiles", 360.dp, Backdrop.Sheet) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatTile("41", "days kept", Modifier.weight(1f))
                StatTile("12", "best run", Modifier.weight(1f))
                StatTile("2 of 7", "places taken", Modifier.weight(1f))
            }
        },
        KitSample("progress_bars", 340.dp, Backdrop.Sheet) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledProgressBar(0.6f, "18 of 30")
                LabeledProgressBar(0.86f, "12 of 14 in the camps", fill = KwFill.Work, height = 24.dp)
            }
        },
        KitSample("coach_mark", 360.dp, Backdrop.Village) { CoachSample() },
    )

    fun named(name: String) = all.first { it.name == name }
}

/** A sample on its backdrop, with room around it for rings and shadows. */
@Composable
fun KitSampleFrame(sample: KitSample) {
    KwTheme {
        Box(Modifier.background(sample.backdrop.brush).padding(16.dp).width(sample.width)) { sample.content() }
    }
}

@Preview(name = "Framed panel") @Composable private fun PreviewFramedPanel() = KitSampleFrame(KitSamples.named("framed_panel"))
@Preview(name = "Parchment sheet") @Composable private fun PreviewParchmentSheet() = KitSampleFrame(KitSamples.named("parchment_sheet"))
@Preview(name = "Sheet, back and foot") @Composable private fun PreviewSheetFoot() = KitSampleFrame(KitSamples.named("sheet_with_back_and_foot"))
@Preview(name = "Sheet tabs") @Composable private fun PreviewSheetTabs() = KitSampleFrame(KitSamples.named("sheet_tabs"))
@Preview(name = "Buttons") @Composable private fun PreviewButtons() = KitSampleFrame(KitSamples.named("buttons"))
@Preview(name = "Ember pill") @Composable private fun PreviewEmberPill() = KitSampleFrame(KitSamples.named("ember_pill"))
@Preview(name = "Corner tiles") @Composable private fun PreviewCornerTiles() = KitSampleFrame(KitSamples.named("corner_tiles"))
@Preview(name = "Storage bars") @Composable private fun PreviewStorageBars() = KitSampleFrame(KitSamples.named("storage_bars"))
@Preview(name = "Profile badge") @Composable private fun PreviewProfileBadge() = KitSampleFrame(KitSamples.named("profile_badge"))
@Preview(name = "Resource chips") @Composable private fun PreviewResourceChips() = KitSampleFrame(KitSamples.named("resource_chips"))
@Preview(name = "Event tray") @Composable private fun PreviewEventTray() = KitSampleFrame(KitSamples.named("event_tray"))
@Preview(name = "Habit rows") @Composable private fun PreviewHabitRows() = KitSampleFrame(KitSamples.named("habit_rows"))
@Preview(name = "Building cards") @Composable private fun PreviewBuildingCards() = KitSampleFrame(KitSamples.named("building_cards"))
@Preview(name = "Toggles") @Composable private fun PreviewToggles() = KitSampleFrame(KitSamples.named("toggles"))
@Preview(name = "Steppers") @Composable private fun PreviewSteppers() = KitSampleFrame(KitSamples.named("steppers"))
@Preview(name = "Segmented choice") @Composable private fun PreviewSegmented() = KitSampleFrame(KitSamples.named("segmented_choice"))
@Preview(name = "Star rating") @Composable private fun PreviewStars() = KitSampleFrame(KitSamples.named("star_rating"))
@Preview(name = "Lock badges") @Composable private fun PreviewLocks() = KitSampleFrame(KitSamples.named("lock_badges"))
@Preview(name = "Place markers") @Composable private fun PreviewPlaceMarkers() = KitSampleFrame(KitSamples.named("place_markers"))
@Preview(name = "Stat tiles") @Composable private fun PreviewStatTiles() = KitSampleFrame(KitSamples.named("stat_tiles"))
@Preview(name = "Progress bars") @Composable private fun PreviewProgressBars() = KitSampleFrame(KitSamples.named("progress_bars"))
@Preview(name = "Coach mark") @Composable private fun PreviewCoachMark() = KitSampleFrame(KitSamples.named("coach_mark"))
