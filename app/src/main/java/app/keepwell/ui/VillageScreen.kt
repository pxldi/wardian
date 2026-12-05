package app.keepwell.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.keepwell.core.Actions
import app.keepwell.core.Building
import app.keepwell.core.Construction
import app.keepwell.core.GameState
import app.keepwell.core.Goal
import app.keepwell.core.Goals
import app.keepwell.core.Growth
import app.keepwell.core.Nudges
import app.keepwell.core.Kind
import app.keepwell.core.Offer
import app.keepwell.core.Res
import app.keepwell.core.Rules
import app.keepwell.core.Trader
import app.keepwell.core.Troop
import app.keepwell.core.Village
import app.keepwell.core.Walls
import app.keepwell.core.describe
import app.keepwell.ui.kit.coachTarget
import app.keepwell.ui.kit.Amount
import app.keepwell.ui.kit.ButtonSize
import app.keepwell.ui.kit.ButtonTone
import app.keepwell.ui.kit.CornerTile
import app.keepwell.ui.kit.Corners
import app.keepwell.ui.kit.FlameMedallion
import app.keepwell.ui.kit.FramedPanel
import app.keepwell.ui.kit.GhostButton
import app.keepwell.ui.kit.Kw
import app.keepwell.ui.kit.KwBrush
import app.keepwell.ui.kit.KwButton
import app.keepwell.ui.kit.KwColors
import app.keepwell.ui.kit.EventTray
import app.keepwell.ui.kit.KwFill
import app.keepwell.ui.kit.SealState
import app.keepwell.ui.kit.WaxSeal
import app.keepwell.ui.kit.rowCard
import app.keepwell.ui.kit.KwIcon
import app.keepwell.ui.kit.KwIconImage
import app.keepwell.ui.kit.LabeledProgressBar
import app.keepwell.ui.kit.LevelCoin
import app.keepwell.ui.kit.LockBadge
import app.keepwell.ui.kit.ProfileBadge
import app.keepwell.ui.kit.ResourceChip
import app.keepwell.ui.kit.Ring
import app.keepwell.ui.kit.RowText
import app.keepwell.ui.kit.SectionLabel
import app.keepwell.ui.kit.SheetFoot
import app.keepwell.ui.kit.SheetTab
import app.keepwell.ui.kit.SheetTabs
import app.keepwell.ui.kit.TileTone
import app.keepwell.ui.kit.kwFrame
import app.keepwell.ui.kit.painter
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** Which sheet is open over the village. The sheets are drawn at the app's top level. */
class Overlays {
    var editing by mutableStateOf<Draft?>(null)
    var building by mutableStateOf(false)
    var today by mutableStateOf(false)
    var todayTab by mutableIntStateOf(0)
    var battle by mutableStateOf(false)
    var trading by mutableStateOf(false)
    var growth by mutableStateOf(false)
    var sound by mutableStateOf(false)
}

@Composable
fun VillageScreen(vm: GameUi, overlays: Overlays, onArmy: () -> Unit, onFocus: () -> Unit) {
    val s = vm.state
    // The village sits in the open band between the header and the bottom row, so the camera looks
    // a little past the middle of the plot, towards the near corner. It pans as far as the fog.
    val cam = rememberIsoCam(centre = Village.SIZE / 2f + 2.5f, half = 12f, reach = Village.open(Village.hearth(s)) / 2f + 2f)
    Box(Modifier.fillMaxSize()) {
        World(see = true) {
            VillageScene(
                s, Modifier.fillMaxSize(), cam,
                placing = vm.placing, placeFits = vm.placeFits, selected = vm.selected,
                wallDraft = vm.wallDraft?.tiles.orEmpty(),
                wallFits = vm.wallDraft?.tiles?.let { Walls.blockedLine(s, it) == null } ?: true,
                selectedWall = vm.selectedWall,
                props = vm.props,
                onTap = { x, z, g ->
                    when {
                        vm.wallDraft != null -> vm.aimWall(x, z)
                        vm.placing != null -> vm.aim(x, z)
                        else -> {
                            vm.selected = pickAt(s, g)
                            vm.selectedWall = if (vm.selected == null) pickWall(s, g) else null
                        }
                    }
                },
            )
        }
        Mist()
        VillageHud(vm, overlays, onArmy, onFocus)
    }
}

/**
 * The resources the village HUD shows. The Today sheet spends nothing, so it shows none. Iron shows
 * once there is some, so a new owner meets it with their first raid.
 */
private fun hudKeys(vm: GameUi, o: Overlays): List<Res> {
    val s = vm.state
    val goal = s.buildings.firstOrNull { it.id == vm.selected }?.let { Goals.goalOf(it.kind) } != null
    return when {
        o.today || o.editing != null -> emptyList()
        o.trading -> listOf(Res.Food, Res.Timber, Res.Iron)
        goal -> listOf(Res.Embers)
        o.battle -> listOf(Res.Food, Res.Timber, Res.Iron)
        else -> listOf(Res.Food, Res.Timber) + (if (s.store.iron > 0) listOf(Res.Iron) else emptyList()) + Res.Embers
    }
}

/** When the trader's cart leaves, or null when it is not here: a while after the last open window closes. */
fun traderUntil(s: GameState, at: LocalTime): LocalTime? {
    if (!Trader.here(s, at)) return null
    val minute = at.hour * 60 + at.minute
    return s.habits.mapNotNull { it.window }
        .filter { minute in it.opens.hour * 60 + it.opens.minute..it.closes.hour * 60 + it.closes.minute + Trader.STAYS }
        .maxOfOrNull { it.closes }?.plusMinutes(Trader.STAYS.toLong())
}

/**
 * Everything drawn over the village: the profile and storage bars at the top; at the bottom the
 * Battle and Build tiles with the start banner between them, or the placement bar while placing.
 */
@Composable
fun VillageHud(vm: GameUi, overlays: Overlays, onArmy: () -> Unit, onFocus: () -> Unit) {
    val s = vm.state
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 12.dp)) {
            Profile(vm, Modifier, onSound = { overlays.sound = true })
            // Events stack under the profile as trays, each a tap away from what it offers. The
            // storage bars sit beside them, so the copy stays short.
            if (vm.raiders) {
                Spacer(Modifier.height(10.dp))
                EventTray(
                    KwIcon.Battle, "Raiders", "Up to ${Nudges.most(Village.hearth(s))} iron",
                    expanded = true, onToggle = vm::fightRaiders,
                    modifier = Modifier.semantics { role = Role.Button; contentDescription = "Fight the raiders at the fog edge" },
                )
            }
            vm.outpostRaid?.let { t ->
                Spacer(Modifier.height(10.dp))
                EventTray(
                    KwIcon.Battle, "Outpost", t.name.let { if (it.length > 18) it.take(17).trimEnd() + "…" else it },
                    expanded = true, onToggle = vm::defendOutpost,
                    modifier = Modifier.semantics { role = Role.Button; contentDescription = "Drive the raiders from the outpost at ${t.name}" },
                )
            }
            vm.suggestion?.let { g ->
                val h = s.habits.firstOrNull { it.id == g.habitId } ?: return@let
                Spacer(Modifier.height(10.dp))
                EventTray(
                    KwIcon.Reward, "Ready for more", h.name.let { if (it.length > 18) it.take(17).trimEnd() + "…" else it },
                    expanded = true, onToggle = { overlays.growth = true },
                    modifier = Modifier.semantics { role = Role.Button; contentDescription = "Open the harder version of ${h.name}" },
                )
            }
            traderUntil(s, vm.timeOfDay)?.let { until ->
                Spacer(Modifier.height(10.dp))
                // Always open: a tap goes to the trader, so the tray never hides what it says.
                EventTray(
                    KwIcon.Trader, "Trader",
                    if (!Trader.sold(s, vm.today).offer) Trader.offer(vm.today).label else "Until ${clockText(until)}",
                    expanded = true, onToggle = { overlays.trading = true },
                    modifier = Modifier.semantics { role = Role.Button; contentDescription = "Open the trader" },
                )
            }
        }
        StoreBars(s, hudKeys(vm, overlays), Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 12.dp))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            when {
                vm.wallDraft != null -> WallBar(vm)
                vm.placing != null -> PlacementBar(vm)
                else -> {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        val ready = Troop.entries.sumOf { Village.ready(s, it) }
                        ResourceChip(KwIcon.Army, "Army $ready", Modifier.coachTarget("army").clickable(role = Role.Button, onClickLabel = "Open the army", onClick = onArmy))
                        Spacer(Modifier.weight(1f))
                        vm.focusSecondsLeft?.let { left ->
                            ResourceChip(KwIcon.Focus, "%d:%02d".format(left / 60, left % 60), Modifier.clickable(role = Role.Button, onClickLabel = "Open the focus session", onClick = onFocus))
                            Spacer(Modifier.weight(1f))
                        }
                        ResourceChip(KwIcon.Builder, "${Village.buildersFree(s)}/${Village.builders(s)}", Modifier.semantics { contentDescription = "${Village.buildersFree(s)} of ${Village.builders(s)} builders free" })
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // The pip says today's defence still pays.
                        CornerTile(
                            "Battle", KwIcon.Battle, TileTone.Battle, { overlays.battle = true },
                            Modifier.coachTarget("battle").semantics { role = Role.Button },
                            pipIcon = if (s.defendedOn != vm.today) KwIcon.Flame else null,
                        )
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.coachTarget("today")) { TodayChip(vm) { overlays.todayTab = 0; overlays.today = true } }
                            Spacer(Modifier.height(10.dp))
                            StartBanner(vm, onAddTask = { overlays.editing = newTaskDraft(vm) })
                        }
                        CornerTile("Build", KwIcon.Build, TileTone.Build, { overlays.building = true }, Modifier.coachTarget("build").semantics { role = Role.Button })
                    }
                }
            }
        }
    }
}

/** The Hearth's medallion and name. A tap opens the sound settings; debug builds hide shortcuts behind a long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Profile(vm: GameUi, modifier: Modifier, onSound: () -> Unit) {
    val age = Village.hearth(vm.state)
    var tools by remember { mutableStateOf(false) }
    Column(modifier) {
        ProfileBadge(
            Village.hearthName(age), "Hearth $age · ${dateLine(vm.today)}", age,
            Modifier.combinedClickable(onClickLabel = "Open the sound settings", onClick = onSound, onLongClick = { if (vm.debug) tools = !tools }),
        )
        if (tools) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((label, act) in listOf("+ all" to vm::debugGrant, "+ day" to vm::debugAddDay, "H2" to { vm.debugJump(2) }, "H3" to { vm.debugJump(3) })) {
                    KwButton(label, act, tone = ButtonTone.Gold, size = ButtonSize.Small)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Replay starts a new village at the tour's first step, as a fresh install does.
                KwButton("Replay tour", { tools = false; vm.debugReplayTour() }, tone = ButtonTone.Gold, size = ButtonSize.Small)
                KwButton("Samples", vm::debugSamples, tone = ButtonTone.Gold, size = ButtonSize.Small)
            }
        }
    }
}

fun dateLine(d: LocalDate) =
    "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"

/**
 * A kit button that can say no. The kit's button has no disabled state, so a button that cannot
 * act wears the Off enamel and ignores the tap.
 */
@Composable
fun ActButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.Crimson,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.Regular,
    icon: KwIcon? = null,
    costIcon: KwIcon? = null,
    cost: String? = null,
) {
    KwButton(
        text, { if (enabled) onClick() },
        modifier.semantics { role = Role.Button; if (!enabled) contentDescription = "$text, not possible yet" },
        tone = if (enabled) tone else ButtonTone.Off, size = size, icon = icon, costIcon = costIcon, cost = cost,
    )
}

@Composable
private fun PlacementBar(vm: GameUi) {
    val p = vm.placing ?: return
    FramedPanel(Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth()) {
        RowText(if (p.moving != null) "Move the ${p.kind.label.lowercase()}" else "Place the ${p.kind.label.lowercase()}", null)
        Note(
            if (vm.placeFits) "Tap the ground to move it. Drag to look around." else "Something is in the way. Tap a free spot.",
            color = if (vm.placeFits) KwColors.InkMuted else KwColors.Short,
        )
        if (p.moving == null) CostRow(p.kind.levels[0].cost, vm.state.store, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KwButton("Cancel", { vm.placing = null }, Modifier.weight(1f), tone = ButtonTone.Gold)
            ActButton(if (p.moving != null) "Move here" else "Build here", vm::confirmPlace, Modifier.weight(1.3f).coachTarget("place"), enabled = vm.placeFits)
        }
    }
}

@Composable
private fun WallBar(vm: GameUi) {
    val d = vm.wallDraft ?: return
    val s = vm.state
    val tiles = d.tiles
    val blocked = if (tiles.isEmpty()) null else Walls.blockedLine(s, tiles)
    val new = tiles.count { (x, z) -> Walls.at(s, x, z) == null }
    FramedPanel(Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth()) {
        RowText("Lay a wall", null)
        Note(
            when {
                d.start == null -> "Tap where the wall starts."
                blocked != null -> blocked
                else -> "Tap where it ends. $new tiles, ${s.walls.size + new} of ${Walls.max(s)} allowed."
            },
            color = if (blocked != null) KwColors.Short else KwColors.InkMuted,
        )
        if (new > 0) CostRow(Walls.cost(s, tiles), s.store, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KwButton("Done", { vm.wallDraft = null }, Modifier.weight(1f), tone = ButtonTone.Gold)
            ActButton("Build wall", vm::confirmWalls, Modifier.weight(1.3f), enabled = new > 0 && blocked == null)
        }
    }
}

// The build sheet.

/** Everything that can be built, what each costs, and why some cannot be built yet. */
@Composable
fun BuildSheet(vm: GameUi, visible: Boolean, onClose: () -> Unit) {
    val s = vm.state
    var tab by remember { mutableIntStateOf(0) }
    Sheet(
        visible, onClose, "Build",
        bottomBar = {
            SheetTabs(
                listOf(SheetTab("${Village.buildersFree(s)}/${Village.builders(s)}", "Buildings"), SheetTab("${s.walls.size}/${Walls.max(s)}", "Walls")),
                tab, { tab = it },
            )
        },
        // The storage bars stay in view above the list, so the player sees what each build leaves.
        maxHeight = 0.68f,
    ) {
        if (tab == 0) Buildings(vm, onClose) else WallsTab(vm, onClose)
    }
}

@Composable
private fun ColumnScope.Buildings(vm: GameUi, onClose: () -> Unit) {
    val s = vm.state
    Note(
        "${Village.buildersFree(s)} of ${Village.builders(s)} builders free. They work ${Village.FOCUS_BUILD_SPEED}× faster while you focus.",
        Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
    )
    if (s.sites.isNotEmpty()) {
        SectionLabel("At work")
        for (c in s.sites) {
            BuildRow(
                c.kind, c.kind.label,
                if (c.upgrade) "Level ${c.level - 1} → ${c.level} · done in ${shortTime(Actions.timeLeft(s, c, false))}" else "New · done in ${shortTime(Actions.timeLeft(s, c, false))}",
                trailingTop = if (s.focus != null) "Focus ×${Village.FOCUS_BUILD_SPEED}" else shortTime(Actions.timeLeft(s, c, false)),
                cost = null, progress = c.progress,
                clickLabel = "Open the ${c.kind.label.lowercase()}",
            ) { onClose(); vm.selected = c.id }
            Spacer(Modifier.height(6.dp))
        }
    }
    // The first-run tour puts the building it suggests at the top, lit.
    val suggested = tourBuild(s)
    val kinds = Kind.entries.filter { it != Kind.Hall }.sortedBy { if (it == suggested) 0 else 1 }
    val (open, shut) = kinds.partition { Village.blockedBuild(s, it) == null }
    if (open.isNotEmpty()) {
        SectionLabel("Ready to build")
        for (k in open) {
            BuildRow(
                k, k.label, if (Village.count(s, k) == 0) k.blurb else "${Village.count(s, k)} of ${Village.maxCount(s, k)} built",
                trailingTop = buildTime(k.levels[0].minutes), cost = k.levels[0].cost, store = s.store,
                clickLabel = "Build ${k.label}", live = k == suggested, modifier = Modifier.coachTarget("row:${k.name}"),
            ) { onClose(); vm.beginBuild(k) }
            Spacer(Modifier.height(6.dp))
        }
    }
    if (shut.isNotEmpty()) {
        SectionLabel("Not yet")
        for (k in shut) {
            BuildRow(
                k, k.label, Village.blockedBuild(s, k) ?: k.blurb,
                trailingTop = buildTime(k.levels[0].minutes), cost = k.levels[0].cost, store = s.store, locked = true,
                clickLabel = "Build ${k.label}",
            ) { onClose(); vm.beginBuild(k) }
            Spacer(Modifier.height(6.dp))
        }
    }
    Note(
        "Embers come from focus sessions, finished steps and timed habits. Everything else comes from habits, your buildings and war.",
        Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp), small = true,
    )
}

/**
 * A building in the build list. The kit's BuildingCard shows a single cost, and most buildings
 * cost two or three things, so this row lays out the same parts with a full cost.
 */
@Composable
private fun BuildRow(
    kind: Kind,
    name: String,
    detail: String,
    trailingTop: String,
    cost: app.keepwell.core.Stock?,
    store: app.keepwell.core.Stock? = null,
    progress: Float? = null,
    locked: Boolean = false,
    clickLabel: String,
    live: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TapRow(
        onClick, clickLabel = clickLabel, faded = locked, live = live,
        modifier = modifier then if (progress != null) Modifier.drawBehind {
            drawRoundRect(Color(0x59A7D65A), size = size.copy(width = size.width * progress.coerceIn(0f, 1f)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()))
        } else Modifier,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Thumb(kind, Modifier.alpha(if (locked) 0.6f else 1f))
            if (locked) LockBadge(null, size = 26.dp)
        }
        // A cost of three or more parts does not fit beside the name, so it goes under it.
        val wide = cost?.takeIf { it.parts.size > 2 }
        Column(Modifier.weight(1f)) {
            RowText(name, detail)
            wide?.let { CostRow(it, store, Modifier.padding(top = 4.dp), iconSize = 15.dp) }
        }
        Column(horizontalAlignment = Alignment.End) {
            BasicText(trailingTop, style = Kw.type.number.copy(color = KwColors.InkMuted))
            if (wide == null && cost != null) CostRow(cost, store, iconSize = 15.dp)
        }
    }
}

/** A building's thumbnail: its stand-in icon in the kit's brass frame. */
@Composable
fun Thumb(kind: Kind, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 52.dp) {
    Box(
        modifier.size(size).kwFrame(Corners(10.dp), KwBrush.vertical(KwColors.SelectedHi, KwColors.Brass), rings = listOf(Ring(1.5.dp, KwColors.BronzeMid))).clip(Corners(10.dp).shape),
        contentAlignment = Alignment.Center,
    ) { Image(kind.icon.painter(), null, Modifier.size(size * 0.8f), contentScale = ContentScale.Fit) }
}

@Composable
private fun ColumnScope.WallsTab(vm: GameUi, onClose: () -> Unit) {
    val s = vm.state
    val full = s.walls.size >= Walls.max(s)
    SectionLabel("Walls")
    TapRow({ onClose(); vm.beginWalls() }, clickLabel = "Lay wall", faded = full) {
        Medal(KwIcon.Defend)
        RowText("Wall", if (full) "More at the next Hearth level" else "Lay a line of wall, a tile at a time. No builders needed.", Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            BasicText("a tile", style = Kw.type.number.copy(color = KwColors.InkMuted))
            CostRow(Walls.LEVELS[0].cost, s.store, iconSize = 15.dp)
        }
    }
    Note(
        "${s.walls.size} of ${Walls.max(s)} tiles laid. Tap a wall in the village to raise or take it down.",
        Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp), small = true,
    )
}

// The building, site and wall sheets.

/** The sheet for whatever is selected in the village: a building or a site still going up. */
@Composable
fun SelectionSheet(vm: GameUi, id: Int?, visible: Boolean, onClose: () -> Unit, onFocus: () -> Unit, onTrader: () -> Unit = {}) {
    val b = vm.state.buildings.firstOrNull { it.id == id }
    val c = vm.state.sites.firstOrNull { it.id == id && !it.upgrade }
    val goal = b?.let { Goals.goalOf(it.kind) }
    when {
        b != null && goal != null -> GoalSheet(vm, b, goal, visible, onClose, onTrader)
        b != null -> BuildingSheet(vm, b, visible, onClose)
        c != null -> SiteSheet(vm, c, visible, onClose, onFocus)
        else -> Sheet(visible, onClose, "") {}
    }
}

/** One building: what it does now, what the next level costs, and moving it. */
@Composable
private fun BuildingSheet(vm: GameUi, b: Building, visible: Boolean, onClose: () -> Unit) {
    val s = vm.state
    val site = s.sites.firstOrNull { it.upgrade && it.id == b.id }
    val blocked = Village.blockedUpgrade(s, b)
    val canRise = b.level < b.kind.levels.size && site == null
    Sheet(
        visible, onClose, b.kind.label,
        bottomBar = {
            SheetFoot {
                KwButton("Move", { vm.beginMove(b.id) }, Modifier.weight(1f), tone = ButtonTone.Gold)
                if (canRise) {
                    val ok = blocked == null && s.store.covers(b.kind.levels[b.level].cost)
                    ActButton("Upgrade", { vm.upgrade(b.id); onClose() }, Modifier.weight(1.3f), enabled = ok)
                }
            }
        },
    ) {
        Hero(b.kind, b.level, if (b.kind == Kind.Hall) "Level ${b.level} · ${Village.hearthName(b.level)}" else "Level ${b.level}", b.kind.blurb)
        effect(s, b)?.let { Note(it, Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp), color = KwColors.InkSoft) }
        if (site != null) {
            SectionLabel(if (b.kind == Kind.Hall) "Building level ${site.level} · ${Village.hearthName(site.level)}" else "Building level ${site.level}")
            Progress(vm, site)
        } else if (b.level < b.kind.levels.size) {
            val next = b.kind.levels[b.level]
            SectionLabel(if (b.kind == Kind.Hall) "Level ${b.level + 1} · ${Village.hearthName(b.level + 1)}" else "Level ${b.level + 1}")
            TapRow(null) {
                RowText(nextEffect(b) ?: "A stronger ${b.kind.label.lowercase()}", buildTime(next.minutes), Modifier.weight(1f))
                CostRow(next.cost, s.store)
            }
            if (blocked != null) Warning(blocked, Modifier.padding(top = 6.dp, start = 4.dp))
        }
    }
}

/** A building that is not finished yet. */
@Composable
private fun SiteSheet(vm: GameUi, c: Construction, visible: Boolean, onClose: () -> Unit, onFocus: () -> Unit) {
    Sheet(
        visible, onClose, c.kind.label,
        bottomBar = {
            SheetFoot {
                KwButton("Move", { vm.beginMove(c.id) }, Modifier.weight(1f), tone = ButtonTone.Gold)
                if (vm.state.focus == null) KwButton("Focus", onFocus, Modifier.weight(1.3f), tone = ButtonTone.Ember, icon = KwIcon.Focus)
            }
        },
    ) {
        Hero(c.kind, null, "Being built", c.kind.blurb)
        SectionLabel("At work")
        Progress(vm, c)
    }
}

/** The big icon in its medal, the level coin, a title and a line, at the top of a sheet. */
@Composable
private fun Hero(kind: Kind, level: Int?, title: String, detail: String) {
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(76.dp)) {
            Box(
                Modifier.size(72.dp).kwFrame(Corners.Circle, KwBrush.disc(KwColors.BrassHi, KwColors.Brass, KwColors.BrassLo), rings = listOf(Ring(3.dp, KwColors.Bronze), Ring(4.5.dp, KwColors.Outline))),
                contentAlignment = Alignment.Center,
            ) { KwIconImage(kind.icon, 50.dp) }
            if (level != null) LevelCoin(level, Modifier.align(Alignment.BottomEnd), size = 28.dp)
        }
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Kw.type.titleLarge.copy(color = KwColors.Ink))
            Note(detail, Modifier.padding(top = 4.dp), color = KwColors.InkMuted)
        }
    }
}

/** A wide bar with the time left, now and if the owner focuses. */
@Composable
private fun Progress(vm: GameUi, c: Construction) {
    val focusing = vm.state.focus != null
    LabeledProgressBar(c.progress, "${shortTime(Actions.timeLeft(vm.state, c, false))} left", fill = KwFill.Work)
    Note(
        if (focusing) "${shortTime(Actions.timeLeft(vm.state, c, true))} left while your session runs."
        else "${shortTime(Actions.timeLeft(vm.state, c, false))} left, or ${shortTime(Actions.timeLeft(vm.state, c, true))} if you focus the whole time. Builders work ${Village.FOCUS_BUILD_SPEED}× faster during a focus session.",
        Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp), small = true,
    )
}

/** The sheet for a tile of wall: its level, upgrading it or its whole row, and taking it down. */
@Composable
fun WallSheet(vm: GameUi, at: Pair<Int, Int>?, visible: Boolean, onClose: () -> Unit) {
    val s = vm.state
    val (x, z) = at ?: (0 to 0)
    val w = if (at == null) null else Walls.at(s, x, z)
    if (w == null) { Sheet(visible, onClose, "") {}; return }
    val spec = Walls.LEVELS[w.level - 1]
    val row = Walls.row(s, x, z)
    val next = Walls.LEVELS.getOrNull(w.level)
    val ok = next != null && Walls.blockedUpgrade(s, listOf(w)) == null
    Sheet(
        visible, onClose, spec.label,
        bottomBar = {
            SheetFoot {
                GhostButton("Take down", { vm.removeWall(x, z); onClose() }, Modifier.semantics { role = Role.Button })
                if (next != null) ActButton("Upgrade", { vm.upgradeWalls(listOf(w)) }, Modifier.weight(1f), enabled = ok && s.store.covers(next.cost))
            }
        },
    ) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Medal(KwIcon.Defend, 56.dp)
            RowText("Level ${w.level} · ${spec.hp} hit points", "Raiders walk round a wall when the way round is short and break through when it is not.", Modifier.weight(1f))
        }
        if (next != null) {
            SectionLabel("Next: ${next.label.lowercase()}")
            TapRow(null) {
                RowText("This tile", "${next.hp} hit points", Modifier.weight(1f))
                CostRow(next.cost, s.store)
            }
            if (row.size > 1) {
                Spacer(Modifier.height(6.dp))
                TapRow(null) {
                    Column(Modifier.weight(1f)) {
                        RowText("The row of ${row.size}", "${next.hp} hit points each")
                        CostRow(Walls.upgradeCost(row), s.store, Modifier.padding(top = 4.dp))
                    }
                    ActButton(
                        "Upgrade ${row.size}", { vm.upgradeWalls(row) }, tone = ButtonTone.Gold, size = ButtonSize.Small,
                        enabled = ok && s.store.covers(Walls.upgradeCost(row)),
                    )
                }
            }
            Walls.blockedUpgrade(s, listOf(w))?.let { Warning(it, Modifier.padding(top = 6.dp, start = 4.dp)) }
        }
        Note("Taking a wall down pays nothing back.", Modifier.padding(top = 10.dp, start = 4.dp), small = true)
    }
}

/** "Builds in 45 min". */
private fun buildTime(minutes: Int) = if (minutes <= 0) "At once" else shortTime(minutes * 60_000L)

private fun effect(s: GameState, b: Building): String? {
    val l = b.spec
    return when {
        !l.yields.isEmpty -> "Brings ${l.yields.describe()} on every day you show up."
        l.space > 0 -> "Room for ${l.space} troops. Your army has ${Village.used(s)} of ${Village.space(s)} places filled."
        b.kind == Kind.House -> "Gives one builder. Your ${Village.builders(s)} builders work at ${Village.buildPercent(s)}% speed."
        l.damage > 0 -> "Shoots raiders for ${l.damage} damage."
        b.kind == Kind.Hall -> "${s.activeDays.size} active days so far. ${Kind.entries.count { Village.maxCount(s, it) > 0 }} kinds of building open."
        b.kind == Kind.Forge -> "Troops can reach level ${b.level + 1}."
        b.kind == Kind.Barracks -> if (b.level >= 2) "Wakes clay brutes, wicker archers and moss colossi." else "Wakes clay brutes and wicker archers."
        else -> null
    }
}

private fun percent(f: Float) = "${(f * 100 + 0.5f).toInt()}%"

private fun nextEffect(b: Building): String? {
    val n = b.kind.levels[b.level]
    return when {
        !n.yields.isEmpty -> "Brings ${n.yields.describe()} a day"
        n.space > 0 -> "Room for ${n.space} troops"
        b.kind == Kind.House -> "Builders ${Village.HOUSE_SPEED}% faster"
        n.damage > 0 -> "${n.damage} damage a shot"
        b.kind == Kind.Hall -> "Needs ${n.activeDays} active days"
        else -> null
    }
}

/**
 * A goal building: what it does, the last seven days of its goal, and how it reaches the next level.
 * Without a timed habit it levels by days kept; with one it is raised with embers.
 */
@Composable
private fun GoalSheet(vm: GameUi, b: Building, g: Goal, visible: Boolean, onClose: () -> Unit, onTrader: () -> Unit) {
    val s = vm.state
    val timed = Goals.timed(s, g)
    val top = b.level >= Goals.cap(s, g)
    val next = b.kind.levels.getOrNull(b.level)
    val raise = timed && next != null && !top
    val trader = Trader.here(s, vm.timeOfDay)
    // Three buttons do not fit the foot with a price on one, so Move then goes to the end of the sheet.
    val moveInFoot = !(raise && trader)
    Sheet(
        visible, onClose, b.kind.label,
        bottomBar = {
            SheetFoot {
                if (moveInFoot) KwButton("Move", { vm.beginMove(b.id) }, Modifier.weight(1f), tone = ButtonTone.Gold)
                if (raise) {
                    val ok = Village.blockedUpgrade(s, b) == null && s.store.covers(next.cost)
                    ActButton("Raise", { vm.upgrade(b.id); onClose() }, Modifier.weight(1.3f), enabled = ok, costIcon = KwIcon.Embers, cost = "${next.cost.embers}")
                }
                if (trader) KwButton("Trader", { onClose(); onTrader() }, Modifier.weight(1f), tone = ButtonTone.Gold, icon = KwIcon.Trader)
            }
        },
    ) {
        Hero(b.kind, b.level, g.label, goalNow(g, b.level))
        val habits = s.habits.filter { it.goal == g }
        val week = (6 downTo 0).map { vm.today.minusDays(it.toLong()) }
        val kept = week.count { d -> habits.any { d in it.doneOn } }
        val timedHabit = habits.firstOrNull { it.window != null }
        SectionLabel((timedHabit?.let { "${it.name} · " } ?: "") + "$kept of the last 7")
        Row(Modifier.fillMaxWidth().rowCard().padding(horizontal = 8.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for (d in week) {
                val state = when {
                    habits.any { d in it.doneOn } -> SealState.Kept
                    d != vm.today -> SealState.Missed
                    habits.any { h -> h.window?.contains(vm.timeOfDay) == true } -> SealState.Now
                    else -> SealState.Open
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = Kw.type.section.copy(color = KwColors.InkMuted))
                    WaxSeal(state, size = 30.dp)
                }
            }
        }
        if (next != null && !top) {
            SectionLabel("Level ${b.level + 1}")
            TapRow(null) {
                Column(Modifier.weight(1f)) {
                    if (timed) {
                        val need = next.cost.embers
                        LabeledProgressBar((s.store.embers.toFloat() / need).coerceIn(0f, 1f), "${minOf(s.store.embers, need)} of $need embers")
                    } else {
                        val need = Goals.DAYS[b.level]
                        LabeledProgressBar((Goals.days(s, g).toFloat() / need).coerceIn(0f, 1f), "${minOf(Goals.days(s, g), need)} of $need days", fill = KwFill.Work)
                    }
                    Note(goalNext(g, b), Modifier.padding(top = 6.dp), small = true)
                }
                KwIconImage(if (timed) KwIcon.Embers else KwIcon.Day, 34.dp)
            }
            Note(
                when {
                    g !in Goals.live(s) -> "No habit has this goal now, so it stays as it is."
                    timed -> "A timed habit serves it, so it is raised with embers."
                    else -> "It levels by itself with the days its goal is kept. A timed habit would raise it with embers instead."
                },
                Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp), small = true,
            )
        } else if (next != null) {
            // Below the last level but at the cap: a harder version of its habit lifts the cap.
            SectionLabel("Level ${b.level + 1}")
            TapRow(null) {
                KwIconImage(KwIcon.Lock, 34.dp)
                RowText("Capped at level ${b.level}", Village.blockedUpgrade(s, b), Modifier.weight(1f))
            }
        }
        val hearth = Village.hearth(s) + 1
        if (g in Goals.live(s) && hearth <= Kind.Hall.levels.size) {
            val need = Goals.FOR_HEARTH.getOrElse(hearth - 1) { 3 }
            if (need > 0) {
                Spacer(Modifier.height(10.dp))
                TapRow(null) {
                    KwIconImage(KwIcon.Flame, 34.dp)
                    RowText(
                        "Hearth $hearth needs level $need",
                        if (b.level >= need) "Met. Every goal building has to keep up." else "Not yet. Every goal building has to keep up.",
                        Modifier.weight(1f),
                    )
                    WaxSeal(if (b.level >= need) SealState.Kept else SealState.Open, size = 30.dp)
                }
            }
        }
        if (!moveInFoot) {
            Spacer(Modifier.height(10.dp))
            TapRow({ vm.beginMove(b.id) }, clickLabel = "Move the ${b.kind.label.lowercase()}") {
                KwIconImage(KwIcon.Build, 30.dp)
                RowText("Move the ${b.kind.label.lowercase()}", "Pick it up and set it down elsewhere", Modifier.weight(1f))
            }
        }
    }
}

/** What a goal building does at [level]. */
private fun goalNow(g: Goal, level: Int): String = when (g) {
    Goal.Sleep -> "Rings when you keep the habit. Builders work ${times(Goals.BELL_SPEED[level - 1])} as fast for an hour after."
    Goal.Exercise -> "Your troops have ${percent(Goals.TOUGHNESS[level - 1] - 1f)} more health."
    Goal.Study -> "Its garden yields ${Kind.Scriptorium.levels[level - 1].yields.food} food on every day you show up."
    Goal.Other -> "Everything the village yields grows by ${percent(Goals.BOOST[level - 1])}."
}

/** What the next level of a goal building brings. */
private fun goalNext(g: Goal, b: Building): String = when (g) {
    Goal.Sleep -> "The bell speeds builders ${times(Goals.BELL_SPEED[b.level])} after it rings."
    Goal.Exercise -> "Troops get ${percent(Goals.TOUGHNESS[b.level] - 1f)} more health."
    Goal.Study -> "Its garden yields ${b.kind.levels[b.level].yields.food} food a day."
    Goal.Other -> "Yields grow by ${percent(Goals.BOOST[b.level])}."
}

/** "2×" or "2.5×". */
private fun times(f: Float) = (if (f % 1f == 0f) "${f.toInt()}" else "$f") + "×"

/** The trader's cart, which comes with the timed habits: one offer a day. */
@Composable
fun TraderSheet(vm: GameUi, visible: Boolean, onClose: () -> Unit) {
    val s = vm.state
    val day = vm.today
    val at = vm.timeOfDay
    Sheet(visible, onClose, "The trader") {
        TapRow(null, Modifier.padding(top = 12.dp)) {
            KwIconImage(KwIcon.Trader, 56.dp)
            RowText(
                traderUntil(s, at)?.let { "Here until ${clockText(it)}" } ?: "Gone for today",
                "The cart comes while a timed habit's window is open.", Modifier.weight(1f), large = true,
            )
        }
        SectionLabel("Today only")
        val o = Trader.offer(day)
        val blocked = Trader.blockedOffer(s, day, at)
        TapRow(null) {
            Medal(o.icon)
            Column(Modifier.weight(1f)) {
                RowText(o.label, o.blurb)
                CostRow(o.cost, s.store, Modifier.padding(top = 4.dp), iconSize = 15.dp)
            }
            ActButton("Buy", vm::buyOffer, tone = ButtonTone.Gold, size = ButtonSize.Small, enabled = blocked == null)
        }
        blocked?.let { Warning(it, Modifier.padding(top = 6.dp, start = 4.dp)) }
        Row(Modifier.padding(top = 14.dp, start = 4.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KwIconImage(KwIcon.Info, 22.dp)
            Note("Keeping a timed habit in its window pays ${Rules.TIMED_EMBERS} embers. The trader brings a new offer each day.", small = true)
        }
    }
}

private val Offer.icon: KwIcon
    get() = when (this) {
        Offer.Brute -> KwIcon.Army
        Offer.BuildersHour -> KwIcon.Builder
        Offer.Iron -> KwIcon.Iron
        Offer.Grain -> KwIcon.Food
    }

/** The harder version the game suggests: yes pays embers and lets the goal building grow; no costs nothing. */
@Composable
fun GrowthSheet(vm: GameUi, visible: Boolean, onEdit: (Draft) -> Unit, onClose: () -> Unit) {
    val g = vm.suggestion
    val h = g?.let { vm.state.habits.firstOrNull { it.id == g.habitId } }
    Sheet(
        visible, onClose, "Ready for more?",
        bottomBar = {
            if (g != null && h != null) SheetFoot {
                KwButton("Not now", { vm.declineGrowth(); onClose() }, Modifier.weight(1f), tone = ButtonTone.Gold)
                KwButton(
                    if (g.next != null) "Yes" else "Write it",
                    {
                        onClose()
                        val next = g.next
                        if (next != null) vm.acceptGrowth(next)
                        else { vm.growing = h.id; onEdit(Draft.HabitDraft(h, isNew = false)) }
                    },
                    Modifier.weight(1.3f),
                )
            }
        },
    ) {
        if (g == null || h == null) return@Sheet
        Note("You kept ${h.name} for three good weeks. A harder version keeps it worth doing.", Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp))
        SectionLabel("The harder version")
        TapRow(null) {
            Medal(h.yields.icon)
            RowText(g.text, h.name, Modifier.weight(1f))
            Amount(KwIcon.Embers, "+${Growth.EMBERS}")
        }
        val goal = h.goal
        if (goal != null) Note(
            "The ${goal.kind.label.lowercase()} can grow a level higher.",
            Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp), small = true,
        )
        Note("Saying no costs nothing. The next suggestion comes in three weeks either way.", Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp), small = true)
    }
}
