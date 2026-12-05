package app.keepwell.core

import java.time.LocalDate

/** A harder version of a habit for the owner to take or leave. [next] is null when only the owner can say what harder means. */
data class Suggestion(val habitId: String, val text: String, val next: Habit?)

/**
 * Habit growth. After about three good weeks the game suggests a harder version: 1 page becomes 5,
 * a wake-up 15 minutes earlier, one more day a week. Yes pays embers and raises the goal building's
 * cap; no costs nothing, and the next suggestion waits another three weeks either way.
 */
object Growth {
    /** The days looked back on. */
    const val WEEKS_DAYS = 21

    /** Embers for taking a harder version. */
    const val EMBERS = 30

    /** Minutes a timed sleep habit moves earlier. */
    const val EARLIER = 15L

    /** True when [h] was kept on at least six days in seven of what it asks over the last three weeks. */
    fun goodWeeks(h: Habit, day: LocalDate): Boolean {
        val kept = (1..WEEKS_DAYS).count { day.minusDays(it.toLong()) in h.doneOn }
        val asked = when (val sc = h.schedule) {
            Schedule.Daily -> WEEKS_DAYS
            is Schedule.TimesPerWeek -> sc.times * WEEKS_DAYS / 7
        }
        return kept >= asked * 6 / 7
    }

    /** A harder version of [h] on [day], or null when it is not time to ask. */
    fun suggest(h: Habit, day: LocalDate): Suggestion? {
        val last = h.askedOn
        if (last != null && last.plusDays(WEEKS_DAYS.toLong()).isAfter(day)) return null
        if (!goodWeeks(h, day)) return null
        val w = h.window
        if (w != null && h.goal == Goal.Sleep && w.at.hour * 60 + w.at.minute >= EARLIER) {
            val at = w.at.minusMinutes(EARLIER)
            return Suggestion(h.id, "${h.name} at %02d:%02d, 15 minutes earlier".format(at.hour, at.minute), h.copy(window = w.copy(at = at).fitted()))
        }
        raise(h.name)?.let { return Suggestion(h.id, it, h.copy(name = it)) }
        val sc = h.schedule
        if (sc is Schedule.TimesPerWeek) {
            val more = if (sc.times >= 6) Schedule.Daily else Schedule.TimesPerWeek(sc.times + 1)
            val said = if (more == Schedule.Daily) "every day" else "${sc.times + 1} times a week"
            return Suggestion(h.id, "${h.name} $said", h.copy(schedule = more))
        }
        return Suggestion(h.id, "A harder ${h.name.lowercase()}: you say how", null)
    }

    /** The first suggestion for any habit on [day]. */
    fun first(s: GameState, day: LocalDate): Suggestion? = s.habits.firstNotNullOfOrNull { suggest(it, day) }

    /**
     * The first number in [text] raised a step: 1 to 5, then up by half again in fives. "1 page"
     * becomes "5 pages". Null when there is no number.
     */
    fun raise(text: String): String? {
        val m = Regex("""(\d+)(\s*)(\p{L}*)""").find(text) ?: return null
        val n = m.groupValues[1].toIntOrNull() ?: return null
        val up = if (n < 5) 5 else n + maxOf(5, (n / 2 + 4) / 5 * 5)
        val word = m.groupValues[3]
        val plural = if (n == 1 && word.isNotEmpty() && !word.endsWith("s")) word + "s" else word
        return text.replaceRange(m.range, "$up${m.groupValues[2]}$plural")
    }

    /** The owner took [next], a harder version of habit [id]: embers, and its goal building may go a level higher. */
    fun accept(s: GameState, id: String, day: LocalDate, next: Habit): GameState {
        val old = s.habits.firstOrNull { it.id == id } ?: return s
        val grown = next.copy(id = id, doneOn = old.doneOn, grown = old.grown + 1, askedOn = day, name = next.name.trim(), window = next.window?.fitted())
        var after = s.copy(habits = s.habits.map { if (it.id == id) grown else it }, store = s.store + Stock(embers = EMBERS))
        val g = grown.goal
        if (g != null) {
            val d = after.goals[g] ?: GoalDays()
            after = after.copy(goals = after.goals + (g to d.copy(raised = d.raised + 1)))
        }
        return Goals.settle(s, after)
    }

    /** The owner said no. Nothing changes but the date, so the next suggestion waits three weeks. */
    fun decline(s: GameState, id: String, day: LocalDate): GameState =
        s.copy(habits = s.habits.map { if (it.id == id) it.copy(askedOn = day) else it })
}
