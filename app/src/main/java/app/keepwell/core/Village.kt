package app.keepwell.core

import kotlinx.serialization.Serializable

/**
 * A resource. Four, as in Clash of Clans: timber builds (its gold), food feeds the army and the
 * forge (its elixir), iron only comes from war (its dark elixir), and embers come from focus, task
 * steps and timed habits (its gems). Habits pay food or timber. The names are part of the save format.
 * Save version 5 and older had eight: also stone, lore, relics, and work where embers are now ([Save.RESOURCES]).
 */
@Serializable
enum class Res(val label: String) {
    Food("food"), Timber("timber"), Iron("iron"), Embers("embers");

    companion object {
        /** What a habit can yield. */
        val FromHabits = listOf(Food, Timber)
    }
}

/** An amount of every resource. Used for the store, for costs and for spoils. */
@Serializable
data class Stock(
    val food: Int = 0,
    val timber: Int = 0,
    val iron: Int = 0,
    val embers: Int = 0,
) {
    operator fun get(r: Res): Int = when (r) {
        Res.Food -> food
        Res.Timber -> timber
        Res.Iron -> iron
        Res.Embers -> embers
    }

    operator fun plus(o: Stock) = Stock(food + o.food, timber + o.timber, iron + o.iron, embers + o.embers)
    operator fun minus(o: Stock) = Stock(food - o.food, timber - o.timber, iron - o.iron, embers - o.embers)

    /** [n] times this amount. */
    operator fun times(n: Int) = Stock(food * n, timber * n, iron * n, embers * n)

    /** Every amount scaled and rounded down. */
    fun share(f: Float) = Stock((food * f).toInt(), (timber * f).toInt(), (iron * f).toInt(), (embers * f).toInt())

    fun covers(cost: Stock): Boolean = Res.entries.all { this[it] >= cost[it] }

    /** The resources in this amount that are not zero, in display order. */
    val parts: List<Pair<Res, Int>> get() = Res.entries.map { it to this[it] }.filter { it.second != 0 }

    val isEmpty: Boolean get() = parts.isEmpty()

    companion object {
        fun of(r: Res, n: Int) = when (r) {
            Res.Food -> Stock(food = n)
            Res.Timber -> Stock(timber = n)
            Res.Iron -> Stock(iron = n)
            Res.Embers -> Stock(embers = n)
        }
    }
}

/** "40 timber, 20 food". */
fun Stock.describe(): String = parts.joinToString(", ") { (r, n) -> "$n ${r.label}" }

/** One level of a building: what it costs to reach and what it gives. */
data class Level(
    val cost: Stock,
    val hp: Int,
    /** What a production building yields on each active day. */
    val yields: Stock = Stock(),
    /** Army space an army camp adds. */
    val space: Int = 0,
    /** A tower's shot. */
    val damage: Int = 0,
    /** A mortar's shot lands on every raider on foot within this many tiles of where it falls. */
    val splash: Float = 0f,
    /** Active days needed before the hall can reach this level. */
    val activeDays: Int = 0,
    /** How long the builders take, in minutes of real time. Focus makes them faster. */
    val minutes: Int = 0,
)

/**
 * A kind of building. [size] is its square footprint in tiles. [counts] and [maxLevel] are per Hearth
 * level (index 0 is level 1). The serial names are part of the save format.
 */
@Serializable
enum class Kind(
    val label: String,
    val size: Int,
    val counts: List<Int>,
    val maxLevel: List<Int>,
    val levels: List<Level>,
    val blurb: String,
) {
    Hall(
        "Hearth", 3, listOf(1, 1, 1, 1, 1), listOf(1, 2, 3, 4, 5),
        listOf(
            Level(Stock(), 500),
            Level(Stock(food = 105, timber = 170, embers = 25), 700, activeDays = 6, minutes = 240),
            Level(Stock(food = 190, timber = 240, embers = 30), 900, activeDays = 18, minutes = 480),
            Level(Stock(food = 320, timber = 340, iron = 25, embers = 45), 1100, activeDays = 45, minutes = 720),
            // Blaze, the second content drop (docs/CONTENT.md).
            Level(Stock(food = 460, timber = 520, iron = 65, embers = 60), 1300, activeDays = 72, minutes = 960),
        ),
        "The heart of the village. Each level of the hearth opens more buildings and higher levels.",
    ),
    House(
        "House", 2, listOf(1, 2, 3, 4, 4), listOf(1, 2, 3, 4, 4),
        listOf(
            Level(Stock(timber = 40, embers = 10), 120, minutes = 10),
            Level(Stock(food = 40, timber = 120, embers = 15), 160, minutes = 60),
            Level(Stock(food = 100, timber = 240, iron = 5, embers = 25), 200, minutes = 180),
            Level(Stock(food = 180, timber = 360, iron = 5, embers = 35), 240, minutes = 300),
        ),
        "Home to a builder: each house gives the village one more. Each level up makes every builder a little faster.",
    ),
    Camp(
        "Army camp", 3, listOf(1, 2, 3, 4, 4), listOf(1, 2, 3, 3, 3),
        listOf(
            Level(Stock(timber = 60, embers = 10), 160, space = 6, minutes = 10),
            Level(Stock(food = 50, timber = 130, embers = 15), 220, space = 8, minutes = 60),
            Level(Stock(food = 150, timber = 350, iron = 5, embers = 35), 280, space = 10, minutes = 180),
        ),
        "Holds the army. Troops you train wait here until you send them out.",
    ),
    Farm(
        "Farm", 2, listOf(2, 3, 4, 4, 4), listOf(1, 2, 3, 3, 4),
        listOf(
            Level(Stock(timber = 30, embers = 10), 100, yields = Stock(food = 12), minutes = 5),
            Level(Stock(timber = 100, embers = 15), 130, yields = Stock(food = 20), minutes = 45),
            Level(Stock(food = 20, timber = 200, embers = 25), 160, yields = Stock(food = 30), minutes = 150),
            Level(Stock(food = 40, timber = 340, iron = 20, embers = 35), 190, yields = Stock(food = 42), minutes = 480),
        ),
        "Yields food on every day you show up. Food feeds the army and pays for the hearth and the forge.",
    ),
    Lumber(
        "Lumber camp", 2, listOf(2, 3, 5, 5, 5), listOf(1, 2, 3, 3, 4),
        listOf(
            Level(Stock(food = 20, timber = 20, embers = 10), 100, yields = Stock(timber = 18), minutes = 5),
            Level(Stock(food = 40, timber = 80, embers = 15), 130, yields = Stock(timber = 30), minutes = 45),
            Level(Stock(food = 100, timber = 160, embers = 25), 160, yields = Stock(timber = 45), minutes = 150),
            Level(Stock(food = 160, timber = 260, iron = 20, embers = 35), 190, yields = Stock(timber = 62), minutes = 480),
        ),
        "Yields timber on every day you show up. Timber builds everything.",
    ),
    Barracks(
        "Workshop", 2, listOf(1, 1, 1, 1, 1), listOf(1, 2, 2, 2, 2),
        listOf(
            Level(Stock(timber = 60, embers = 10), 150, minutes = 10),
            Level(Stock(timber = 200, iron = 10, embers = 20), 200, minutes = 90),
        ),
        "Wakes clay brutes and wicker archers. Level 2 wakes moss colossi.",
    ),
    Tower(
        "Tower", 1, listOf(1, 2, 4, 5, 6), listOf(1, 2, 3, 4, 4),
        listOf(
            Level(Stock(timber = 80, embers = 10), 150, damage = 10, minutes = 15),
            Level(Stock(timber = 130, iron = 5, embers = 15), 200, damage = 14, minutes = 60),
            Level(Stock(timber = 160, iron = 20, embers = 25), 260, damage = 18, minutes = 180),
            Level(Stock(food = 40, timber = 260, iron = 15, embers = 35), 320, damage = 22, minutes = 300),
        ),
        "Shoots raiders when you defend.",
    ),
    Mortar(
        "Ember mortar", 2, listOf(0, 0, 0, 0, 1), listOf(0, 0, 0, 0, 1),
        listOf(Level(Stock(food = 60, timber = 300, iron = 30, embers = 40), 400, damage = 26, splash = 1.2f, minutes = 720)),
        "Lobs embers far over the walls. Each one burns every raider on foot where it lands, but it cannot hit close by.",
    ),
    Forge(
        "Forge", 2, listOf(0, 1, 1, 1, 1), listOf(0, 1, 2, 2, 2),
        listOf(
            Level(Stock(timber = 200, iron = 10, embers = 20), 180, minutes = 90),
            Level(Stock(timber = 200, iron = 30, embers = 30), 220, minutes = 180),
        ),
        "Turns iron into better troops.",
    ),
    Watermill(
        "Watermill", 2, listOf(0, 1, 1, 1, 1), listOf(0, 1, 1, 1, 1),
        listOf(Level(Stock(timber = 180, iron = 25, embers = 20), 160, minutes = 120)),
        "Farms yield half again as much food.",
    ),

    // Goal buildings come with a habit's goal, not from the build list ([Goals]). Their cost is in
    // embers and is only paid when a timed habit serves the goal; otherwise they level by days kept.
    BellTower(
        "Bell tower", 2, listOf(1, 1, 1, 1, 1), listOf(3, 3, 3, 3, 3),
        listOf(Level(Stock(), 160), Level(Stock(embers = 36), 200), Level(Stock(embers = 90), 240)),
        "Rings when you keep a sleep and waking habit. Builders work faster for an hour after it rings.",
    ),
    TrainingYard(
        "Training yard", 2, listOf(1, 1, 1, 1, 1), listOf(3, 3, 3, 3, 3),
        listOf(Level(Stock(), 150), Level(Stock(embers = 36), 190), Level(Stock(embers = 90), 230)),
        "Where exercise shows. Your troops have more health.",
    ),
    Scriptorium(
        "Scriptorium", 2, listOf(1, 1, 1, 1, 1), listOf(3, 3, 3, 3, 3),
        listOf(
            Level(Stock(), 140, yields = Stock(food = 4)),
            Level(Stock(embers = 36), 170, yields = Stock(food = 7)),
            Level(Stock(embers = 90), 200, yields = Stock(food = 10)),
        ),
        "Where study and reading show. Its scholars keep a garden that yields food on every day you show up.",
    ),
    StandingStone(
        "Standing stone", 1, listOf(1, 1, 1, 1, 1), listOf(3, 3, 3, 3, 3),
        listOf(Level(Stock(), 200), Level(Stock(embers = 36), 260), Level(Stock(embers = 90), 320)),
        "Stands for any other goal. Everything the village yields grows a little.",
    ),
}

/**
 * Building work in progress. A new building stands as a site at [x], [z] and does nothing until it
 * is done; an upgrade ([upgrade] true, [id] the building's) leaves the building working at its old
 * level. [left] is build time still to go, in milliseconds.
 */
@Serializable
data class Construction(
    val id: Int,
    val kind: Kind,
    val level: Int,
    val x: Int,
    val z: Int,
    val left: Long,
    val upgrade: Boolean = false,
    /** Build time in milliseconds when it differs from the level's, as for the tour's quick first build. */
    val length: Long? = null,
) {
    val total: Long get() = length ?: (kind.levels[level - 1].minutes * 60_000L)
    val progress: Float get() = if (total <= 0L) 1f else (1f - left.toFloat() / total).coerceIn(0f, 1f)
}

/** A placed building. [x] and [z] are its corner tile; it covers [Kind.size] tiles each way. */
@Serializable
data class Building(val id: Int, val kind: Kind, val level: Int, val x: Int, val z: Int) {
    val cx: Float get() = x + kind.size / 2f
    val cz: Float get() = z + kind.size / 2f
    val spec: Level get() = kind.levels[level - 1]
}

/** One tile of wall. A wall joins its neighbours into a line; [level] is its material. */
@Serializable
data class Wall(val x: Int, val z: Int, val level: Int = 1)

/** What one level of wall is called, costs per tile and how much it takes to break. */
data class WallLevel(val label: String, val cost: Stock, val hp: Int)

/**
 * Walls as in Clash of Clans: laid a tile at a time in lines, built at once without builders, and
 * upgraded tile by tile or a whole row at a time. Raiders walk round them or break through.
 */
object Walls {
    val LEVELS = listOf(
        WallLevel("Timber palisade", Stock(timber = 6), 260),
        WallLevel("Stone wall", Stock(timber = 12), 520),
        WallLevel("Dressed stone wall", Stock(timber = 20, iron = 1), 900),
        WallLevel("Marble wall", Stock(timber = 30, iron = 2), 1300),
    )

    /** How many tiles of wall each Hearth level allows. */
    val COUNTS = listOf(16, 36, 60, 80, 100)

    /** The best wall level each Hearth level allows. */
    val MAX_LEVEL = listOf(1, 2, 3, 4, 4)

    fun max(s: GameState) = COUNTS[(Village.hearth(s) - 1).coerceIn(0, COUNTS.lastIndex)]

    fun maxLevel(s: GameState) = MAX_LEVEL[(Village.hearth(s) - 1).coerceIn(0, MAX_LEVEL.lastIndex)]

    fun at(s: GameState, x: Int, z: Int): Wall? = s.walls.firstOrNull { it.x == x && it.z == z }

    /** The tiles from [a] to [b] in a straight line along whichever axis they are further apart on. */
    fun line(a: Pair<Int, Int>, b: Pair<Int, Int>): List<Pair<Int, Int>> {
        val (ax, az) = a
        val (bx, bz) = b
        return if (kotlin.math.abs(bx - ax) >= kotlin.math.abs(bz - az)) {
            (if (ax <= bx) ax..bx else ax downTo bx).map { it to az }
        } else {
            (if (az <= bz) az..bz else az downTo bz).map { ax to it }
        }
    }

    /** True when a wall could stand on ([x], [z]): on open ground and clear of everything. */
    fun free(s: GameState, x: Int, z: Int): Boolean = Village.fits(s, 1, x, z)

    /** What new wall on [tiles] costs: every tile not yet walled, at level 1. */
    fun cost(s: GameState, tiles: List<Pair<Int, Int>>): Stock {
        var total = Stock()
        repeat(tiles.count { (x, z) -> at(s, x, z) == null }) { total += LEVELS[0].cost }
        return total
    }

    /** Why wall cannot go on [tiles], or null when it can. Tiles that already have wall are skipped. */
    fun blockedLine(s: GameState, tiles: List<Pair<Int, Int>>): String? {
        val new = tiles.filter { (x, z) -> at(s, x, z) == null }
        return when {
            new.isEmpty() -> "There is wall there already"
            new.any { (x, z) -> !free(s, x, z) } -> "Something is in the way"
            s.walls.size + new.size > max(s) -> {
                val left = max(s) - s.walls.size
                if (left <= 0) "You have all ${max(s)} tiles of wall this Hearth level allows" else "Only $left more tiles of wall at this Hearth level"
            }
            !s.store.covers(cost(s, tiles)) -> "Not enough for ${new.size} tiles"
            else -> null
        }
    }

    /**
     * The straight run of wall through ([x], [z]) at that tile's level, along x and along z. Upgrading
     * a row upgrades these.
     */
    fun row(s: GameState, x: Int, z: Int): List<Wall> {
        val w = at(s, x, z) ?: return emptyList()
        val run = mutableListOf(w)
        for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            var i = 1
            while (true) {
                val n = at(s, x + dx * i, z + dz * i) ?: break
                if (n.level != w.level) break
                run += n
                i++
            }
        }
        return run
    }

    /** Why [walls] cannot go up a level now, or null. Costs are checked apart. */
    fun blockedUpgrade(s: GameState, walls: List<Wall>): String? = when {
        walls.isEmpty() -> "No wall there"
        walls.any { it.level >= LEVELS.size } -> "Highest level"
        walls.any { it.level >= maxLevel(s) } -> "Upgrade the hearth first"
        else -> null
    }

    fun upgradeCost(walls: List<Wall>): Stock {
        var total = Stock()
        for (w in walls) if (w.level < LEVELS.size) total += LEVELS[w.level].cost
        return total
    }
}

/** A troop the workshop wakes. The serial names are part of the save format. */
@Serializable
enum class Troop(val label: String, val plural: String, val unit: UnitKind, val cost: Stock, val space: Int, val barracks: Int, val hearth: Int = 1) {
    Warden("clay brute", "clay brutes", UnitKind.Warden, Stock(food = 12), 1, 1),
    Archer("wicker archer", "wicker archers", UnitKind.Archer, Stock(food = 12, timber = 6), 1, 1),
    Rider("moss colossus", "moss colossi", UnitKind.Rider, Stock(food = 25, iron = 2), 2, 2),
    Wisp("lantern wisp", "lantern wisps", UnitKind.Wisp, Stock(food = 28), 2, 2, hearth = 4),
    Ram("stone ram", "stone rams", UnitKind.Ram, Stock(food = 30, timber = 20, iron = 2), 3, 2, hearth = 5),
}

/**
 * What fights, on either side. [range] is from the edge of the target; [speed] is tiles per second.
 * [prefersDefence] units go for towers first.
 */
enum class UnitKind(
    val label: String,
    val plural: String,
    val hp: Int,
    val damage: Int,
    val range: Float,
    val cooldown: Float,
    val speed: Float,
    val ranged: Boolean = false,
    val prefersDefence: Boolean = false,
    /** How far the body reaches from its centre; a blow lands from that far out. */
    val girth: Float = 0.25f,
    /** Foes within this many tiles stand in its fog, which slows them ([Battle.FOG_SLOW]). */
    val aura: Float = 0f,
    /** One of a kind, at the end of a campaign. */
    val boss: Boolean = false,
    /** How many foes one blow hits: the target and others standing close to it. */
    val cleave: Int = 1,
    /** Flies: walls do not stop it, and only ranged fighters and towers can hit it. */
    val flies: Boolean = false,
    /** Seconds a hit of its web slows the foe it lands on ([Battle.FOG_SLOW]). */
    val web: Float = 0f,
    /** Instead of fighting, it mends allies within [range] by this much on every beat of [cooldown]. */
    val heals: Int = 0,
    /** Every [Battle.BROOD_EVERY] seconds it calls up this many [Spiderling]s round it. */
    val brood: Int = 0,
    /** Goes for the nearest wall first and hits walls [Battle.RAM_WALL] times as hard. */
    val rams: Boolean = false,
) {
    Warden("Clay brute", "clay brutes", 120, 9, 0.6f, 1.0f, 1.3f),
    Archer("Wicker archer", "wicker archers", 64, 8, 3.8f, 1.1f, 1.3f, ranged = true),
    Rider("Moss colossus", "moss colossi", 300, 20, 0.7f, 1.2f, 2.6f, prefersDefence = true),
    Wolf("Fog wolf", "fog wolves", 60, 9, 0.5f, 0.8f, 2.2f),
    Bandit("Rot imp", "rot imps", 100, 12, 0.6f, 1.0f, 1.3f),
    Bowman("Bog slinger", "bog slingers", 56, 10, 3.6f, 1.2f, 1.2f, ranged = true),
    Guard("Mire troll", "mire trolls", 180, 14, 0.6f, 1.0f, 1.1f),
    // Knight's label was "Blight king" until the Blight King became the boss; enum names are kept.
    Knight("Blight champion", "blight champions", 320, 22, 0.7f, 1.2f, 1.5f, cleave = 3),
    BlightKing("the Blight King", "Blight Kings", 800, 36, 0.9f, 1.6f, 0.9f, girth = 0.55f, aura = 2.6f, boss = true, cleave = 4),
    Spider("Bog spider", "bog spiders", 90, 6, 2.2f, 1.4f, 1.8f, ranged = true, web = 3f),
    Bats("Bat swarm", "bat swarms", 70, 7, 0.4f, 0.7f, 2.4f, flies = true),
    Wisp("Lantern wisp", "lantern wisps", 110, 0, 1.6f, 1.0f, 1.4f, flies = true, heals = 10),
    Spiderling("Bog spiderling", "bog spiderlings", 40, 5, 0.4f, 0.8f, 2.0f, girth = 0.18f),
    MireMother("the Mire Mother", "Mire Mothers", 1100, 22, 2.4f, 1.5f, 0.7f, ranged = true, web = 3f, girth = 0.6f, boss = true, brood = 2),
    Ram("Stone ram", "stone rams", 480, 16, 0.6f, 1.5f, 1.1f, girth = 0.35f, rams = true),
}

/** The numbers for the village. Pure, so they can be tuned and tested without a device. */
object Village {
    /**
     * The village is a square of this many tiles. It is far bigger than the buildings need, so they
     * stand apart on open grass as in Clash of Clans. The blight fog covers the edge of it, and each
     * Hearth level pushes the fog back ([OPEN]). Save version 1 used 16 and versions 2 and 3 used 24.
     */
    const val SIZE = 32

    /** How many tiles across the fog leaves open at each Hearth level. Later levels add to the list, up to [SIZE]. */
    val OPEN = listOf(20, 22, 24, 24, 24)

    fun open(level: Int) = OPEN[(level - 1).coerceIn(0, OPEN.lastIndex)]

    /** The first open tile on each axis at [level]; the open square ends before [openEnd]. */
    fun openStart(level: Int) = (SIZE - open(level)) / 2

    fun openEnd(level: Int) = openStart(level) + open(level)

    /** True when a [size] square at ([x], [z]) lies wholly on open ground, out of the fog. */
    fun inOpen(s: GameState, size: Int, x: Int, z: Int): Boolean {
        val lo = openStart(hearth(s))
        val hi = openEnd(hearth(s))
        return x >= lo && z >= lo && x + size <= hi && z + size <= hi
    }

    /** Tiles of grass [freeSpot] tries to leave between a new building and its neighbours. */
    const val GAP = 1

    /** Army space before any camp: a few troops can stand round the Hearth. */
    const val BASE_SPACE = 4

    /** How much faster every builder works for each house level above the first, in percent. */
    const val HOUSE_SPEED = 5

    /** Hit points and damage for troop levels 1 to 3. */
    val LEVEL_MULT = listOf(1f, 1.3f, 1.6f, 1.9f)

    /** Hit points and damage for raiders by level. Level 4 raiders guard the Drowned Marsh. */
    val FOE_MULT = listOf(1f, 1.3f, 1.6f, 2.5f)

    /** Forge research: food and iron to reach troop levels 2, 3 and 4. */
    val RESEARCH = listOf(Stock(food = 40, iron = 20), Stock(food = 80, iron = 40), Stock(food = 130, iron = 50))

    /**
     * What stops research of troop [t] beyond level [now] other than its cost, or null. A level 2
     * forge teaches up to level 3; level 4 needs no new forge but opens at Flame, so the marsh has
     * a goal on the way.
     */
    fun researchGate(s: GameState, t: Troop, now: Int): String? {
        val forge = level(s, Kind.Forge)
        return when {
            now >= LEVEL_MULT.size -> "Highest level"
            hearth(s) < t.hearth -> "Opens at ${hearthTitle(t.hearth)}"
            forge < minOf(now, 2) -> if (forge == 0) "Build a forge first" else "Needs forge level ${minOf(now, 2)}"
            now >= 3 && hearth(s) < 4 -> "Level 4 opens at ${hearthTitle(4)}"
            else -> null
        }
    }

    /** One name per Hearth level. Each content drop adds a level and its name. */
    val HEARTH_NAMES = listOf("Spark", "Kindling", "Ember", "Flame", "Blaze", "Bonfire", "Beacon", "Pyre", "Furnace", "Hearthfire", "Sunfire", "Starfire")

    /** The Hearth's level, which sets what the village may build. */
    fun hearth(s: GameState): Int = s.buildings.firstOrNull { it.kind == Kind.Hall }?.level ?: 1

    fun hearthName(level: Int) = HEARTH_NAMES[(level - 1).coerceIn(0, HEARTH_NAMES.lastIndex)]

    /** "Hearth 3 · Ember". */
    fun hearthTitle(level: Int) = "Hearth $level · ${hearthName(level)}"

    /** Buildings of [k], sites of new ones included. */
    fun count(s: GameState, k: Kind) = s.buildings.count { it.kind == k } + s.sites.count { it.kind == k && !it.upgrade }

    /** Builders work this many times faster while a focus session runs. */
    const val FOCUS_BUILD_SPEED = 5

    /**
     * How many buildings can be under way at once: one for the Hearth and one per house. Houses past
     * what the Hearth level allows (old saves had up to six) give no builder.
     */
    fun builders(s: GameState): Int = 1 + minOf(s.buildings.count { it.kind == Kind.House }, maxCount(s, Kind.House))

    /**
     * How fast the builders work, in percent of real time before focus: each house level above the
     * first adds [HOUSE_SPEED], counting only the houses that give a builder.
     */
    fun buildPercent(s: GameState): Int = 100 + HOUSE_SPEED *
        s.buildings.filter { it.kind == Kind.House }.map { it.level - 1 }.sortedDescending().take(maxCount(s, Kind.House)).sum()

    fun buildersFree(s: GameState): Int = builders(s) - s.sites.size

    private fun busy(s: GameState) = if (buildersFree(s) <= 0) "All ${builders(s)} builders are busy" else null

    /** Tables per Hearth level end where a kind stops growing; later levels keep the last entry. */
    fun maxCount(s: GameState, k: Kind) = k.counts[(hearth(s) - 1).coerceIn(0, k.counts.lastIndex)]

    fun maxLevel(s: GameState, k: Kind) = k.maxLevel[(hearth(s) - 1).coerceIn(0, k.maxLevel.lastIndex)]

    fun level(s: GameState, k: Kind) = s.buildings.filter { it.kind == k }.maxOfOrNull { it.level } ?: 0

    fun space(s: GameState): Int = BASE_SPACE + s.buildings.filter { it.kind == Kind.Camp }.sumOf { it.spec.space }

    fun used(s: GameState): Int = Troop.entries.sumOf { (s.army[it] ?: 0) * it.space }

    fun ready(s: GameState, t: Troop): Int = s.army[t] ?: 0

    fun troopLevel(s: GameState, t: Troop): Int = s.troopLevels[t] ?: 1

    /** Why the next level of [k] cannot be built or reached, or null when it can. Costs are checked apart. */
    fun blockedBuild(s: GameState, k: Kind): String? = when {
        Goals.goalOf(k) != null -> "Comes with a goal: give a habit one in its editor"
        k.counts.all { it == 0 } -> "Not available"
        maxCount(s, k) == 0 -> "Opens at ${hearthTitle(k.counts.indexOfFirst { it > 0 } + 1)}"
        count(s, k) >= maxCount(s, k) -> {
            val next = k.counts.indexOfFirst { it > count(s, k) }
            if (next < 0) "You have all of them" else "More at ${hearthTitle(next + 1)}"
        }
        else -> busy(s)
    }

    fun blockedUpgrade(s: GameState, b: Building): String? {
        if (b.level >= b.kind.levels.size) return "Highest level"
        if (s.sites.any { it.upgrade && it.id == b.id }) return "Already being upgraded"
        if (b.kind == Kind.Hall) {
            val need = b.kind.levels[b.level].activeDays
            if (s.activeDays.size < need) return "Needs $need active days (you have ${s.activeDays.size})"
            Goals.blockedHearth(s, b.level + 1)?.let { return it }
            return busy(s)
        }
        Goals.goalOf(b.kind)?.let { return Goals.blockedUpgrade(s, b, it) }
        if (b.level >= maxLevel(s, b.kind)) return "Upgrade the hearth first"
        return busy(s)
    }

    /**
     * True when every tile of a [size] square at ([x], [z]) is on open ground and free, ignoring
     * [except]. Buildings that stood before the fog came keep standing; only new spots must be open.
     */
    fun fits(s: GameState, size: Int, x: Int, z: Int, except: Int? = null): Boolean {
        if (!inOpen(s, size, x, z)) return false
        fun clear(id: Int, bx: Int, bz: Int, bs: Int) = id == except || !(x < bx + bs && bx < x + size && z < bz + bs && bz < z + size)
        return s.buildings.all { clear(it.id, it.x, it.z, it.kind.size) } &&
            s.sites.filter { !it.upgrade }.all { clear(it.id, it.x, it.z, it.kind.size) } &&
            s.walls.none { it.x in x until x + size && it.z in z until z + size }
    }

    /** True when a [size] square at ([x], [z]) has [GAP] free tiles round it, the village edge aside. */
    fun roomy(s: GameState, size: Int, x: Int, z: Int): Boolean {
        fun apart(bx: Int, bz: Int, bs: Int) = !(x - GAP < bx + bs && bx < x + size + GAP && z - GAP < bz + bs && bz < z + size + GAP)
        return s.buildings.all { apart(it.x, it.z, it.kind.size) } && s.sites.filter { !it.upgrade }.all { apart(it.x, it.z, it.kind.size) }
    }

    /**
     * The free spot for a new [k] closest to the hall, or null when the village is full. A spot with
     * grass round it wins over a tighter one that is closer.
     */
    fun freeSpot(s: GameState, k: Kind): Pair<Int, Int>? {
        val c = (SIZE - k.size) / 2f
        val lo = openStart(hearth(s))
        val hi = openEnd(hearth(s)) - k.size
        val free = (lo..hi).flatMap { x -> (lo..hi).map { z -> x to z } }
            .filter { (x, z) -> fits(s, k.size, x, z) }
        fun near(p: Pair<Int, Int>) = (p.first - c) * (p.first - c) + (p.second - c) * (p.second - c) + p.first * 0.001f
        return free.filter { (x, z) -> roomy(s, k.size, x, z) }.minByOrNull(::near) ?: free.minByOrNull(::near)
    }

    /** What the village yields on one active day: buildings, the watermill's share, and tribute. */
    fun dailyYield(s: GameState): Stock {
        var total = Stock()
        for (b in s.buildings) total += b.spec.yields
        if (s.buildings.any { it.kind == Kind.Watermill }) {
            val food = s.buildings.filter { it.kind == Kind.Farm }.sumOf { it.spec.yields.food }
            total += Stock(food = food / 2)
        }
        for (id in s.taken) Campaign.target(id)?.let { total += it.tribute }
        total += Outposts.tribute(s)
        return total + total.share(Goals.boost(s))
    }
}
