@file:UseSerializers(DaySerializer::class)

package app.keepwell.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalTime

/** What the trader sold on [day]. Only the last day anyone traded is kept, so the save stays small. */
@Serializable
data class Trade(val day: LocalDate? = null, val offer: Boolean = false)

/**
 * The trader's offer. One a day, by date, so every owner sees the same rotation and a
 * test can name the day. Not saved by name: only whether today's was bought.
 */
enum class Offer(val label: String, val blurb: String, val cost: Stock) {
    Brute("A clay brute", "One clay brute, ready in camp", Stock(food = 4)),
    BuildersHour("A builder's hour", "The site nearest to done moves an hour on", Stock(food = 20, timber = 10)),
    Iron("A sack of iron", "5 iron", Stock(timber = 40)),
    Grain("A cart of grain", "20 food", Stock(timber = 30)),
}

/**
 * The trader's cart stands by the Hearth while a timed habit's window is open, and a little after so
 * a tick in the last minute still gets its trade. He has one offer a day. Keeping a timed habit in its
 * window pays [Rules.TIMED_EMBERS] embers on its own ([Actions.checkHabit]); the trader once sold
 * them, and save version 6 made the old work into embers too.
 */
object Trader {
    const val MODEL = "trader_cart"

    /** Minutes the cart stays after a window closes. */
    const val STAYS = 20

    private fun minute(t: LocalTime) = t.hour * 60 + t.minute

    /** True when the cart stands in the village at [at]. Counted in minutes of the day, so a late window does not wrap. */
    fun here(s: GameState, at: LocalTime): Boolean = s.habits.any { h ->
        val w = h.window ?: return@any false
        minute(at) in minute(w.opens)..minute(w.closes) + STAYS
    }

    /** What was sold on [day] so far. */
    fun sold(s: GameState, day: LocalDate): Trade = if (s.trade.day == day) s.trade else Trade(day)

    fun offer(day: LocalDate): Offer = Offer.entries[Math.floorMod(day.toEpochDay(), Offer.entries.size.toLong()).toInt()]

    /** Why today's offer cannot be bought now, or null. */
    fun blockedOffer(s: GameState, day: LocalDate, at: LocalTime): String? {
        val o = offer(day)
        return when {
            !here(s, at) -> "The trader has moved on. He comes with your timed habits."
            sold(s, day).offer -> "Sold. Another offer tomorrow."
            o == Offer.Brute && Village.used(s) + Troop.Warden.space > Village.space(s) -> "No room in camp"
            o == Offer.BuildersHour && s.sites.isEmpty() -> "Nothing is being built"
            !s.store.covers(o.cost) -> "Not enough for ${o.label.lowercase()}"
            else -> null
        }
    }

    /** Buys today's offer. [now] is epoch milliseconds, so a builder's hour counts from the builders' real progress. */
    fun buyOffer(s: GameState, day: LocalDate, at: LocalTime, now: Long): GameState? {
        if (blockedOffer(s, day, at) != null) return null
        val o = offer(day)
        val paid = s.copy(store = s.store - o.cost, trade = sold(s, day).copy(offer = true))
        return when (o) {
            Offer.Brute -> paid.copy(army = paid.army + (Troop.Warden to (paid.army[Troop.Warden] ?: 0) + 1))
            Offer.Iron -> paid.copy(store = paid.store + Stock(iron = 5))
            Offer.Grain -> paid.copy(store = paid.store + Stock(food = 20))
            Offer.BuildersHour -> Actions.hurry(Actions.advance(paid, now), HOUR)
        }
    }

    private const val HOUR = 3_600_000L

    /**
     * Where the cart stands while it is here: on the first free tile at a corner of the Hearth, front
     * corners first, off the paths so it does not block the way in.
     */
    fun prop(s: GameState, at: LocalTime): Prop? {
        if (!here(s, at)) return null
        val hall = s.buildings.firstOrNull { it.kind == Kind.Hall } ?: return null
        val paths = Paths.tiles(s)
        val n = hall.kind.size
        val spots = listOf(hall.x + n to hall.z + n, hall.x - 1 to hall.z + n, hall.x + n to hall.z - 1, hall.x - 1 to hall.z - 1) +
            (hall.x - 1..hall.x + n).flatMap { x -> listOf(x to hall.z + n + 1, x to hall.z - 2) }
        val (x, z) = spots.firstOrNull { (x, z) -> Village.fits(s, 1, x, z) && (x to z) !in paths } ?: return null
        return Prop(MODEL, x + 0.5f, z + 0.5f, turn = 30f)
    }
}

/**
 * Something the village shows that is not a building, such as the trader's cart. A renderer draws
 * [model] at ([x], [z]) turned [turn] degrees about the vertical. Props come from the state and the
 * time of day and are never saved.
 */
data class Prop(val model: String, val x: Float, val z: Float, val turn: Float = 0f)

object Props {
    fun of(s: GameState, day: LocalDate, at: LocalTime): List<Prop> =
        listOfNotNull(Trader.prop(s, at)) + Nudges.props(s, day) + NightWatch.props(s, day, at)

    /** Every model a prop can use, for the asset test. */
    fun models(): List<String> = listOf(Trader.MODEL, NightWatch.MODEL) + Nudges.models()
}
