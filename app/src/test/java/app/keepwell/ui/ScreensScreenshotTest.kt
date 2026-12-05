package app.keepwell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import app.keepwell.core.Actions
import app.keepwell.core.Campaign
import app.keepwell.core.Construction
import app.keepwell.core.FocusSession
import app.keepwell.core.GameState
import app.keepwell.core.Habit
import app.keepwell.core.Goal
import app.keepwell.core.GoalDays
import app.keepwell.core.Kind
import app.keepwell.core.Res
import app.keepwell.core.Window
import app.keepwell.core.Playthrough
import app.keepwell.core.Prop
import app.keepwell.core.Suggestion
import app.keepwell.core.Step
import app.keepwell.core.Target
import app.keepwell.core.Task
import app.keepwell.core.Troop
import app.keepwell.core.Village
import app.keepwell.core.Wall
import app.keepwell.core.Battle
import app.keepwell.ui.kit.KwTheme
import app.keepwell.ui.kit.CoachTargets
import app.keepwell.ui.kit.ProvideCoachTargets
import app.keepwell.core.Onboarding
import androidx.compose.runtime.remember
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/**
 * One golden per screen, in src/test/screenshots/screens, drawn from a fake game with a fixed
 * village and date. The size matches the mockups in .impeccable/review/design (390 x 844 dp at 2x).
 * Godot does not run here, so a flat sky-and-grass backdrop stands in for the 3D village.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class ScreensScreenshotTest(private val name: String) {
    @Test
    fun screen() {
        val case = Cases.getValue(name)
        captureRoboImage("src/test/screenshots/screens/$name.png") { KwTheme { case() } }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun screens(): List<Array<Any>> = Cases.keys.map { arrayOf<Any>(it) }
    }
}

/** White cloud at the top fading into grass, roughly what the village scene shows behind the HUD. */
private val Scene = Brush.verticalGradient(
    0f to Color(0xFFE8EDEF), 0.14f to Color(0xFFD3DEE0), 0.3f to Color(0xFF7FA650), 0.7f to Color(0xFF4E7D32), 1f to Color(0xFF3B6526),
)

@Composable
private fun OverScene(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Scene), content = content)
}

private val Base: GameState = Playthrough.villageAt(3)
private val Today: LocalDate = Base.activeDays.max().plusDays(1)
/** Inside the wake-up window of the timed habit some cases add, so its card and the trader show. */
private val Morning: LocalTime = LocalTime.of(6, 48)
private val Desk = Task(
    "desk", "Tidy the desk",
    listOf(Step("Clear the top", done = true), Step("Sort the papers"), Step("Wipe it down")),
)
private val Village3: GameState = Actions.checkHabit(Base, "food", Today).copy(
    tasks = listOf(Desk, Task("tax", "Do the tax return", listOf(Step("Find last year's forms"), Step("Fill in page one")))),
    walls = listOf(Wall(2, 2), Wall(3, 2), Wall(4, 2)),
    // The playthrough spends its army on its last attack, so the camps are filled here.
    army = mapOf(Troop.Warden to 8, Troop.Archer to 5),
)

/** A timed habit with the Sleep goal, kept on five of the last six days. */
private val Wake = Habit(
    "wake", "Wake by 7:00", yields = Res.Timber, window = Window(LocalTime.of(7, 0)), goal = Goal.Sleep,
    doneOn = listOf(1L, 2L, 4L, 5L, 6L).map { Today.minusDays(it) }.toSet(),
)

/** The village with [Wake] added, which raises the bell tower, and some embers saved. */
private val Timed: GameState = Actions.saveHabit(Village3, Wake).let { s ->
    s.copy(
        habits = listOf(s.habits.last()) + s.habits.dropLast(1),
        buildings = s.buildings.map { if (it.kind == Kind.BellTower) it.copy(level = 2) else it },
        store = s.store.copy(embers = 54),
        // One harder version taken, so the bell tower may grow past the base cap.
        goals = s.goals + (Goal.Sleep to (s.goals[Goal.Sleep] ?: GoalDays()).copy(raised = 1)),
    )
}

/** [Timed] after keeping [Wake] in its window, which pays embers and brings the trader. */
private val Kept: GameState = Actions.checkHabit(Timed, "wake", Today, LocalTime.of(6, 47))

/** The harder version the game would suggest for stretching. */
private val Stretch: Suggestion = Village3.habits.first { it.name == "Stretch" }.let { Suggestion(it.id, "Stretch for 10 minutes", it.copy(name = "Stretch for 10 minutes")) }

private class FakeGame(
    override var state: GameState = Village3,
    override val focusSecondsLeft: Int? = null,
    override val fight: Fight? = null,
    override val suggestion: Suggestion? = null,
    override val raiders: Boolean = false,
) : GameUi {
    override val today: LocalDate = Today
    override val debug = false
    override val timeOfDay: LocalTime = Morning
    override val props: List<Prop> = emptyList()
    override fun buyOffer() {}
    override var growing: String? = null
    override fun acceptGrowth(next: Habit) {}
    override fun declineGrowth() {}
    override fun fightRaiders() {}
    override val outpostRaid: Target? = null
    override fun defendOutpost() {}
    override fun buildOutpost(id: String) {}
    override val nowTask: Task? get() = state.tasks.firstOrNull { !it.isDone }
    override val startSecondsLeft: Int? = null
    override fun checkHabit(id: String) {}
    override fun startNow() {}
    override fun finishStep() {}
    override fun newId() = "new"
    override fun saveHabit(habit: Habit) {}
    override fun deleteHabit(id: String) {}
    override fun saveTask(task: Task) {}
    override fun deleteTask(id: String) {}
    override fun pinTask(id: String) {}
    override var placing: Placement? = null
    override val placeFits = true
    override var selected: Int? = null
    override var wallDraft: WallDraft? = null
    override var selectedWall: Pair<Int, Int>? = null
    override fun beginWalls() {}
    override fun aimWall(x: Int, z: Int) {}
    override fun confirmWalls() {}
    override fun upgradeWalls(walls: List<app.keepwell.core.Wall>) {}
    override fun removeWall(x: Int, z: Int) {}
    override fun beginBuild(kind: Kind) {}
    override fun beginMove(id: Int) {}
    override fun aim(tileX: Int, tileZ: Int) {}
    override fun confirmPlace() {}
    override fun upgrade(id: Int) {}
    override fun train(t: Troop) {}
    override fun research(t: Troop) {}
    override fun attack(t: Target) {}
    override fun defend() {}
    override fun settleFight() {}
    override fun closeFight() {}
    override var focusPlanned = 25
    override val focusMinutes: Int get() = state.focus?.minutes ?: focusPlanned
    override fun startFocus() {}
    override fun leaveFocus() {}
    override fun tourNext() {}
    override fun tourEnd() {}
    override fun debugSamples() {}
    override fun debugReplayTour() {}
    override fun debugGrant() {}
    override fun debugAddDay() {}
    override fun debugJump(age: Int) {}
}

/** The village HUD with [sheet] drawn over it, as the app stacks them. */
@Composable
private fun Village(vm: GameUi = FakeGame(), overlays: Overlays = Overlays(), sheet: @Composable () -> Unit = {}) {
    OverScene {
        Mist()
        VillageHud(vm, overlays, {}, {})
        sheet()
    }
}

private fun farm(s: GameState) = s.buildings.first { it.kind == Kind.Farm }

/** A new farm a third of the way up, so the site sheet has something to show. */
private val WithSite: GameState = Village3.let { s ->
    val level = Kind.Farm.levels[0]
    s.copy(sites = s.sites + Construction(900, Kind.Farm, 1, 2, 12, left = level.minutes * 60_000L * 2 / 3))
}

private val Den: Target = Campaign.target("den")!!
private val Mill: Target = Campaign.target("mill")!!

private fun attack(t: Target, army: Map<Troop, Int>) = Fight(Battle(t.sites, t.posts, army, emptyMap(), seed = 7, field = Campaign.FIELD), t)

private fun won(): Fight {
    val army = mapOf(Troop.Warden to 14, Troop.Archer to 10)
    return attack(Den, army).apply {
        result = Playthrough.attackWest(Den, army, emptyMap(), seed = 7)
        paid = Den.spoils
    }
}

private fun lost(): Fight {
    val army = mapOf(Troop.Warden to 2)
    return attack(Mill, army).apply {
        result = Playthrough.attackWest(Mill, army, emptyMap(), seed = 7)
    }
}

private fun held(): Fight {
    val b = Campaign.defence(Village3, seed = 7)
    return Fight(b, null).apply {
        result = b.run()
        held = true
        firstToday = true
        paid = Campaign.defenceReward(Village.hearth(Village3))
    }
}

// The first-run tour, one state per step, made with the real rules from a new game.

private val TourWalk = starterHabit("walk", Onboarding.STARTERS[1])
private val TourHabit: GameState = Onboarding.next(Onboarding.start())
private val TourKeep: GameState = Onboarding.advance(Actions.saveHabit(TourHabit, TourWalk))
private val TourKept: GameState = Actions.checkHabit(TourKeep, "walk", Today, Morning)
private val TourBuild: GameState = Onboarding.next(TourKept)
private val TourSpot = Village.freeSpot(TourBuild, Onboarding.BUILD)!!
private val TourSite: GameState = Onboarding.quick(Actions.build(TourBuild, Onboarding.BUILD, TourSpot.first, TourSpot.second, 0L)!!)
    .let { it.copy(sites = it.sites.map { c -> c.copy(left = c.left / 3) }) }
private val TourFight: GameState = Onboarding.advance(Actions.advance(TourSite, Onboarding.QUICK_MS))
private val TourReady: GameState = Actions.train(Actions.train(TourFight, Troop.Warden)!!, Troop.Warden)!!
private val TourWon: GameState = Onboarding.advance(Actions.settleRaid(TourReady, "den", Playthrough.attackWest(Den, TourReady.army, emptyMap(), seed = 7)))

/** The village HUD with [sheet] and the tour's coach mark over it, pointers and all. */
@Composable
private fun Toured(vm: GameUi, overlays: Overlays = Overlays(), sheet: @Composable () -> Unit = {}) {
    val targets = remember { CoachTargets() }
    ProvideCoachTargets(targets) {
        Village(vm, overlays) {
            sheet()
            TourLayer(vm, overlays, TourScreen.Village) {}
        }
    }
}

private val Cases: Map<String, @Composable () -> Unit> = linkedMapOf(
    "tour_welcome" to { OverScene { Mist(); VillageHud(FakeGame(Onboarding.start()), Overlays(), {}, {}); WelcomeScreen({}, {}) } },
    "tour_habit" to {
        val draft = Draft.HabitDraft(TourWalk, isNew = true)
        Village(FakeGame(TourHabit), Overlays().apply { editing = draft }) {
            EditorSheet(true, draft, { "new" }, {}, {}, {}, {}, tip = { HabitTip() })
        }
    },
    "tour_keep" to { Toured(FakeGame(TourKeep)) },
    "tour_keep_today" to {
        val vm = FakeGame(TourKeep)
        val o = Overlays().apply { today = true }
        Toured(vm, o) { TodaySheet(vm, true, 0, {}, {}, {}, {}) }
    },
    "tour_kept" to { Toured(FakeGame(TourKept)) },
    "tour_build" to {
        val vm = FakeGame(TourBuild)
        val o = Overlays().apply { building = true }
        Toured(vm, o) { BuildSheet(vm, true) {} }
    },
    "tour_build_place" to { Toured(FakeGame(TourBuild).apply { placing = Placement(Onboarding.BUILD, TourSpot.first, TourSpot.second) }) },
    "tour_build_wait" to { Toured(FakeGame(TourSite)) },
    "tour_fight_village" to { Toured(FakeGame(TourFight)) },
    "tour_fight_army" to {
        val vm = FakeGame(TourFight)
        val targets = remember { CoachTargets() }
        ProvideCoachTargets(targets) {
            Box(Modifier.fillMaxSize().background(Backdrop)) {
                ArmyHud(vm) {}
                TourLayer(vm, Overlays(), TourScreen.Army) {}
            }
        }
    },
    "tour_fight_battle" to {
        val vm = FakeGame(TourReady)
        val o = Overlays().apply { battle = true }
        Toured(vm, o) { BattleSheet(vm, true, {}, {}, {}) }
    },
    "tour_farewell" to { Toured(FakeGame(TourWon)) },
    "village" to { Village() },
    "village_placing" to {
        val vm = FakeGame().apply { placing = Placement(Kind.Farm, 2, 12) }
        Village(vm)
    },
    "village_message" to {
        Village { Box(Modifier.fillMaxSize()) { Message("Cook: +12 food", Modifier.align(Alignment.TopCenter).padding(top = 200.dp)) } }
    },
    "today_habits" to {
        val o = Overlays().apply { today = true }
        Village(overlays = o) { TodaySheet(FakeGame(), true, 0, {}, {}, {}, {}) }
    },
    "today_tasks" to {
        val o = Overlays().apply { today = true; todayTab = 1 }
        Village(overlays = o) { TodaySheet(FakeGame(), true, 1, {}, {}, {}, {}) }
    },
    "today_focus" to {
        val o = Overlays().apply { today = true; todayTab = 2 }
        Village(overlays = o) { TodaySheet(FakeGame(), true, 2, {}, {}, {}, {}) }
    },
    "today_timed" to {
        val vm = FakeGame(Timed)
        Village(vm, Overlays().apply { today = true }) { TodaySheet(vm, true, 0, {}, {}, {}, {}) }
    },
    "village_trader" to { Village(FakeGame(Kept)) },
    "trader" to {
        val vm = FakeGame(Kept)
        Village(vm, Overlays().apply { trading = true }) { TraderSheet(vm, true) {} }
    },
    "sound" to {
        val vm = FakeGame(Kept)
        Village(vm, Overlays().apply { sound = true }) { SoundSheet(true) {} }
    },
    "belltower" to {
        val vm = FakeGame(Timed)
        val bell = Timed.buildings.first { it.kind == Kind.BellTower }
        vm.selected = bell.id
        Village(vm) { SelectionSheet(vm, bell.id, true, {}, {}) }
    },
    "village_events" to { Village(FakeGame(Kept, suggestion = Stretch, raiders = true)) },
    "growth" to {
        val vm = FakeGame(suggestion = Stretch)
        Village(vm, Overlays().apply { growth = true }) { GrowthSheet(vm, true, {}, {}) }
    },
    "belltower_capped" to {
        val s = Timed.copy(goals = Timed.goals + (Goal.Sleep to (Timed.goals[Goal.Sleep] ?: GoalDays()).copy(raised = 0)))
        val vm = FakeGame(s)
        val bell = s.buildings.first { it.kind == Kind.BellTower }
        vm.selected = bell.id
        Village(vm) { SelectionSheet(vm, bell.id, true, {}, {}) }
    },
    "build" to {
        val vm = FakeGame(WithSite)
        Village(vm, Overlays().apply { building = true }) { BuildSheet(vm, true) {} }
    },
    "building" to {
        val vm = FakeGame()
        Village(vm) { SelectionSheet(vm, farm(vm.state).id, true, {}, {}) }
    },
    "site" to {
        val vm = FakeGame(WithSite)
        Village(vm) { SelectionSheet(vm, 900, true, {}, {}) }
    },
    "wall" to {
        val vm = FakeGame()
        Village(vm) { WallSheet(vm, 3 to 2, true) {} }
    },
    "battle" to {
        val vm = FakeGame()
        Village(vm, Overlays().apply { battle = true }) { BattleSheet(vm, true, {}, {}, {}) }
    },
    "battle_raiders" to {
        val vm = FakeGame(raiders = true)
        Village(vm, Overlays().apply { battle = true }) { BattleSheet(vm, true, {}, {}, {}) }
    },
    "campaign" to { CampaignScreen(FakeGame(), {}, {}) },
    "army" to { Box(Modifier.fillMaxSize().background(Backdrop)) { ArmyHud(FakeGame()) {} } },
    "focus" to { OverScene { Mist(); FocusHud(FakeGame()) {} } },
    "focus_running" to {
        val vm = FakeGame(Village3.copy(focus = FocusSession(25, 0)), focusSecondsLeft = 17 * 60 + 48)
        OverScene { Mist(); FocusHud(vm) {} }
    },
    "editor_habit" to {
        val h = Village3.habits.first().copy(remindAt = java.time.LocalTime.of(7, 30))
        Village(overlays = Overlays().apply { editing = Draft.HabitDraft(h, false) }) {
            EditorSheet(true, Draft.HabitDraft(h, false), { "new" }, {}, {}, {}, {})
        }
    },
    "editor_timed" to {
        Village(overlays = Overlays().apply { editing = Draft.HabitDraft(Wake, false) }) {
            EditorSheet(true, Draft.HabitDraft(Wake, false), { "new" }, {}, {}, {}, {})
        }
    },
    "editor_task" to {
        Village(overlays = Overlays().apply { editing = Draft.TaskDraft(Desk, false) }) {
            EditorSheet(true, Draft.TaskDraft(Desk, false), { "new" }, {}, {}, {}, {})
        }
    },
    "fight_attack" to {
        val f = attack(Mill, mapOf(Troop.Warden to 8, Troop.Archer to 6))
        OverScene {
            Box(Modifier.align(Alignment.TopCenter)) { TopBar(f, f.battle, 0, defence = false) }
            Box(Modifier.align(Alignment.BottomCenter)) { DeployBar(f.battle, 0, Troop.Warden, false, false, {}, {}, {}) }
        }
    },
    "fight_defence" to {
        val f = Fight(Campaign.defence(Village3, seed = 7), null)
        OverScene {
            Box(Modifier.align(Alignment.TopCenter)) { TopBar(f, f.battle, 0, defence = true) }
            Box(Modifier.align(Alignment.BottomCenter)) { DefenceBar(f.battle, 0, false, {}, {}) }
        }
    },
    "victory" to { ResultCard(FakeGame(), won()) },
    "defeat" to { ResultCard(FakeGame(), lost()) },
    "defence_held" to { ResultCard(FakeGame(), held()) },
)
