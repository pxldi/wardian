package app.keepwell.core

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

/**
 * The steps of the first-run tour, in order. The names are part of the save format: never rename
 * them. A save from before the tour has no step and loads as [Done], so it never shows the tour.
 */
@Serializable
enum class Tour(val title: String) {
    Welcome("Welcome"),
    Habit("First habit"),
    Keep("First keep"),
    Build("First build"),
    Fight("First fight"),
    Farewell("Well kept"),
    Done("");

    /** The step's place in the tour, from 1, as the coach marks count it. */
    val number: Int get() = ordinal + 1

    companion object {
        /** The steps the player sees; [Done] is not one of them. */
        val STEPS = entries.filter { it != Done }
    }
}

/** A habit the welcome screen offers to start with. [goal] is preset in the editor and can be changed there. */
data class Starter(val name: String, val yields: Res, val goal: Goal?)

/** Where the keep step stands: the habit can be kept now, its window is shut, or it was kept. */
sealed interface KeepStage {
    data class Open(val habit: Habit) : KeepStage
    data class Shut(val habit: Habit, val opens: LocalTime, val closed: Boolean) : KeepStage
    data class Kept(val habit: Habit, val amount: Int) : KeepStage
}

/** Where the fight step stands: a workshop to build first, troops to train, or the attack. */
sealed interface FightStage {
    data object Workshop : FightStage
    data class Train(val more: Int) : FightStage
    data object Attack : FightStage
}

/**
 * The first-run tour: welcome, a first habit, keeping it, a first building and a first fight. The
 * step is saved, so a restart resumes it. A step ends by what the player did in the game, so the
 * tour reads the state after each action; only the keep step and the farewell wait for a tap.
 *
 * Rule changes the tour needs, all only while it runs:
 * - The tour's village starts with [START_ARMY] clay brutes instead of four, so the player has room
 *   to train some. Leaving the tour before the fight step gives the other two back.
 * - Its first workshop is built in [QUICK_MS] instead of 10 minutes.
 * - Raiders do not gather at noon ([Nudges.observe]).
 */
object Onboarding {
    val STARTERS = listOf(
        Starter("Wake up", Res.Timber, Goal.Sleep),
        Starter("Walk", Res.Timber, Goal.Exercise),
        Starter("Cook", Res.Food, Goal.Other),
        Starter("Read", Res.Food, Goal.Study),
        Starter("Stretch", Res.Timber, Goal.Exercise),
    )

    /** The building the tour builds: the workshop, because the fight after it needs troops. */
    val BUILD = Kind.Barracks

    /** How long the tour's first workshop takes to build, in milliseconds of real time. */
    const val QUICK_MS = 15_000L

    /** The place the tour attacks. */
    const val TARGET = "den"

    /** The clay brutes the tour's fight wants; [BattleTest] shows four take the den. */
    const val ARMY = 4

    /** The clay brutes the tour's village starts with, so two can be trained. */
    const val START_ARMY = 2

    /** A new game: the usual village with the tour at its first step. */
    fun start(): GameState = Start.village().copy(army = mapOf(Troop.Warden to START_ARMY), tour = Tour.Welcome)

    fun active(s: GameState): Boolean = s.tour != Tour.Done

    /**
     * Moves the tour on for every step whose goal [s] already meets: a habit made, a workshop
     * standing, the den taken. A keep step with no habit to keep is passed over.
     */
    fun advance(s: GameState): GameState {
        var t = s.tour
        while (true) {
            val next = when (t) {
                Tour.Habit -> if (s.habits.isNotEmpty()) Tour.Keep else t
                Tour.Keep -> if (s.habits.isEmpty()) Tour.Build else t
                Tour.Build -> if (Village.level(s, BUILD) >= 1) Tour.Fight else t
                Tour.Fight -> if (TARGET in s.taken) Tour.Farewell else t
                else -> t
            }
            if (next == t) break
            t = next
        }
        return if (t == s.tour) s else s.copy(tour = t)
    }

    /** The player tapped Next or Skip: on to the following step, past any whose goal is already met. */
    fun next(s: GameState): GameState {
        if (s.tour == Tour.Done) return s
        val following = Tour.entries[s.tour.ordinal + 1]
        return if (following == Tour.Done) end(s) else advance(s.copy(tour = following))
    }

    /** The tour is over, finished or left. Leaving before the fight step returns the start's brutes. */
    fun end(s: GameState): GameState {
        if (s.tour == Tour.Done) return s
        val start = Start.village().army[Troop.Warden] ?: 0
        val have = s.army[Troop.Warden] ?: 0
        val room = Village.space(s) - Village.used(s)
        val back = if (s.tour < Tour.Fight) (start - have).coerceIn(0, room) else 0
        return s.copy(tour = Tour.Done, army = if (back > 0) s.army + (Troop.Warden to have + back) else s.army)
    }

    /** The tour's workshop goes up in [QUICK_MS]. Called right after the player places it. */
    fun quick(s: GameState): GameState {
        if (s.tour != Tour.Build) return s
        return s.copy(sites = s.sites.map { if (it.kind == BUILD && !it.upgrade && it.left > QUICK_MS) it.copy(left = QUICK_MS, length = QUICK_MS) else it })
    }

    /** The habit the keep step is about: the first one made. */
    fun keep(s: GameState, day: LocalDate, at: LocalTime): KeepStage? {
        val h = s.habits.firstOrNull() ?: return null
        if (day in h.doneOn) return KeepStage.Kept(h, Rules.habitReward(h.copy(doneOn = h.doneOn - day), day))
        val w = h.window
        if (w != null && !w.contains(at)) return KeepStage.Shut(h, w.opens, closed = at.isAfter(w.closes))
        return KeepStage.Open(h)
    }

    fun fight(s: GameState): FightStage {
        val ready = Troop.entries.sumOf { Village.ready(s, it) }
        val room = Village.space(s) - Village.used(s)
        val canTrain = Actions.blockedTrain(s, Troop.Warden) == null
        return when {
            ready >= ARMY || room <= 0 -> FightStage.Attack
            Village.level(s, Kind.Barracks) == 0 -> if (ready > 0) FightStage.Attack else FightStage.Workshop
            !canTrain && ready > 0 -> FightStage.Attack
            else -> FightStage.Train(minOf(ARMY - ready, room))
        }
    }
}
