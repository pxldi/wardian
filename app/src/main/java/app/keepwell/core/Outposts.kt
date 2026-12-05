@file:UseSerializers(DaySerializer::class)

package app.keepwell.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/** The last day raiders came for an outpost, and whether the owner drove them off. */
@Serializable
data class Retake(val day: LocalDate? = null, val held: Boolean = false)

/**
 * Outposts, from Drop 2 in docs/CONTENT.md. From Blaze on, a place that is yours and pays tribute
 * can be built up into an outpost, which pays its tribute twice. Every few days raiders try to take
 * one back. Like the raiders at the fog edge they take nothing: the owner may fight them for a
 * reward, and if nobody does they leave at midnight. An outpost is never lost.
 */
object Outposts {
    const val MODEL = "outpost"

    /** The Hearth level that opens outposts. */
    const val HEARTH = 5

    /** Raiders come for an outpost on every day whose number divides by this. Provisional. */
    const val EVERY = 3

    /** What building up [t] costs: more for a place further out. Provisional. */
    fun cost(t: Target) = Stock(timber = 180 + 90 * t.age, iron = 25 + 20 * t.age, embers = 20 + 5 * t.age)

    /** Why [t] cannot be built up now, or null. */
    fun blocked(s: GameState, t: Target): String? = when {
        t.id in s.outposts -> "Already an outpost"
        !Campaign.taken(s, t) -> "Take it first"
        t.tribute.isEmpty -> "It pays no tribute to build on"
        Village.hearth(s) < HEARTH -> "Outposts open at ${Village.hearthTitle(HEARTH)}"
        !s.store.covers(cost(t)) -> "Needs ${cost(t).describe()}"
        else -> null
    }

    /** Builds [id] up at once: an outpost needs no builders, as walls need none. */
    fun build(s: GameState, id: String): GameState? {
        val t = Campaign.target(id) ?: return null
        if (blocked(s, t) != null) return null
        return s.copy(store = s.store - cost(t), outposts = s.outposts + id)
    }

    /** The extra tribute the outposts pay each active day: each one's tribute once more. */
    fun tribute(s: GameState): Stock = s.outposts.mapNotNull { Campaign.target(it)?.tribute }.fold(Stock()) { a, b -> a + b }

    /**
     * The outpost raiders come for on [day], or null. They take the outposts in turn, one every
     * [EVERY] days, and are gone once driven off.
     */
    fun underAttack(s: GameState, day: LocalDate): Target? {
        val built = Campaign.TARGETS.filter { it.id in s.outposts }
        if (built.isEmpty() || Math.floorMod(day.toEpochDay(), EVERY.toLong()) != 0L) return null
        if (s.retake.day == day && s.retake.held) return null
        return built[Math.floorMod(day.toEpochDay() / EVERY, built.size.toLong()).toInt()]
    }

    /** The raiders for the outpost at [t]: two waves sized by how far out it lies. */
    fun waves(t: Target): List<Wave> {
        val level = t.age.coerceAtMost(3)
        fun n(c: Int, k: UnitKind) = List(c) { k }
        return when (t.age) {
            1 -> listOf(Wave(1f, n(4, UnitKind.Bandit) + n(2, UnitKind.Bowman)), Wave(16f, n(3, UnitKind.Wolf) + n(2, UnitKind.Bandit)))
            2 -> listOf(Wave(1f, n(4, UnitKind.Guard) + n(3, UnitKind.Bowman), level), Wave(16f, n(3, UnitKind.Bats) + n(3, UnitKind.Bandit), level))
            else -> listOf(
                Wave(1f, n(2, UnitKind.Knight) + n(4, UnitKind.Guard) + n(3, UnitKind.Bowman), level),
                Wave(16f, n(3, UnitKind.Spider) + n(2, UnitKind.Bats) + n(4, UnitKind.Wolf), level),
            )
        }
    }

    /** What holding the outpost pays, by the share of it left standing. Provisional. */
    fun reward(t: Target, standing: Float) =
        Stock(iron = maxOf(1, Math.round((4 + 3 * t.age) * standing.coerceIn(0f, 1f))), food = 30 * t.age)

    /** The fight: the outpost and the troops in camp, standing round it, against its raiders. */
    fun battle(s: GameState, t: Target, seed: Long): Battle {
        val c = Campaign.FIELD / 2f
        val fort = Site(MODEL, c, c, 3, 900 + 150 * t.age, main = true, damage = 14 + 4 * t.age, range = 5.5f, label = "Outpost")
        val units = Troop.entries.flatMap { tr -> List(Village.ready(s, tr)) { tr } }
        val posts = units.mapIndexed { i, tr ->
            val ring = 2.4f + (i / 12) * 0.8f
            val a = (i % 12) / 12f * 2 * Math.PI.toFloat() + (i / 12) * 0.26f
            Post(tr.unit, c + kotlin.math.cos(a) * ring, c + kotlin.math.sin(a) * ring, Village.troopLevel(s, tr), tr)
        }
        return Battle(listOf(fort), posts, waves = waves(t), seed = seed, field = Campaign.FIELD, toughness = Goals.toughness(s))
    }

    /** After the fight: held, the raiders are gone for today and pay by [standing]; lost, nothing changes. */
    fun settle(s: GameState, day: LocalDate, held: Boolean, standing: Float = 1f): GameState {
        val t = underAttack(s, day) ?: return s
        if (!held) return s
        return s.copy(retake = Retake(day, held = true), store = s.store + reward(t, standing))
    }
}
