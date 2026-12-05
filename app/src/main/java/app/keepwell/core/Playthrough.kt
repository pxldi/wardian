package app.keepwell.core

import java.time.LocalDate
import java.time.LocalTime

/**
 * A plain player who keeps four habits and holds one 25-minute session a day, builds whatever it
 * can afford, fills its camps and, once they are full, attacks the next target from the west.
 * Every troop it sends in is spent. The tests use it to
 * prove the campaign can be won; debug builds use it to start at a later Hearth level.
 */
object Playthrough {
    val Habits = listOf(
        Habit("food", "Cook", yields = Res.Food),
        Habit("timber", "Walk", yields = Res.Timber),
        Habit("stone", "Stretch", yields = Res.Timber),
        Habit("lore", "Read", yields = Res.Food),
    )

    /**
     * The same player with a routine: a timed wake-up habit for sleep and waking, kept at 8:00 every
     * day, whose embers raise the bell tower, and reading set to the study goal. It takes every
     * harder version the game suggests that it can name.
     */
    fun routineStart(): GameState {
        var s = start()
        s = Actions.saveHabit(s, s.habits.first { it.id == "lore" }.copy(name = "Read 1 page", goal = Goal.Study))
        return Actions.saveHabit(s, Habit("wake", "Get up", window = Window(LocalTime.of(8, 0)), goal = Goal.Sleep, yields = Res.Food))
    }

    private val Order = listOf(
        Kind.Barracks, Kind.Camp, Kind.House, Kind.Farm, Kind.Lumber, Kind.Tower,
        Kind.Mortar, Kind.Forge, Kind.Watermill,
    )

    /** One day of play. Returns the new state and a line for each battle. */
    fun day(start: GameState, day: LocalDate, log: MutableList<String>? = null): GameState {
        // The player is around from 8:00 to 22:00 and puts a builder back to work whenever one is
        // free. Overnight the builders carry on. The focus session does not speed them up here.
        val wake = day.toEpochDay() * DAY + 8 * HOUR
        val sleep = wake + 14 * HOUR
        var s = Actions.advance(start, wake)
        for (h in s.habits) s = Actions.checkHabit(s, h.id, day, h.window?.at, wake)
        s = tend(s, day, wake)
        s = Actions.finishFocus(s, FocusResult(25, 25), day)
        var t = wake
        while (true) {
            s = spend(s, t)
            val next = s.sites.minOfOrNull { it.left } ?: break
            if (t + next > sleep) break
            t += next
            s = Actions.advance(s, t)
        }
        val target = goal(s, day)
        // The army is trained to fit the place it goes to next, as the scouts advise.
        s = fill(s, reserve(s), target)
        // One attack a day, and only with full camps: a half army is spent for nothing. The places
        // of the campaign also wait until every camp the Hearth allows stands at its best level.
        val full = Village.used(s) >= Village.space(s) && (target == null || target.repeatable || Village.space(s) >= fullRoom(target.age))
        if (target != null && full) {
            val ready = Troop.entries.associateWith { Village.ready(s, it) }.filterValues { it > 0 }
            val r = attackWest(target, ready, s.troopLevels, seed = day.toEpochDay())
            log?.add("$day ${target.id}: ${r.stars} stars, ${(r.destroyed * 100).toInt()}% with $ready at ${s.troopLevels}")
            s = Actions.settleRaid(s, target.id, r)
        }
        val b = Campaign.defence(s, seed = day.toEpochDay())
        b.run()
        s = Actions.settleDefence(s, day, b.holding)
        // Raiders at an outpost are met with whatever stayed in camp; a lost fight costs nothing.
        Outposts.underAttack(s, day)?.let { t ->
            val r = Outposts.battle(s, t, seed = day.toEpochDay()).run()
            s = Outposts.settle(s, day, r.destroyed < 1f && !r.mainDown, standing = 1f - r.destroyed)
        }
        return s
    }

    /** Takes harder versions, and raises the goal buildings a timed habit serves with the embers the next Hearth level can spare. */
    private fun tend(start: GameState, day: LocalDate, now: Long): GameState {
        var s = start
        Growth.first(s, day)?.let { g -> s = if (g.next != null) Growth.accept(s, g.habitId, day, g.next) else Growth.decline(s, g.habitId, day) }
        // Only the embers the next Hearth level does not need, as a player saving for it would.
        val hall = s.buildings.first { it.kind == Kind.Hall }
        val keep = hall.kind.levels.getOrNull(hall.level)?.cost?.embers ?: 0
        for (g in Goal.entries) {
            if (!Goals.timed(s, g)) continue
            val b = Goals.building(s, g) ?: continue
            val cost = b.kind.levels.getOrNull(b.level)?.cost?.embers ?: continue
            if (s.store.embers - cost < keep) continue
            Actions.upgrade(s, b.id, now)?.let { s = it }
        }
        return s
    }

    /**
     * The place to attack next: the bandit camp while iron is short for the next Hearth level, for
     * the forge research the next place needs or for a camp upgrade, otherwise the next place of
     * the campaign whose gate ([Gates]) is open on [day].
     */
    private fun goal(s: GameState, day: LocalDate): Target? {
        val next = Campaign.TARGETS.firstOrNull {
            Campaign.open(s, it) && !Campaign.taken(s, it) && !it.repeatable && it.age <= Village.hearth(s) && Gates.blocked(s, it, day) == null
        }
        val hall = s.buildings.first { it.kind == Kind.Hall }
        val hallIron = hall.kind.levels.getOrNull(hall.level)?.takeUnless { holdsHall(s) }?.cost?.iron ?: 0
        val key = next?.mix?.maxByOrNull { it.value }?.key
        val researchIron = key?.let { t ->
            val level = Village.troopLevel(s, t)
            if (Village.researchGate(s, t, level) == null) Village.RESEARCH[level - 1].iron else 0
        } ?: 0
        val campIron = if (next != null && Village.space(s) < fullRoom(next.age)) Kind.Camp.levels.maxOf { it.cost.iron } else 0
        // The raid camp of the campaign the next place is on: the imp camp, then the bog camp.
        val camp = Campaign.of(next?.campaign ?: 1).firstOrNull { it.repeatable }
            ?.takeIf { Campaign.open(s, it) && s.store.iron < maxOf(hallIron, researchIron, campIron) }
        // With every place taken, the latest raid camp is where iron comes from until the next drop.
        if (Campaign.TARGETS.all { it.repeatable || it.id in s.taken }) return Campaign.TARGETS.lastOrNull { it.repeatable && Campaign.open(s, it) }
        return camp ?: next
    }

    /**
     * The plain player finishes each campaign before raising the Hearth again: Varn before Flame,
     * the Mire Mother's nest before Blaze. A Hearth level costs as much as an army, and spending it
     * before the campaign's end pushes that end back by weeks.
     */
    private fun holdsHall(s: GameState): Boolean = when (Village.hearth(s)) {
        3 -> "varn" !in s.taken
        4 -> "nest" !in s.taken
        else -> false
    }

    /** The camp space at Hearth [level] once every camp it allows stands at its best level. */
    fun fullRoom(level: Int): Int {
        val i = (level - 1).coerceIn(0, Kind.Camp.counts.lastIndex)
        return Village.BASE_SPACE + Kind.Camp.counts[i] * Kind.Camp.levels[Kind.Camp.maxLevel[i] - 1].space
    }

    /** Builds and upgrades until nothing more is affordable, the hall first. */
    fun spend(start: GameState, now: Long): GameState {
        var s = start
        var changed = true
        while (changed) {
            changed = false
            val hall = s.buildings.first { it.kind == Kind.Hall }
            val up = if (holdsHall(s)) null else Actions.upgrade(s, hall.id, now)
            if (up != null) { s = up; changed = true; continue }
            // Saving for the next Hearth level comes first once the days allow it. Only what is left
            // over the Hearth's cost is spent meanwhile, as a player keeps building with the surplus.
            val nextHall = hall.kind.levels.getOrNull(hall.level)?.takeUnless { holdsHall(s) }
            val saving = nextHall != null && s.activeDays.size >= nextHall.activeDays
            fun spare(next: GameState?) = next?.takeIf { !saving || it.store.covers(nextHall!!.cost) }
            for (k in Order) {
                val spot = Village.freeSpot(s, k) ?: continue
                val built = Actions.build(s, k, spot.first, spot.second, now)
                    ?.let { if (k == Kind.Barracks && Village.count(s, k) == 0) it else spare(it) }
                if (built != null) { s = built; changed = true; break }
            }
            if (changed) continue
            // Outposts, the richest tribute first.
            for (t in Campaign.TARGETS.filter { Outposts.blocked(s, it) == null }.sortedByDescending { it.tribute.parts.sumOf { p -> p.second } }) {
                spare(Outposts.build(s, t.id))?.let { s = it; changed = true }
                if (changed) break
            }
            if (changed) continue
            // Research the troops the next place needs most first.
            val goal = Campaign.TARGETS.firstOrNull { Campaign.open(s, it) && !Campaign.taken(s, it) && !it.repeatable }
            for (t in Troop.entries.sortedByDescending { goal?.mix?.get(it) ?: 0 }) spare(Actions.research(s, t))?.let { s = it; changed = true }
            if (changed) continue
            // Camps first: the later places need every place in them. A camp that could go up but
            // is short of something is saved for.
            for (b in s.buildings.sortedWith(compareBy({ it.kind != Kind.Camp }, { it.level }))) {
                val next = spare(Actions.upgrade(s, b.id, now))
                if (next != null) { s = next; changed = true; break }
                if (b.kind == Kind.Camp && Village.blockedUpgrade(s, b) == null) break
            }
        }
        return s
    }

    /** The food the next hall level needs, once the days allow it, so training does not eat it. */
    private fun reserve(s: GameState): Int {
        val hall = s.buildings.first { it.kind == Kind.Hall }
        val next = hall.kind.levels.getOrNull(hall.level)?.takeUnless { holdsHall(s) } ?: return 0
        return if (s.activeDays.size >= next.activeDays) next.cost.food else 0
    }

    /**
     * Trains until the camps are full, keeping [keepFood] in store, towards the army that fits
     * [target] ([Campaign.fitArmy]). A troop it cannot train yet is made up with clay brutes.
     */
    fun fill(start: GameState, keepFood: Int = 0, target: Target? = null): GameState {
        var s = start
        while (true) {
            val goal = target?.let { Campaign.fitArmy(it, Village.space(s)) } ?: mapOf(Troop.Warden to Village.space(s))
            val want = goal.entries.sortedByDescending { it.key.ordinal }.firstOrNull { (t, n) -> (s.army[t] ?: 0) < n && Actions.blockedTrain(s, t) == null }?.key ?: Troop.Warden
            val next = Actions.train(s, want) ?: Actions.train(s, Troop.Warden) ?: return s
            if (next.store.food < keepFood) return s
            s = next
        }
    }

    /** Deploys the whole army on the west side at once. */
    fun attackWest(t: Target, army: Map<Troop, Int>, levels: Map<Troop, Int>, seed: Long): BattleResult {
        val b = Battle(t.sites, t.posts, army, levels, seed = seed, field = Campaign.FIELD)
        var i = 0
        for ((troop, n) in army) repeat(n) {
            b.deploy(troop, -1f, 8f + ((i % 7) - 3) * 0.8f)
            i++
        }
        return b.run()
    }

    fun start(): GameState = Start.village().copy(habits = Habits)

    /**
     * The meaningful things that happened between [before] and [after]: a building or upgrade
     * finished, a troop or research level gained, a troop unlocked, a place taken, a Hearth level.
     * The pacing test wants one of these every day or two, the way Clash of Clans always has a
     * timer about to finish.
     */
    fun events(before: GameState, after: GameState): List<String> {
        val out = mutableListOf<String>()
        val had = before.buildings.associate { it.id to it.level }
        for (b in after.buildings) {
            val was = had[b.id]
            if (b.kind == Kind.Hall) continue
            if (was == null) out += "built ${b.kind.label.lowercase()}"
            else if (b.level > was) out += "${b.kind.label.lowercase()} to level ${b.level}"
        }
        if (Village.hearth(after) > Village.hearth(before)) out += "Hearth ${Village.hearth(after)}"
        fun open(s: GameState, t: Troop) = Village.level(s, Kind.Barracks) >= t.barracks && Village.hearth(s) >= t.hearth
        for (t in Troop.entries) {
            if (open(after, t) && !open(before, t)) out += "unlocked ${t.plural}"
            if (Village.troopLevel(after, t) > Village.troopLevel(before, t)) out += "${t.plural} to level ${Village.troopLevel(after, t)}"
        }
        for (id in after.taken - before.taken) out += "took $id"
        for (id in after.outposts - before.outposts) out += "outpost at $id"
        return out
    }

    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    /** The village of this player on the first day its Hearth reaches [age]. */
    fun villageAt(age: Int, from: LocalDate = LocalDate.of(2026, 1, 1)): GameState {
        var s = start()
        var d = from
        while (Village.hearth(s) < age) {
            s = day(s, d)
            d = d.plusDays(1)
            check(d.isBefore(from.plusDays(400))) { "never reached Hearth $age" }
        }
        return s
    }
}
