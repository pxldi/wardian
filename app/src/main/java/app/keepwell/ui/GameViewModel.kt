package app.keepwell.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.keepwell.BuildConfig
import app.keepwell.audio.Audio
import app.keepwell.audio.Cues
import app.keepwell.audio.Sfx
import app.keepwell.core.Actions
import app.keepwell.core.Battle
import app.keepwell.core.BattleResult
import app.keepwell.core.Campaign
import app.keepwell.core.FocusResult
import app.keepwell.core.GameState
import app.keepwell.core.Gates
import app.keepwell.core.Goal
import app.keepwell.core.Goals
import app.keepwell.core.Growth
import app.keepwell.core.Nudges
import app.keepwell.core.Onboarding
import app.keepwell.core.Outposts
import app.keepwell.core.Suggestion
import app.keepwell.core.Habit
import app.keepwell.core.Kind
import app.keepwell.core.Playthrough
import app.keepwell.core.Prop
import app.keepwell.core.Props
import app.keepwell.core.Res
import app.keepwell.core.Rules
import app.keepwell.core.Schedule
import app.keepwell.core.Step
import app.keepwell.core.Stock
import app.keepwell.core.Target
import app.keepwell.core.Task
import app.keepwell.core.Trader
import app.keepwell.core.Troop
import app.keepwell.core.Village
import app.keepwell.core.Wall
import app.keepwell.core.Walls
import app.keepwell.core.describe
import app.keepwell.data.StateStore
import app.keepwell.focus.Focus
import app.keepwell.remind.Reminders
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A building on its way to a spot: a new one from the build sheet, or one being moved. */
data class Placement(val kind: Kind, val x: Int, val z: Int, val moving: Int? = null)

/** A line of wall being laid: the first tap sets [start], later taps move [end]. */
data class WallDraft(val start: Pair<Int, Int>? = null, val end: Pair<Int, Int>? = null) {
    val tiles: List<Pair<Int, Int>> get() = if (start == null || end == null) emptyList() else Walls.line(start, end)
}

/**
 * A battle on screen. [target] is null for a defence; [nudge] marks the raiders at the fog edge and
 * [outpost] the place whose outpost is defended.
 */
class Fight(val battle: Battle, val target: Target?, val nudge: Boolean = false, val outpost: Target? = null) {
    var result by mutableStateOf<BattleResult?>(null)
    /** What the battle paid, set when it is settled. */
    var paid by mutableStateOf(Stock())
    var held by mutableStateOf(false)
    var stopped by mutableStateOf(false)
    var firstToday by mutableStateOf(false)
}

/** The game for the UI. State loads from [StateStore] once and is saved after every change. */
class GameViewModel(app: Application) : AndroidViewModel(app), GameUi {
    private val store = StateStore(app.filesDir)
    private val saves = Channel<GameState>(Channel.CONFLATED)

    /** Read per use, so a session that runs past midnight counts the new day. */
    override val today: LocalDate get() = LocalDate.now()

    /** False until the save is read. The UI shows nothing and takes no actions before then. */
    var loaded by mutableStateOf(false)
        private set

    override var state by mutableStateOf(GameState())
        private set

    init {
        viewModelScope.launch {
            state = withContext(Dispatchers.IO) { store.load() } ?: firstRun()
            loaded = true
            tick()
            // Sets every alarm on each launch, which also covers a fresh install or an update.
            withContext(Dispatchers.IO) { Reminders.sync(app, emptyList(), state.habits) }
            resumeFocus()
            keepBuilding()
            keepTime()
            for (next in saves) withContext(Dispatchers.IO) { store.save(next) }
        }
    }

    /**
     * Every change goes through here so none is left unsaved. The first change of a day also makes
     * the village yield, and the owner hears what came in.
     */
    private fun update(after: GameState) {
        // Raiders gather if this is the first thing done after noon, so the state before the action is the one looked at.
        val seen = Nudges.observe(state, today, LocalTime.now()).nudge
        val next = Onboarding.advance(if (seen != state.nudge) after.copy(nudge = seen) else after)
        if (next.habits != state.habits) Reminders.sync(app, state.habits, next.habits)
        val newDay = next.activeDays.size > state.activeDays.size
        val yielded = Village.dailyYield(state)
        state = next
        saves.trySend(next)
        if (newDay && !yielded.isEmpty) {
            dayMessage = "A new day in the village: ${yielded.describe()} came in."
            Audio.playLater(Sfx.Coins, 700)
        }
    }

    /** An action the game turned down: the owner reads why and hears a soft knock. */
    private fun fail(text: String?) {
        message = text
        Audio.play(Sfx.Error)
    }

    /** Shown once after the first action of a day. */
    var dayMessage by mutableStateOf<String?>(null)

    var message by mutableStateOf<String?>(null)

    private val app get() = getApplication<Application>()

    // Habits and tasks.

    /** Seconds left on the 2-minute start, or null when no start is running. */
    override var startSecondsLeft by mutableStateOf<Int?>(null)
        private set
    private var startJob: Job? = null

    override val nowTask: Task? get() = state.tasks.firstOrNull { !it.isDone }

    /** The time of day, refreshed every few seconds so windows open and close on screen. */
    override var timeOfDay: LocalTime by mutableStateOf(LocalTime.now())
        private set

    private fun keepTime() {
        viewModelScope.launch {
            while (true) {
                timeOfDay = LocalTime.now()
                observeNudge()
                delay(15_000)
            }
        }
    }

    private fun observeNudge() {
        if (!loaded) return
        val waited = raiders
        val next = Nudges.observe(state, today, LocalTime.now())
        if (next != state) update(next)
        if (!waited && raiders) Audio.play(Sfx.RaidersHorn)
    }

    /** True while raiders wait at the fog edge for the owner to choose. */
    override val raiders: Boolean get() = Nudges.waiting(state, today)

    override fun fightRaiders() {
        if (fight != null || !raiders) return
        fight = Fight(Nudges.battle(state, seed = System.nanoTime()), null, nudge = true)
        Audio.play(Sfx.RaidersHorn)
    }

    /** The outpost raiders try to take back today, or null. */
    override val outpostRaid: Target? get() = Outposts.underAttack(state, today)

    override fun defendOutpost() {
        val t = outpostRaid ?: return
        if (fight != null) return
        fight = Fight(Outposts.battle(state, t, seed = System.nanoTime()), null, outpost = t)
        Audio.play(Sfx.RaidersHorn)
    }

    override fun buildOutpost(id: String) {
        val next = Outposts.build(state, id)
        if (next == null) { message = Campaign.target(id)?.let { Outposts.blocked(state, it) }; return }
        update(next)
    }

    /** The trader's cart and anything else the village shows that is not a building. */
    override val props: List<Prop> get() = Props.of(state, today, timeOfDay)

    override fun checkHabit(id: String) {
        val habit = state.habits.firstOrNull { it.id == id } ?: return
        if (today in habit.doneOn) return
        val at = LocalTime.now()
        timeOfDay = at
        val w = habit.window
        if (w != null && !w.contains(at)) {
            fail(if (at.isBefore(w.opens)) "${habit.name} opens at ${clockText(w.opens)}" else "${habit.name} closed at ${clockText(w.closes)}. Tomorrow is another window.")
            return
        }
        val reward = Rules.habitReward(habit, today)
        tick()
        val before = state
        update(Actions.checkHabit(state, id, today, at, System.currentTimeMillis()))
        Reminders.dismiss(app, id)
        val grown = state.buildings.firstOrNull { b -> before.buildings.any { it.id == b.id && it.level < b.level } }
        habitSounds(habit, before)
        if (grown != null) Audio.playLater(Sfx.BuildDone, 900)
        message = "${habit.name}: +$reward ${habit.yields.label}" + when {
            grown != null -> ". The ${grown.kind.label.lowercase()} reaches level ${grown.level}."
            habit.goal == Goal.Sleep && state.bellAt != before.bellAt -> ". The bell rings: builders work faster for an hour."
            w != null -> ", +${Rules.TIMED_EMBERS} embers for keeping it in its window."
            else -> ""
        }
    }

    /** The seal on a kept habit, then what it brings in, then anything it set off in the village. */
    private fun habitSounds(habit: Habit, before: GameState) {
        Audio.play(Sfx.HabitKept)
        Audio.play(Sfx.HabitKeptBody)
        Audio.playLater(Cues.income(habit.yields), 280)
        if (habit.window != null) Audio.playLater(Sfx.HabitTimed, 520)
        val kept = state.habits.firstOrNull { it.id == habit.id }?.doneOn.orEmpty()
        val run = generateSequence(today) { it.minusDays(1) }.takeWhile { it in kept }.count()
        if (run >= 7 && run % 7 == 0) Audio.playLater(Sfx.Streak, 700)
        if (state.bellAt != before.bellAt) Audio.playLater(Sfx.BellTower, 900)
        if (state.watch != before.watch) Audio.playLater(Sfx.Wisps, 900)
    }

    /** A harder version of a habit the game suggests today, if any. */
    override val suggestion: Suggestion? get() = Growth.first(state, today)

    /** The habit whose harder version the owner is writing in the editor, after saying yes to one the game could not name. */
    override var growing: String? = null

    override fun acceptGrowth(next: Habit) {
        val id = growing ?: suggestion?.habitId ?: return
        growing = null
        val before = state
        update(Growth.accept(state, id, today, next))
        val goal = next.goal
        message = "${next.name.trim()}: +${Growth.EMBERS} embers" +
            if (goal != null && Goals.cap(state, goal) > Goals.cap(before, goal)) ". The ${goal.kind.label.lowercase()} can grow a level higher." else ""
    }

    override fun declineGrowth() {
        val id = suggestion?.habitId ?: return
        update(Growth.decline(state, id, today))
        message = "Kept as it is. Nothing lost."
    }

    override fun buyOffer() {
        val at = LocalTime.now()
        Trader.blockedOffer(state, today, at)?.let { fail(it); return }
        tick()
        update(Trader.buyOffer(state, today, at, System.currentTimeMillis()) ?: return)
        message = "${Trader.offer(today).label} bought"
        Audio.play(Sfx.Coins)
    }

    override fun startNow() {
        if (startSecondsLeft != null || nowTask == null) return
        update(Actions.startTask(state, today))
        startSecondsLeft = 120
        startJob = viewModelScope.launch {
            while ((startSecondsLeft ?: 0) > 0) {
                delay(1000)
                startSecondsLeft = (startSecondsLeft ?: 1) - 1
            }
        }
        message = "Started. +${Rules.START_BONUS} embers for starting"
        Audio.play(Sfx.Coins)
    }

    override fun finishStep() {
        val task = nowTask ?: return
        val step = task.nextStep?.text ?: return
        update(Actions.completeStep(state, task.id, today))
        stopStart()
        message = "“$step” done: +${Rules.STEP_REWARD} embers"
        Audio.play(Sfx.HabitKept)
        Audio.playLater(Sfx.Coins, 280)
    }

    override fun newId(): String = UUID.randomUUID().toString()

    override fun saveHabit(habit: Habit) {
        if (growing == habit.id) { acceptGrowth(habit); return }
        val added = state.habits.none { it.id == habit.id }
        val before = state
        update(Actions.saveHabit(state, habit))
        val raised = state.buildings.firstOrNull { b -> before.buildings.none { it.id == b.id } }
        message = when {
            raised != null -> "${habit.name.trim()} saved. A ${raised.kind.label.lowercase()} stands in the village for it.".also { Audio.play(Sfx.BuildDone) }
            added -> "${habit.name.trim()} added. It brings ${habit.yields.label}."
            else -> "Saved"
        }
    }

    override fun deleteHabit(id: String) {
        val habit = state.habits.firstOrNull { it.id == id } ?: return
        update(Actions.deleteHabit(state, id))
        message = "${habit.name} deleted. What it brought in stays."
    }

    override fun saveTask(task: Task) {
        val added = state.tasks.none { it.id == task.id }
        val next = Actions.saveTask(state, task)
        if (next == state) return
        // An edit can change the step a running start is on, so that start ends here.
        if (task.id == nowTask?.id) stopStart()
        update(next)
        message = if (added) "${task.name.trim()} added. Long-press a stake to change it." else "Saved"
    }

    override fun deleteTask(id: String) {
        val task = state.tasks.firstOrNull { it.id == id } ?: return
        if (id == nowTask?.id) stopStart()
        update(Actions.deleteTask(state, id))
        message = "${task.name} deleted"
    }

    override fun pinTask(id: String) {
        if (startSecondsLeft != null) { message = "Finish the running step first"; return }
        update(Actions.pinTask(state, id))
    }

    private fun stopStart() {
        startJob?.cancel()
        startSecondsLeft = null
    }

    // The village.

    override var placing by mutableStateOf<Placement?>(null)

    /** The building whose card is open. */
    override var selected by mutableStateOf<Int?>(null)

    /** The wall line being laid, while the owner is laying wall. */
    override var wallDraft by mutableStateOf<WallDraft?>(null)

    /** The wall tile whose card is open. */
    override var selectedWall by mutableStateOf<Pair<Int, Int>?>(null)

    override fun beginWalls() {
        if (state.walls.size >= Walls.max(state)) { message = "You have all ${Walls.max(state)} tiles of wall this Hearth level allows"; return }
        if (!state.store.covers(Walls.LEVELS[0].cost)) { fail(short(Walls.LEVELS[0].cost)); return }
        selected = null
        wallDraft = WallDraft()
    }

    override fun aimWall(x: Int, z: Int) {
        val d = wallDraft ?: return
        wallDraft = if (d.start == null) WallDraft(x to z, x to z) else d.copy(end = x to z)
    }

    /** Lays the drafted line and starts the next one where it ended, so a wall can turn corners. */
    override fun confirmWalls() {
        val d = wallDraft ?: return
        Walls.blockedLine(state, d.tiles)?.let { fail(it); return }
        update(Actions.buildWalls(state, d.tiles) ?: return)
        message = "${d.tiles.size} tiles of wall laid"
        Audio.play(Sfx.BuildPlace)
        wallDraft = WallDraft(d.end, d.end)
    }

    override fun upgradeWalls(walls: List<Wall>) {
        Walls.blockedUpgrade(state, walls)?.let { fail(it); return }
        val cost = Walls.upgradeCost(walls)
        if (!state.store.covers(cost)) { fail(short(cost)); return }
        update(Actions.upgradeWalls(state, walls) ?: return)
        message = if (walls.size == 1) "Wall upgraded" else "${walls.size} tiles of wall upgraded"
        Audio.play(Sfx.BuildWork)
    }

    override fun removeWall(x: Int, z: Int) {
        update(Actions.removeWall(state, x, z))
        selectedWall = null
    }

    override fun beginBuild(kind: Kind) {
        Village.blockedBuild(state, kind)?.let { fail(it); return }
        val cost = kind.levels[0].cost
        if (!state.store.covers(cost)) { fail(short(cost)); return }
        val spot = Village.freeSpot(state, kind) ?: run { fail("No free spot left"); return }
        placing = Placement(kind, spot.first, spot.second)
    }

    override fun beginMove(id: Int) {
        val b = state.buildings.firstOrNull { it.id == id }
        val c = state.sites.firstOrNull { it.id == id && !it.upgrade }
        selected = null
        placing = when {
            b != null -> Placement(b.kind, b.x, b.z, moving = id)
            c != null -> Placement(c.kind, c.x, c.z, moving = id)
            else -> return
        }
    }

    /** Moves the ghost so its footprint is centred on the tapped tile. */
    override fun aim(tileX: Int, tileZ: Int) {
        val p = placing ?: return
        val off = (p.kind.size - 1) / 2
        val level = Village.hearth(state)
        val x = (tileX - off).coerceIn(Village.openStart(level), Village.openEnd(level) - p.kind.size)
        val z = (tileZ - off).coerceIn(Village.openStart(level), Village.openEnd(level) - p.kind.size)
        placing = p.copy(x = x, z = z)
    }

    override val placeFits: Boolean get() = placing?.let { Village.fits(state, it.kind.size, it.x, it.z, except = it.moving) } ?: false

    override fun confirmPlace() {
        val p = placing ?: return
        if (p.moving != null) {
            Actions.move(state, p.moving, p.x, p.z)?.let { update(it); placing = null; Audio.play(Sfx.BuildPlace) } ?: run { fail("Something is in the way") }
            return
        }
        tick()
        val next = Actions.build(state, p.kind, p.x, p.z, System.currentTimeMillis())?.let(Onboarding::quick) ?: run { fail("Something is in the way"); return }
        update(next)
        placing = null
        Audio.play(Sfx.BuildPlace)
        if (next.sites.any { it.id == next.nextId - 1 }) {
            Audio.playLater(Sfx.BuildWork, 250)
            message = "Builders started on the ${p.kind.label.lowercase()}"
            keepBuilding()
        } else message = "${p.kind.label} built"
    }

    override fun upgrade(id: Int) {
        val b = state.buildings.firstOrNull { it.id == id } ?: return
        Village.blockedUpgrade(state, b)?.let { fail(it); return }
        val cost = b.kind.levels[b.level].cost
        if (!state.store.covers(cost)) { fail(short(cost)); return }
        tick()
        update(Actions.upgrade(state, id, System.currentTimeMillis()) ?: return)
        Audio.play(Sfx.BuildWork)
        message = when {
            b.kind == Kind.Hall -> "Builders started on ${Village.hearthTitle(b.level + 1)}"
            Goals.goalOf(b.kind) != null -> "The ${b.kind.label.lowercase()} reaches level ${b.level + 1}"
            else -> "Builders started on level ${b.level + 1} of the ${b.kind.label.lowercase()}"
        }
        keepBuilding()
    }

    // Construction.

    private var buildJob: Job? = null

    /** Moves the builders on to now and says what they finished. */
    fun tick() {
        if (!loaded || state.sites.isEmpty()) return
        val before = state.sites
        val next = Actions.advance(state, System.currentTimeMillis())
        if (next === state) return
        // Only a finished site is worth a save; progress alone is recomputed from the clock.
        val done = before.filter { c -> next.sites.none { it.id == c.id && it.upgrade == c.upgrade } }
        if (done.isEmpty()) { state = next; return }
        update(next)
        val hall = done.firstOrNull { it.kind == Kind.Hall }
        if (hall != null) {
            Audio.play(Sfx.HearthRoar)
            Audio.playLater(Sfx.LevelUpBell, 450)
        } else Audio.play(Sfx.BuildDone)
        message = when {
            hall != null -> "The hearth burns brighter: ${Village.hearthTitle(hall.level)}"
            done.size > 1 -> "${done.size} buildings are ready"
            done[0].upgrade -> "${done[0].kind.label} is now level ${done[0].level}"
            else -> "The ${done[0].kind.label.lowercase()} is ready"
        }
    }

    /** Runs [tick] every second while anything is being built. */
    private fun keepBuilding() {
        if (buildJob?.isActive == true || state.sites.isEmpty()) return
        buildJob = viewModelScope.launch {
            while (state.sites.isNotEmpty()) {
                delay(1000)
                tick()
            }
        }
    }

    override fun train(t: Troop) {
        Actions.blockedTrain(state, t)?.let { fail(it); return }
        update(Actions.train(state, t) ?: return)
        Audio.play(Sfx.TroopTrained)
    }

    override fun research(t: Troop) {
        Actions.blockedResearch(state, t)?.let { fail(it); return }
        update(Actions.research(state, t) ?: return)
        Audio.play(Sfx.BuildDone)
        message = "${t.plural.replaceFirstChar { it.uppercase() }} reach level ${Village.troopLevel(state, t)}"
    }

    /** "Needs 20 more timber". */
    fun short(cost: Stock): String {
        val missing = cost.parts.filter { (r, n) -> state.store[r] < n }.map { (r, n) -> "${n - state.store[r]} more ${r.label}" }
        return "Needs " + missing.joinToString(" and ")
    }

    // Battles.

    override var fight by mutableStateOf<Fight?>(null)
        private set

    override fun attack(t: Target) {
        if (fight != null) return
        Gates.blocked(state, t, today)?.let { fail(it); return }
        val ready = Troop.entries.associateWith { Village.ready(state, it) }.filterValues { it > 0 }
        if (ready.isEmpty()) { fail("Nobody is in camp. Train troops in the Army tab."); return }
        fight = Fight(Battle(t.sites, t.posts, ready, state.troopLevels, seed = System.nanoTime(), field = Campaign.FIELD, toughness = Goals.toughness(state)), t)
    }

    override fun defend() {
        if (fight != null) return
        val b = Campaign.defence(state, seed = System.nanoTime())
        fight = Fight(b, null)
        Audio.play(Sfx.RaidersHorn)
    }

    /** The battle on screen ended. Pays out once. */
    override fun settleFight() {
        val f = fight ?: return
        if (f.result != null) return
        val r = f.battle.result()
        val before = state
        if (f.target != null) {
            f.paid = Campaign.spoils(before, f.target, r)
            update(Actions.settleRaid(before, f.target.id, r))
        } else {
            // A defence called off early has not been held, whatever still stands.
            f.stopped = f.battle.retreated
            f.held = f.battle.holding && !f.stopped
            f.firstToday = before.defendedOn != today
            update(
                when {
                    f.outpost != null -> Outposts.settle(before, today, f.held, standing = 1f - r.destroyed)
                    f.nudge -> Nudges.settle(before, today, f.held, standing = 1f - r.destroyed)
                    else -> Actions.settleDefence(before, today, f.held)
                },
            )
            f.paid = state.store - before.store
        }
        f.result = r
        val won = if (f.target != null) r.stars > 0 else f.held
        if (!f.stopped) Audio.play(if (won) Sfx.Victory else Sfx.Defeat)
    }

    override fun closeFight() {
        fight = null
    }

    // Focus.

    /** The length picked on the Focus screen for the next session. */
    override var focusPlanned by mutableIntStateOf(25)

    /** The wall clock, refreshed every second while a session runs, so the countdown recomposes. */
    private var now by mutableLongStateOf(System.currentTimeMillis())

    /** Seconds left in the running session, or null when none runs. */
    override val focusSecondsLeft: Int? get() = state.focus?.secondsLeft(now)

    /** Minutes of the running session; [focusPlanned] is only the next session's choice. */
    override val focusMinutes: Int get() = state.focus?.minutes ?: focusPlanned

    private var focusJob: Job? = null

    override fun startFocus() {
        if (!loaded || state.focus != null) return
        tick()
        update(Actions.startFocus(state, focusPlanned, System.currentTimeMillis()))
        Audio.play(Sfx.FocusStart)
        resumeFocus()
    }

    /** The "Leave early" button. */
    override fun leaveFocus() = settleFocus(left = true)

    fun onAppStart() {
        if (!loaded) return
        tick()
        observeNudge()
        resumeFocus()
        keepBuilding()
    }

    /**
     * The activity was stopped. With the screen on that means the owner switched away, which ends
     * the session early. With the screen off the phone was only locked, and the session runs on.
     */
    fun onAppStop(screenOn: Boolean) {
        if (loaded && screenOn) settleFocus(left = true)
    }

    private fun resumeFocus() {
        settleFocus(left = false)
        val session = state.focus ?: return
        Focus.start(app, session)
        if (focusJob?.isActive == true) return
        focusJob = viewModelScope.launch {
            while (state.focus != null) {
                now = System.currentTimeMillis()
                settleFocus(left = false)
                delay(1000 - now % 1000)
            }
        }
    }

    private fun settleFocus(left: Boolean) {
        val session = state.focus ?: return
        val at = System.currentTimeMillis()
        val result = Rules.settleFocus(session, at, left) ?: return
        // The builders' focus speed counts up to the moment the session ends.
        tick()
        // A session that ended while the phone slept counts for the day it ended on.
        val day = Instant.ofEpochMilli(minOf(at, session.endsAt)).atZone(ZoneId.systemDefault()).toLocalDate()
        update(Actions.finishFocus(state, result, day))
        focusJob?.cancel()
        Focus.stop(app)
        val reward = Rules.focusReward(result)
        if (result.finished) Audio.play(Sfx.FocusEnd)
        message = if (result.finished) "Session held. +$reward embers."
        else "You left after ${result.minutesDone} min. +$reward embers, half the minutes."
    }

    // Debug builds only: shortcuts for trying every screen without waiting days.

    override fun debugGrant() {
        val finished = state.sites.size
        update(Actions.finishAll(state.copy(store = state.store + Stock(food = 800, timber = 1000, iron = 125, embers = 300)), System.currentTimeMillis()))
        message = "Granted a pile of everything" + if (finished > 0) " and finished $finished buildings" else ""
    }

    override fun debugAddDay() {
        val first = state.activeDays.minOrNull() ?: today
        update(state.copy(activeDays = state.activeDays + first.minusDays(1)))
        message = "${state.activeDays.size} active days"
    }

    override fun debugJump(age: Int) {
        val reached = Actions.finishAll(Playthrough.villageAt(age), System.currentTimeMillis())
        // The scripted player has often just spent its army, so the camps are filled for testing.
        val s = Playthrough.fill(reached.copy(store = reached.store + Stock(food = 40 * Village.space(reached), timber = 10 * Village.space(reached), iron = 50)))
        update(s.copy(habits = state.habits, tasks = state.tasks, focus = state.focus, activeDays = s.activeDays + state.activeDays, army = s.army))
        message = "Jumped to ${Village.hearthTitle(age)}"
    }

    /** Adds three sample habits with some history and a task, so the screens have something to show. */
    override fun debugSamples() {
        val t = today
        fun past(vararg back: Long) = back.map { t.minusDays(it) }.toSet()
        update(
            state.copy(
                habits = state.habits + listOf(
                    Habit("read", "Read", doneOn = past(1, 2, 3, 5), yields = Res.Food),
                    Habit("run", "Run", Schedule.TimesPerWeek(3), doneOn = past(2), yields = Res.Food),
                    Habit("stretch", "Stretch", doneOn = past(1, 3), yields = Res.Timber),
                ).filter { h -> state.habits.none { it.id == h.id } },
                tasks = state.tasks + listOf(
                    Task("tax", "Tax letter", listOf(Step("Open the envelope"), Step("Find last year's form"), Step("Fill in page 1"), Step("Post it"))),
                ).filter { k -> state.tasks.none { it.id == k.id } },
                activeDays = state.activeDays + past(1, 2, 3, 5),
            ),
        )
        message = "Added sample habits and a task"
    }

    /** Throws the village away and starts a new one at the tour's first step, as a fresh install does. */
    override fun debugReplayTour() {
        stopStart()
        focusJob?.cancel()
        Focus.stop(app)
        fight = null
        placing = null
        selected = null
        wallDraft = null
        selectedWall = null
        Reminders.sync(app, state.habits, emptyList())
        state = Onboarding.start()
        saves.trySend(state)
    }

    override val debug: Boolean get() = BuildConfig.DEBUG

    // The first-run tour.

    override fun tourNext() = update(Onboarding.next(state))

    override fun tourEnd() = update(Onboarding.end(state))

    /** Debug builds start the same as a release: the sample habits are a debug-menu entry. */
    private fun firstRun(): GameState = Onboarding.start()
}
