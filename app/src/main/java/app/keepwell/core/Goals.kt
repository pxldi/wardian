@file:UseSerializers(DaySerializer::class)

package app.keepwell.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/** What a habit works towards. Each goal gives the village one building. The names are save ids. */
@Serializable
enum class Goal(val label: String, val kind: Kind) {
    Sleep("Sleep and waking", Kind.BellTower),
    Exercise("Exercise", Kind.TrainingYard),
    Study("Study and reading", Kind.Scriptorium),
    Other("Another goal", Kind.StandingStone),
}

/**
 * Days a goal was kept since its count last started, and the last of them, so each day counts once.
 * [raised] is how often the owner took a harder version of one of its habits; each raises the cap.
 */
@Serializable
data class GoalDays(val kept: Int = 0, val last: LocalDate? = null, val raised: Int = 0)

/**
 * Goal buildings. A goal's building stands as soon as a habit has the goal. Without a timed habit it
 * levels by itself with the days the goal is kept; with one it is raised with embers
 * instead, so a timed routine is part of the climb. The building keeps its level for good.
 */
object Goals {
    /** How long the builders work faster after the bell rings. */
    const val BELL_HOUR = 3_600_000L

    /** Days kept that bring each level when no timed habit serves the goal. Index is the level less one. */
    val DAYS = listOf(0, 7, 21)

    /** The level every goal building needs before the Hearth can reach a level, by that level less one. Later levels need 3. */
    val FOR_HEARTH = listOf(0, 1, 2)

    /** How much faster builders work in the hour after the bell, by the bell tower's level. */
    val BELL_SPEED = listOf(1.5f, 2f, 2.5f)

    /** Health of the village's troops, by the training yard's level. */
    val TOUGHNESS = listOf(1.05f, 1.1f, 1.15f)

    /** The share the standing stone adds to every yield, by its level. */
    val BOOST = listOf(0.05f, 0.08f, 0.12f)

    fun goalOf(k: Kind): Goal? = Goal.entries.firstOrNull { it.kind == k }

    fun building(s: GameState, g: Goal): Building? = s.buildings.firstOrNull { it.kind == g.kind }

    fun level(s: GameState, g: Goal): Int = building(s, g)?.level ?: 0

    /** Goals that a habit has now. A goal whose habits were all deleted keeps its building but gates nothing. */
    fun live(s: GameState): Set<Goal> = s.habits.mapNotNull { it.goal }.toSet()

    /** True when a timed habit serves [g], so its building is raised with embers. */
    fun timed(s: GameState, g: Goal): Boolean = s.habits.any { it.goal == g && it.window != null }

    fun days(s: GameState, g: Goal): Int = s.goals[g]?.kept ?: 0

    /** The level a goal building may reach before the owner takes a harder version of one of its habits. */
    const val BASE_CAP = 2

    /** The highest level [g]'s building may reach: one more for each harder version taken. */
    fun cap(s: GameState, g: Goal): Int = minOf(BASE_CAP + (s.goals[g]?.raised ?: 0), g.kind.levels.size)

    private fun by(list: List<Float>, level: Int, none: Float) = if (level <= 0) none else list[(level - 1).coerceAtMost(list.lastIndex)]

    fun bellSpeed(s: GameState): Float = by(BELL_SPEED, level(s, Goal.Sleep), 1f)

    fun toughness(s: GameState): Float = by(TOUGHNESS, level(s, Goal.Exercise), 1f)

    fun boost(s: GameState): Float = by(BOOST, level(s, Goal.Other), 0f)

    /**
     * After habits change: every live goal gets its building, and a goal that lost its last timed
     * habit starts its count of days kept again from zero, as docs/CONTENT.md says.
     */
    fun settle(before: GameState, after: GameState): GameState {
        var s = after
        for (g in live(s)) {
            if (building(s, g) != null) continue
            val (x, z) = Village.freeSpot(s, g.kind) ?: continue
            s = s.copy(buildings = s.buildings + Building(s.nextId, g.kind, 1, x, z), nextId = s.nextId + 1)
        }
        for (g in Goal.entries) if (timed(before, g) && !timed(s, g)) {
            s = s.copy(goals = s.goals + (g to GoalDays(raised = s.goals[g]?.raised ?: 0)))
        }
        return levelUp(s)
    }

    /** [habit] was kept on [day]: its goal counts the day once, and the bell rings at [now]. */
    fun kept(s: GameState, habit: Habit, day: LocalDate, now: Long?): GameState {
        val g = habit.goal ?: return s
        val d = s.goals[g] ?: GoalDays()
        var next = if (d.last == day) s else s.copy(goals = s.goals + (g to d.copy(kept = d.kept + 1, last = day)))
        if (g == Goal.Sleep && now != null && building(next, g) != null) next = next.copy(bellAt = now)
        return levelUp(next)
    }

    /** Raises every goal building without a timed habit to the level its days kept allow. Never lowers one. */
    fun levelUp(s: GameState): GameState {
        var next = s
        for (g in Goal.entries) {
            val b = building(next, g) ?: continue
            if (timed(next, g)) continue
            val earned = DAYS.indexOfLast { days(next, g) >= it } + 1
            val to = minOf(earned, cap(next, g))
            if (to > b.level) next = next.copy(buildings = next.buildings.map { if (it.id == b.id) it.copy(level = to) else it })
        }
        return next
    }

    /** Why [b], the building of [g], cannot go up a level by hand now, or null. Costs are checked apart. */
    fun blockedUpgrade(s: GameState, b: Building, g: Goal): String? = when {
        b.level >= cap(s, g) -> "Take a harder version of its habit to raise it further"
        !timed(s, g) -> "Levels by itself at ${DAYS[b.level]} days kept (${days(s, g)} so far)"
        else -> null
    }

    /**
     * Why the Hearth cannot reach [level] for want of a goal building, or null. Only goals with a habit
     * count. The Hearth never asks for more than the building's cap, so a player who declines a harder
     * habit is not shut out of the next Hearth level.
     */
    fun blockedHearth(s: GameState, level: Int): String? {
        val base = FOR_HEARTH.getOrElse(level - 1) { 3 }
        for (g in live(s)) {
            val b = building(s, g) ?: continue
            val need = minOf(base, cap(s, g))
            if (b.level < need) return "Needs the ${b.kind.label.lowercase()} at level $need"
        }
        return null
    }
}
