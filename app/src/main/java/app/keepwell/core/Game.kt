@file:UseSerializers(DaySerializer::class, TimeSerializer::class)

package app.keepwell.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** How often a habit is due. The serial names are part of the save format: never rename them. */
@Serializable
sealed interface Schedule {
    @Serializable
    @SerialName("daily")
    data object Daily : Schedule

    @Serializable
    @SerialName("per-week")
    data class TimesPerWeek(val times: Int) : Schedule
}

/**
 * A habit's target time and the window round it, for example 7:00 with 6:45 to 7:15. The habit can
 * be kept only inside the window. A window never crosses midnight: [fitted] trims it to the day.
 */
@Serializable
data class Window(val at: LocalTime, val early: Int = 15, val late: Int = 15) {
    val opens: LocalTime get() = at.minusMinutes(early.toLong())
    val closes: LocalTime get() = at.plusMinutes(late.toLong())

    fun contains(t: LocalTime): Boolean = !t.isBefore(opens) && !t.isAfter(closes)

    /** This window with its edges pulled in so it starts and ends on the same day. */
    fun fitted(): Window {
        val minute = at.hour * 60 + at.minute
        return copy(at = at.withSecond(0).withNano(0), early = early.coerceIn(0, minute), late = late.coerceIn(0, 24 * 60 - 1 - minute))
    }
}

@Serializable
data class Habit(
    val id: String,
    val name: String,
    val schedule: Schedule = Schedule.Daily,
    /**
     * No longer used: a day counts only when the habit itself is done. Kept so saves that have it
     * still load; its value is ignored and dropped the next time the habit is saved. A day ticked
     * with the old smallest version is in [doneOn] like any other and stays kept.
     */
    val smallestVersion: String? = null,
    val doneOn: Set<LocalDate> = emptySet(),
    /** The time of day to be reminded, or null for no reminder. */
    val remindAt: LocalTime? = null,
    /** What keeping it brings to the village. */
    val yields: Res = Res.Food,
    /** The time it is kept at, or null for any time of day. */
    val window: Window? = null,
    /** What it works towards; a goal gives the village a building of its own. */
    val goal: Goal? = null,
    /** How many times the owner took a harder version ([Growth]). */
    val grown: Int = 0,
    /** The last day the owner answered a harder-version suggestion, yes or no. */
    val askedOn: LocalDate? = null,
)

@Serializable
data class Step(val text: String, val done: Boolean = false)

/** A dreaded one-off task, split into steps so the first one is small enough to start. */
@Serializable
data class Task(val id: String, val name: String, val steps: List<Step>) {
    val nextStep: Step? get() = steps.firstOrNull { !it.done }
    val isDone: Boolean get() = steps.all { it.done }
}

data class FocusResult(val minutesDone: Int, val minutesPlanned: Int) {
    val finished: Boolean get() = minutesDone >= minutesPlanned
}

/**
 * A running focus session. Times are epoch milliseconds and the session is saved, so it keeps
 * counting while the phone sleeps or the app is killed, and pays out when the app next runs.
 */
@Serializable
data class FocusSession(val minutes: Int, val startedAt: Long) {
    val endsAt: Long get() = startedAt + minutes * 60_000L

    fun secondsLeft(now: Long): Int = ((endsAt - now + 999) / 1000).coerceAtLeast(0).toInt()
}

@Serializable
data class GameState(
    val habits: List<Habit> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val activeDays: Set<LocalDate> = emptySet(),
    val focus: FocusSession? = null,
    val store: Stock = Stock(),
    val buildings: List<Building> = emptyList(),
    /** Trained troops in the camps. Troops sent into an attack are spent and leave this count. */
    val army: Map<Troop, Int> = emptyMap(),
    val troopLevels: Map<Troop, Int> = emptyMap(),
    /** Campaign targets that are yours. */
    val taken: Set<String> = emptySet(),
    /** Places of [taken] built up into outposts, which pay their tribute twice. */
    val outposts: Set<String> = emptySet(),
    /** The last time raiders came for an outpost, and whether they were driven off. */
    val retake: Retake = Retake(),
    /** Best stars per target. */
    val stars: Map<String, Int> = emptyMap(),
    /** What the trader sold on the last day anyone traded. */
    val trade: Trade = Trade(),
    /** Days kept per goal, which level its building. It outlives the goal's habits. */
    val goals: Map<Goal, GoalDays> = emptyMap(),
    /** When the bell tower last rang, in epoch milliseconds. Builders work faster for an hour after. */
    val bellAt: Long? = null,
    /** Raiders gathered at the fog edge because nothing was done by noon. */
    val nudge: Nudge = Nudge(),
    /** The night watch of the last kept bedtime habit, and its free wisp for the next defence. */
    val watch: Watch = Watch(),
    /** The last day a defence was held; it pays once a day. */
    val defendedOn: LocalDate? = null,
    val banners: Int = 0,
    val nextId: Int = 1,
    /** Buildings and upgrades under way. */
    val sites: List<Construction> = emptyList(),
    /** When [sites] last moved on, in epoch milliseconds. */
    val clock: Long = 0,
    /** Wall tiles round the village. */
    val walls: List<Wall> = emptyList(),
    /** The first-run tour's step ([Onboarding]). Saves from before the tour have none and never show it. */
    val tour: Tour = Tour.Done,
)

/**
 * The habit and focus rules. Every function is pure so the numbers can be tuned and tested
 * without a device. Principle from PRODUCT.md: nothing earned is ever taken away.
 */
object Rules {
    const val HABIT_BASE = 10
    const val MOMENTUM_CAP = 10
    const val COMEBACK_BONUS = 5
    /** Embers for pressing "just 2 minutes". */
    const val START_BONUS = 2
    /** Embers for a finished task step. */
    const val STEP_REWARD = 5
    const val FOCUS_FINISH_BONUS_PERCENT = 20
    /** Embers for keeping a timed habit inside its window, on top of its own resource. */
    const val TIMED_EMBERS = 9

    /** Days kept in the 14 days before [day]. A miss dents it by one; it never drops to zero at once. */
    fun momentum(habit: Habit, day: LocalDate): Int =
        (1..14).count { habit.doneOn.contains(day.minusDays(it.toLong())) }.coerceAtMost(MOMENTUM_CAP)

    fun isDue(habit: Habit, day: LocalDate): Boolean = when (val s = habit.schedule) {
        Schedule.Daily -> true
        is Schedule.TimesPerWeek -> {
            val monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            habit.doneOn.count { !it.isBefore(monday) && !it.isAfter(day) } < s.times
        }
    }

    /**
     * A reminder only speaks for a habit still due that day, so a kept habit stays quiet. A timed
     * habit whose window has closed by [at] stays quiet too: it can no longer be kept today.
     */
    fun shouldRemind(habit: Habit, day: LocalDate, at: LocalTime? = null): Boolean =
        habit.remindAt != null && day !in habit.doneOn && isDue(habit, day) &&
            (at == null || habit.window == null || !at.isAfter(habit.window.closes))

    /**
     * True when [habit] can be ticked at [at]. A habit without a window can be ticked at any time; a
     * timed one only inside its window, so a call without a time cannot tick it.
     */
    fun canCheck(habit: Habit, at: LocalTime?): Boolean = habit.window == null || (at != null && habit.window.contains(at))

    /** The first moment after [now] that shows [at] on the clock; on a day that skips it, the system's shifted time. */
    fun nextReminder(at: LocalTime, now: ZonedDateTime): ZonedDateTime {
        val today = ZonedDateTime.of(now.toLocalDate(), at, now.zone)
        return if (today.isAfter(now)) today else ZonedDateTime.of(now.toLocalDate().plusDays(1), at, now.zone)
    }

    /** How much of its resource a habit brings. The day after a miss pays extra: coming back is what counts. */
    fun habitReward(habit: Habit, day: LocalDate): Int {
        val missedYesterday = habit.schedule == Schedule.Daily &&
            habit.doneOn.isNotEmpty() && !habit.doneOn.contains(day.minusDays(1))
        return HABIT_BASE + momentum(habit, day) + if (missedYesterday) COMEBACK_BONUS else 0
    }

    /** Embers from a session. Leaving early keeps half the minutes done; nothing is confiscated. */
    fun focusReward(r: FocusResult): Int {
        val minutes = r.minutesDone.coerceAtMost(r.minutesPlanned)
        return if (r.finished) minutes + minutes * FOCUS_FINISH_BONUS_PERCENT / 100 else minutes / 2
    }

    /**
     * What [f] has earned at [now]: null while it still runs. A session past its end counts as
     * held even if the owner left after the end; [left] before the end pays the minutes done.
     */
    fun settleFocus(f: FocusSession, now: Long, left: Boolean): FocusResult? {
        if (now >= f.endsAt) return FocusResult(f.minutes, f.minutes)
        if (!left) return null
        val done = ((now - f.startedAt) / 60_000L).toInt().coerceIn(0, f.minutes)
        return FocusResult(done, f.minutes)
    }
}

/** State transitions, one per player action. A function that cannot act returns the state unchanged or null. */
object Actions {
    /**
     * The first action of a day makes it active: the village yields and tribute comes in.
     */
    fun markActive(s: GameState, day: LocalDate): GameState {
        if (day in s.activeDays) return s
        return s.copy(activeDays = s.activeDays + day, store = s.store + Village.dailyYield(s))
    }

    /**
     * Ticks a habit for [day] at the time [at]. A timed habit outside its window stays open: a missed
     * window is a missed day, for momentum and the comeback bonus alike. One kept in its window pays
     * [Rules.TIMED_EMBERS] embers besides.
     */
    fun checkHabit(s: GameState, habitId: String, day: LocalDate, at: LocalTime? = null, now: Long? = null): GameState {
        val habit = s.habits.firstOrNull { it.id == habitId } ?: return s
        if (day in habit.doneOn || !Rules.canCheck(habit, at)) return s
        val reward = Stock.of(habit.yields, Rules.habitReward(habit, day)) + if (habit.window != null) Stock(embers = Rules.TIMED_EMBERS) else Stock()
        val habits = s.habits.map { if (it.id == habitId) it.copy(doneOn = it.doneOn + day) else it }
        val kept = markActive(s, day).let { it.copy(store = it.store + reward, habits = habits) }
        return NightWatch.kept(Goals.kept(kept, habit, day, now), habit, day)
    }

    /** Pressing "just 2 minutes" pays before any work is done: starting is the hard part. */
    fun startTask(s: GameState, day: LocalDate): GameState =
        markActive(s, day).let { it.copy(store = it.store + Stock(embers = Rules.START_BONUS)) }

    fun completeStep(s: GameState, taskId: String, day: LocalDate): GameState {
        val task = s.tasks.firstOrNull { it.id == taskId } ?: return s
        val idx = task.steps.indexOfFirst { !it.done }
        if (idx < 0) return s
        val steps = task.steps.mapIndexed { i, st -> if (i == idx) st.copy(done = true) else st }
        val tasks = s.tasks.map { if (it.id == taskId) it.copy(steps = steps) else it }
        return markActive(s, day).let { it.copy(store = it.store + Stock(embers = Rules.STEP_REWARD), tasks = tasks) }
    }

    /** A second start while one runs is ignored, so a double tap cannot reset the clock. */
    fun startFocus(s: GameState, minutes: Int, now: Long): GameState =
        if (s.focus != null || minutes <= 0) s else s.copy(focus = FocusSession(minutes, now))

    /** Focus minutes become embers. */
    fun finishFocus(s: GameState, result: FocusResult, day: LocalDate): GameState {
        val next = s.copy(focus = null, store = s.store + Stock(embers = Rules.focusReward(result)))
        return if (result.minutesDone > 0) markActive(next, day) else next
    }

    // The village.

    /** Pays for a new building and puts the builders on it. [now] is epoch milliseconds. */
    fun build(s: GameState, kind: Kind, x: Int, z: Int, now: Long): GameState? {
        val cost = kind.levels[0].cost
        if (Village.blockedBuild(s, kind) != null || !s.store.covers(cost) || !Village.fits(s, kind.size, x, z)) return null
        val site = Construction(s.nextId, kind, 1, x, z, kind.levels[0].minutes * 60_000L)
        return begin(s.copy(store = s.store - cost, nextId = s.nextId + 1), site, now)
    }

    fun upgrade(s: GameState, id: Int, now: Long): GameState? {
        val b = s.buildings.firstOrNull { it.id == id } ?: return null
        if (Village.blockedUpgrade(s, b) != null) return null
        val cost = b.kind.levels[b.level].cost
        if (!s.store.covers(cost)) return null
        val site = Construction(b.id, b.kind, b.level + 1, b.x, b.z, b.kind.levels[b.level].minutes * 60_000L, upgrade = true)
        return begin(s.copy(store = s.store - cost), site, now)
    }

    private fun begin(s: GameState, site: Construction, now: Long): GameState {
        // Bring the others up to now first, so the new site does not count time that passed before it.
        val moved = advance(s, now)
        return if (site.left <= 0) complete(moved, site) else moved.copy(sites = moved.sites + site, clock = now)
    }

    /**
     * Moves every site on to [now]. Builders work in real time, and [Village.FOCUS_BUILD_SPEED]
     * times faster for the part of the time a focus session ran. Upgraded houses add
     * [Village.buildPercent] on top. Finished sites become buildings.
     */
    fun advance(s: GameState, now: Long): GameState {
        if (s.sites.isEmpty() || now <= s.clock) return s
        val f = s.focus
        val focused = if (f == null) 0L else (minOf(now, f.endsAt) - maxOf(s.clock, f.startedAt)).coerceAtLeast(0L)
        // The bell's hour adds its speed only where no focus session runs: the faster of the two counts.
        val bell = s.bellAt
        val rung = if (bell == null) 0L else (minOf(now, bell + Goals.BELL_HOUR) - maxOf(s.clock, bell)).coerceAtLeast(0L)
        val both = if (bell == null || f == null) 0L
        else (minOf(now, bell + Goals.BELL_HOUR, f.endsAt) - maxOf(s.clock, bell, f.startedAt)).coerceAtLeast(0L)
        val work = ((now - s.clock) + focused * (Village.FOCUS_BUILD_SPEED - 1) + ((rung - both) * (Goals.bellSpeed(s) - 1f)).toLong()) *
            Village.buildPercent(s) / 100
        val (done, going) = s.sites.map { it.copy(left = it.left - work) }.partition { it.left <= 0 }
        var next = s.copy(sites = going, clock = now)
        for (c in done) next = complete(next, c)
        return next
    }

    private fun complete(s: GameState, c: Construction): GameState =
        if (c.upgrade) s.copy(buildings = s.buildings.map { if (it.id == c.id) it.copy(level = c.level) else it })
        else s.copy(buildings = s.buildings + Building(c.id, c.kind, c.level, c.x, c.z))

    /** Takes [ms] off the site nearest to done; it is finished at once if that was all it had left. */
    fun hurry(s: GameState, ms: Long): GameState {
        val c = s.sites.minByOrNull { it.left } ?: return s
        val left = c.left - ms
        if (left > 0) return s.copy(sites = s.sites.map { if (it === c) it.copy(left = left) else it })
        return complete(s.copy(sites = s.sites.filterNot { it === c }), c)
    }

    /** Finishes every site at once. Debug builds use it to jump ahead. */
    fun finishAll(s: GameState, now: Long): GameState {
        var next = s.copy(sites = emptyList(), clock = now)
        for (c in s.sites) next = complete(next, c)
        return next
    }

    /** Milliseconds until [c] is done in [s] if nobody focuses, or if a session runs the whole time. */
    fun timeLeft(s: GameState, c: Construction, focusing: Boolean): Long {
        val real = (c.left * 100 + Village.buildPercent(s) - 1) / Village.buildPercent(s)
        return if (focusing) (real + Village.FOCUS_BUILD_SPEED - 1) / Village.FOCUS_BUILD_SPEED else real
    }

    /** Lays wall on every free tile of [tiles] at once; walls need no builders. Null when any tile is blocked. */
    fun buildWalls(s: GameState, tiles: List<Pair<Int, Int>>): GameState? {
        if (Walls.blockedLine(s, tiles) != null) return null
        val new = tiles.distinct().filter { (x, z) -> Walls.at(s, x, z) == null }.map { (x, z) -> Wall(x, z) }
        return s.copy(store = s.store - Walls.cost(s, tiles), walls = s.walls + new)
    }

    /** Raises each of [walls] one level at once. Null when one cannot go up or the store is short. */
    fun upgradeWalls(s: GameState, walls: List<Wall>): GameState? {
        val cost = Walls.upgradeCost(walls)
        if (Walls.blockedUpgrade(s, walls) != null || !s.store.covers(cost)) return null
        val up = walls.map { it.x to it.z }.toSet()
        return s.copy(store = s.store - cost, walls = s.walls.map { if (it.x to it.z in up) it.copy(level = it.level + 1) else it })
    }

    /** Takes a wall tile down. Nothing is paid back. */
    fun removeWall(s: GameState, x: Int, z: Int): GameState = s.copy(walls = s.walls.filterNot { it.x == x && it.z == z })

    /** Moves a building, or the site of a new one. An upgrade under way moves with its building. */
    fun move(s: GameState, id: Int, x: Int, z: Int): GameState? {
        val size = s.buildings.firstOrNull { it.id == id }?.kind?.size ?: s.sites.firstOrNull { it.id == id }?.kind?.size ?: return null
        if (!Village.fits(s, size, x, z, except = id)) return null
        return s.copy(
            buildings = s.buildings.map { if (it.id == id) it.copy(x = x, z = z) else it },
            sites = s.sites.map { if (it.id == id) it.copy(x = x, z = z) else it },
        )
    }

    /** Why [t] cannot be trained now, or null. */
    fun blockedTrain(s: GameState, t: Troop): String? = when {
        Village.hearth(s) < t.hearth -> "Opens at ${Village.hearthTitle(t.hearth)}"
        Village.level(s, Kind.Barracks) < t.barracks ->
            if (t.barracks == 1) "Build a workshop first" else "Needs workshop level ${t.barracks}"
        Village.used(s) + t.space > Village.space(s) -> "No room. Build or upgrade an army camp"
        !s.store.covers(t.cost) -> "Not enough ${t.cost.parts.first { (r, n) -> s.store[r] < n }.first.label}"
        else -> null
    }

    fun train(s: GameState, t: Troop): GameState? {
        if (blockedTrain(s, t) != null) return null
        return s.copy(store = s.store - t.cost, army = s.army + (t to (s.army[t] ?: 0) + 1))
    }

    fun blockedResearch(s: GameState, t: Troop): String? {
        val now = Village.troopLevel(s, t)
        return when {
            Village.researchGate(s, t, now) != null -> Village.researchGate(s, t, now)
            !s.store.covers(Village.RESEARCH[now - 1]) -> "Needs ${Village.RESEARCH[now - 1].describe()}"
            else -> null
        }
    }

    fun research(s: GameState, t: Troop): GameState? {
        if (blockedResearch(s, t) != null) return null
        val now = Village.troopLevel(s, t)
        return s.copy(store = s.store - Village.RESEARCH[now - 1], troopLevels = s.troopLevels + (t to now + 1))
    }

    /** After an attack: spoils, stars, the target taken, and every troop sent in gone from the camps. */
    fun settleRaid(s: GameState, targetId: String, r: BattleResult): GameState {
        val t = Campaign.target(targetId) ?: return s
        val spoils = Campaign.spoils(s, t, r)
        val best = maxOf(s.stars[targetId] ?: 0, r.stars)
        val army = Troop.entries.associateWith { ((s.army[it] ?: 0) - (r.spent[it] ?: 0)).coerceAtLeast(0) }.filterValues { it > 0 }
        return s.copy(
            store = s.store + spoils,
            stars = s.stars + (targetId to best),
            taken = if (r.stars > 0 && !t.repeatable) s.taken + targetId else s.taken,
            army = army,
        )
    }

    /** A held defence pays once a day. Nothing breaks and no troop is spent, win or lose. */
    fun settleDefence(before: GameState, day: LocalDate, held: Boolean): GameState {
        val s = NightWatch.spend(before)
        if (!held || s.defendedOn == day) return s
        return s.copy(store = s.store + Campaign.defenceReward(Village.hearth(s)), defendedOn = day, banners = s.banners + 1)
    }

    // Editing. None of these touch the village: a deleted habit keeps everything it already earned.

    /** Adds or edits a habit. A new goal puts its building in the village at once. */
    fun saveHabit(s: GameState, habit: Habit): GameState {
        val old = s.habits.firstOrNull { it.id == habit.id }
            ?: return Goals.settle(s, s.copy(habits = s.habits + habit.copy(name = habit.name.trim(), window = habit.window?.fitted(), smallestVersion = null)))
        // The editor never carries history: the days already done stay with the habit.
        val kept = habit.copy(name = habit.name.trim(), doneOn = old.doneOn, window = habit.window?.fitted(), grown = old.grown, askedOn = old.askedOn, smallestVersion = null)
        return Goals.settle(s, s.copy(habits = s.habits.map { if (it.id == habit.id) kept else it }))
    }

    fun deleteHabit(s: GameState, id: String): GameState = Goals.settle(s, s.copy(habits = s.habits.filterNot { it.id == id }))

    /** Blank steps are dropped; a task needs a name and at least one step. */
    fun saveTask(s: GameState, task: Task): GameState {
        val clean = task.copy(name = task.name.trim(), steps = task.steps.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() })
        if (clean.name.isEmpty() || clean.steps.isEmpty()) return s
        return if (s.tasks.any { it.id == task.id }) s.copy(tasks = s.tasks.map { if (it.id == task.id) clean else it })
        else s.copy(tasks = s.tasks + clean)
    }

    fun deleteTask(s: GameState, id: String): GameState = s.copy(tasks = s.tasks.filterNot { it.id == id })

    /** The now-task is the first unfinished one; pinning moves a task to the front. */
    fun pinTask(s: GameState, id: String): GameState {
        val task = s.tasks.firstOrNull { it.id == id } ?: return s
        return s.copy(tasks = listOf(task) + s.tasks.filterNot { it.id == id })
    }
}

/** Where a new village starts. */
object Start {
    /**
     * A fresh install: the hall, one house for a second builder, a little stock and four clay
     * brutes, so the first build and the first attack are open.
     */
    fun village(): GameState {
        val hallX = (Village.SIZE - 3) / 2
        return GameState(
            buildings = listOf(Building(1, Kind.Hall, 1, hallX, hallX), Building(2, Kind.House, 1, hallX - 5, hallX)),
            store = Stock(food = 80, timber = 160, embers = 40),
            army = mapOf(Troop.Warden to 4),
            nextId = 3,
        )
    }
}
