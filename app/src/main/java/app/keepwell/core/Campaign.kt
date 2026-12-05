package app.keepwell.core

/**
 * A place on the campaign map. [spoils] is what a full win pays; a partial win pays its share.
 * Taking it (one star or more) adds [tribute] to every active day after. A [repeatable] target is
 * never taken and pays [again] on each later win.
 */
data class Target(
    val id: String,
    val name: String,
    val blurb: String,
    val age: Int,
    val after: String?,
    val sites: List<Site>,
    val posts: List<Post>,
    val spoils: Stock,
    /** Iron paid in full, on top of [spoils], the first time the place falls. Older versions paid a relic. */
    val prize: Int = 0,
    val tribute: Stock = Stock(),
    val repeatable: Boolean = false,
    val again: Stock = Stock(),
    /** Where it sits on the map, in 0..1 of the map's width and height. */
    val mapX: Float,
    val mapY: Float,
    /** What the scouts say about the defence: which troops fit the place. */
    val advice: String = "",
    /** The army that fits: each troop's share of the camp space, in percent. */
    val mix: Map<Troop, Int> = mapOf(Troop.Warden to 60, Troop.Archer to 40),
    /** Which campaign map it is on: 1 the Blight Lands, 2 the Drowned Marsh. */
    val campaign: Int = 1,
)

object Campaign {
    /**
     * The iron a place's prize is worth. Less than a stored relic converts to ([Save.RELIC_IRON]):
     * relics could not pay for research and iron can, so a full relic's worth sped the campaign up.
     */
    const val PRIZE = 10

    private fun hut(x: Float, z: Float) = Site("hut", x, z, 2, 150, label = "Hut")
    private fun tent(x: Float, z: Float) = Site("tent", x, z, 2, 110, label = "Tent")
    private fun palisade(x: Float, z: Float, dmg: Int = 10) = Site("watchtower", x, z, 1, 150, damage = dmg, range = 5f, label = "Watchtower")
    private fun store(x: Float, z: Float) = Site("storehouse", x, z, 2, 200, label = "Storehouse")
    private fun tower(x: Float, z: Float, dmg: Int = 15) = Site("stonetower", x, z, 1, 260, damage = dmg, range = 5.5f, label = "Stone tower")

    /**
     * A square ring of raider wall from tile [lo] to tile [hi] on both axes. Tiles that would touch
     * one of [sites] are left out, so the ring opens where a building stands in it.
     */
    private fun ring(lo: Int, hi: Int, sites: List<Site>): List<Site> =
        (lo..hi).flatMap { x -> (lo..hi).map { x to it } }
            .filter { (x, z) -> x == lo || x == hi || z == lo || z == hi }
            .filter { (x, z) ->
                sites.none { s -> x + 1 > s.x - s.size / 2f && x < s.x + s.size / 2f && z + 1 > s.z - s.size / 2f && z < s.z + s.size / 2f }
            }
            .map { (x, z) -> Site(Models.wall(0), x + 0.5f, z + 0.5f, 1, 300, label = "Wall", wall = true) }

    private fun walled(lo: Int, hi: Int, sites: List<Site>) = sites + ring(lo, hi, sites)
    private fun many(k: UnitKind, vararg at: Pair<Float, Float>) = at.map { Post(k, it.first, it.second) }

    /** Defenders fight at the target's level, and its buildings stand longer. */
    val TARGETS = (listOf(
        Target(
            "den", "Wolf den", "Fog wolves raid the fields at night. Drive them off.", 1, null,
            listOf(Site("den", 8f, 8f, 2, 220, main = true, label = "Den"), Site("rocks", 10.5f, 6.5f, 1, 60, label = "Rocks")),
            many(UnitKind.Wolf, 7f to 9.5f, 9.5f to 9f, 8.5f to 6.2f, 6.4f to 7.4f),
            Stock(food = 60, timber = 40),
            mapX = 0.2f, mapY = 0.72f,
            advice = "Wolves are quick but weak. Any troops will do.",
            mix = mapOf(Troop.Warden to 100),
        ),
        Target(
            "mill", "Old Mill outpost", "Rot imps hold the old mill on the river. Take it and it grinds for you.", 1, "den",
            listOf(
                Site("mill", 8f, 8f, 2, 300, main = true, label = "Mill"),
                hut(5.5f, 9.5f), hut(10.5f, 6f), palisade(10f, 10f),
            ),
            many(UnitKind.Bandit, 7f to 10f, 9.5f to 8.5f, 6.5f to 6.5f, 11.5f to 8f, 5f to 7.5f),
            Stock(food = 40, timber = 80, iron = 12),
            tribute = Stock(food = 20, timber = 15),
            mapX = 0.42f, mapY = 0.62f,
            advice = "Imps fight up close. Brutes hold them while archers shoot.",
        ),
        Target(
            "camp", "Imp camp", "The imps regroup here. Raid it as often as you like for iron.", 1, "mill",
            listOf(
                Site("bigtent", 8f, 8f, 2, 220, main = true, label = "Chief's tent"),
                tent(5.5f, 7f), tent(10.5f, 9.5f), tent(8f, 11f), palisade(6f, 10f),
            ),
            many(UnitKind.Bandit, 7f to 6f, 10f to 7f, 9.5f to 11.5f, 6f to 8.5f) + many(UnitKind.Bowman, 8.5f to 9.6f, 7f to 9.5f),
            Stock(food = 50, timber = 30, iron = 10),
            repeatable = true, again = Stock(food = 120, iron = 15),
            mapX = 0.38f, mapY = 0.36f,
            advice = "Slingers stand behind the imps. Archers outrange them.",
        ),
        Target(
            "ford", "Ford tower", "A stone tower guards the ford. Iron is hoarded in its chapel.", 2, "mill",
            listOf(
                Site("fordtower", 8f, 8f, 2, 450, main = true, damage = 24, range = 5.5f, label = "Ford tower"),
                hut(5f, 6f), hut(11f, 10f), tower(4.5f, 10.5f, 24), tower(4.5f, 4f, 24), store(10.5f, 5.5f),
            ),
            many(UnitKind.Guard, 7f to 10f, 10f to 8f, 6.5f to 7.5f, 9f to 6f, 5.5f to 8.5f) + many(UnitKind.Bowman, 8f to 10.5f, 10.5f to 7.5f, 6f to 5f),
            Stock(timber = 120, iron = 15), prize = PRIZE,
            tribute = Stock(food = 20, timber = 15),
            mapX = 0.62f, mapY = 0.78f,
            advice = "The ford tower hits hard. Moss colossi go for towers first.",
            mix = mapOf(Troop.Warden to 30, Troop.Archer to 20, Troop.Rider to 50),
        ),
        Target(
            "hill", "Hill fort", "The fort on the hill watches every road. It keeps an iron hoard in its vault.", 2, "ford",
            walled(
                5, 10,
                listOf(
                    Site("keep", 8f, 8f, 3, 600, main = true, label = "Keep"),
                    tower(5f, 5f), tower(11f, 11f), hut(11f, 5.5f), hut(5f, 10.5f), store(8f, 12f),
                ),
            ),
            many(UnitKind.Guard, 6f to 8f, 10f to 8f, 8f to 6f, 8f to 10.2f, 12f to 8f, 4.5f to 8f) +
                many(UnitKind.Bowman, 6.5f to 6.5f, 9.5f to 9.8f, 9.6f to 6.2f) + many(UnitKind.Bats, 7f to 9.5f, 9f to 7f),
            Stock(food = 60, iron = 30), prize = PRIZE,
            tribute = Stock(food = 25, timber = 10),
            mapX = 0.7f, mapY = 0.5f,
            advice = "Walls ring the fort and bats roost in it. Archers shoot over the walls and bring the bats down while brutes break through.",
            mix = mapOf(Troop.Warden to 40, Troop.Archer to 50, Troop.Rider to 10),
        ),
        Target(
            "abbey", "Abbey ruins", "Blight champions camp in the ruined abbey and guard its library.", 3, "hill",
            listOf(
                Site("chapel", 8f, 8f, 3, 550, main = true, label = "Chapel"),
                store(5f, 6f), store(11f, 10.5f), tower(11f, 5f), tower(5f, 11f), tower(4f, 8.5f),
            ),
            many(UnitKind.Knight, 6.5f to 9.5f, 9.8f to 6.4f, 10f to 9.5f, 5.5f to 7.5f, 6.5f to 11f) +
                many(UnitKind.Bowman, 7f to 6f, 9.5f to 11f, 6f to 8.2f, 7.5f to 10.5f) +
                many(UnitKind.Spider, 4.5f to 6.5f, 4.5f to 10f, 9f to 4.5f),
            Stock(food = 120, iron = 20), prize = PRIZE,
            tribute = Stock(food = 30),
            mapX = 0.56f, mapY = 0.22f,
            advice = "Champions hit hard up close and spiders web whoever comes near. Keep archers behind a line of brutes.",
            mix = mapOf(Troop.Warden to 40, Troop.Archer to 40, Troop.Rider to 20),
        ),
        Target(
            "varn", "City of Varn", "The old capital, where the Blight King holds court. Take it and every road pays you.", 3, "abbey",
            walled(
                1, 14,
                listOf(
                    Site("castle", 8f, 8f, 3, 900, main = true, label = "Castle"),
                    tower(4.5f, 4.5f), tower(11.5f, 4.5f), tower(4.5f, 11.5f), tower(11.5f, 11.5f),
                    hut(8f, 4.5f), hut(8f, 11.5f), store(4.5f, 8f), store(11.5f, 8f),
                ),
            ),
            many(UnitKind.BlightKing, 5.9f to 8f) +
                many(UnitKind.Knight, 10f to 6.5f, 10f to 9.5f) +
                many(UnitKind.Guard, 8f to 6f, 8f to 10f, 10f to 8f, 3f to 8f, 13f to 8f) +
                many(UnitKind.Bowman, 7f to 5.5f, 9f to 10.5f, 10.5f to 9f),
            Stock(food = 150, timber = 300, iron = 60), prize = PRIZE,
            tribute = Stock(food = 20, timber = 20, iron = 2),
            mapX = 0.84f, mapY = 0.2f,
            advice = "The Blight King's fog slows everyone near him. Archers can shoot him from outside it; colossi take the towers.",
            mix = mapOf(Troop.Warden to 20, Troop.Archer to 50, Troop.Rider to 30),
        ),
    ) + marsh().map { it.copy(campaign = 2) }).map { t ->
        t.copy(
            posts = t.posts.map { it.copy(level = t.age) },
            sites = t.sites.map { it.copy(hp = it.hp * (6 + 2 * t.age) / 5) },
        )
    }

    fun target(id: String) = TARGETS.firstOrNull { it.id == id }

    /** The campaigns by number, with their names. */
    val CAMPAIGNS = mapOf(1 to "The Blight Lands", 2 to "The Drowned Marsh")

    /** The places on campaign [n]'s map. */
    fun of(n: Int) = TARGETS.filter { it.campaign == n }

    /** A campaign opens once the first place on its map can be fought. */
    fun opened(s: GameState, n: Int) = of(n).firstOrNull()?.let { open(s, it) } ?: false

    /**
     * Campaign 2, the Drowned Marsh, opens at Hearth 4 once Varn has fallen. Seven places end in the
     * Mire Mother's nest; she calls up spiderlings while she lives.
     */
    private fun marsh(): List<Target> {
        val wisp = Troop.Wisp
        return listOf(
            Target(
                "reeds", "Reed village", "Imps took the reed cutters' village at the edge of the marsh.", 4, "varn",
                listOf(
                    Site("mill", 8f, 8f, 2, 320, main = true, label = "Reed mill"),
                    hut(5.5f, 6f), hut(10.5f, 10f), hut(5.5f, 10.5f), palisade(10.5f, 5.5f, 14), palisade(6f, 12.5f, 14),
                ),
                many(UnitKind.Bandit, 7f to 10f, 9.5f to 8.5f, 6.5f to 6.5f, 11.5f to 8f, 5f to 8f) +
                    many(UnitKind.Bowman, 8f to 5.5f, 9f to 11f) + many(UnitKind.Spider, 4f to 7f, 4f to 10f),
                Stock(food = 160, timber = 120, iron = 20),
                tribute = Stock(food = 25, timber = 15),
                mapX = 0.18f, mapY = 0.7f,
                advice = "Imps and spiders. Brutes hold the imps; archers bring the spiders down from range.",
                mix = mapOf(Troop.Warden to 50, Troop.Archer to 40, wisp to 10),
            ),
            Target(
                "bogcamp", "Bog camp", "Slingers and bat swarms nest on the dry hummocks. Raid it as often as you like for iron.", 4, "reeds",
                listOf(
                    Site("bigtent", 8f, 8f, 2, 260, main = true, label = "Chief's tent"),
                    tent(5.5f, 6.5f), tent(10.5f, 9.5f), tent(8f, 11.5f), palisade(6f, 10f, 14),
                ),
                many(UnitKind.Bowman, 7f to 6f, 10f to 7f, 9.5f to 11.5f, 6f to 8.5f) + many(UnitKind.Bats, 8.5f to 9.6f, 7f to 9.5f, 9f to 6.5f),
                Stock(food = 80, timber = 40, iron = 20),
                repeatable = true, again = Stock(food = 160, iron = 25),
                mapX = 0.22f, mapY = 0.36f,
                advice = "Bats only fall to archers and towers. Bring more archers than brutes.",
                mix = mapOf(Troop.Warden to 40, Troop.Archer to 60),
            ),
            Target(
                "farmstead", "Sunken farmstead", "Mire trolls wallow in the flooded farm. Its granary is still dry.", 4, "reeds",
                listOf(
                    Site("storehouse", 8f, 8f, 2, 420, main = true, label = "Granary"),
                    store(5f, 6f), store(11f, 10.5f), hut(10.5f, 5.5f), tower(5f, 11f, 20), palisade(11.5f, 8f, 14),
                ),
                many(UnitKind.Guard, 7f to 10f, 10f to 8f, 6.5f to 7.5f, 9f to 6f, 5.5f to 9f, 8f to 11.5f) +
                    many(UnitKind.Bowman, 7f to 5f, 10.5f to 7f),
                Stock(food = 220, timber = 100, iron = 15),
                tribute = Stock(food = 30, timber = 10),
                mapX = 0.4f, mapY = 0.62f,
                advice = "Trolls take a lot of beating. A wisp behind the brutes keeps them standing.",
                mix = mapOf(Troop.Warden to 50, Troop.Archer to 30, wisp to 20),
            ),
            Target(
                "causeway", "Stone causeway", "A walled causeway crosses the deep water. Iron is hoarded in its gatehouse.", 4, "farmstead",
                walled(
                    5, 10,
                    listOf(
                        Site("fordtower", 8f, 8f, 2, 520, main = true, damage = 24, range = 5.5f, label = "Gatehouse"),
                        tower(5f, 5f, 22), tower(11f, 11f, 22), hut(11f, 5.5f), store(5f, 10.5f),
                    ),
                ),
                many(UnitKind.Guard, 6f to 8f, 10f to 8f, 8f to 6f, 8f to 10.2f) + many(UnitKind.Knight, 12f to 8f, 4.5f to 8f) +
                    many(UnitKind.Bowman, 6.5f to 6.5f, 9.5f to 9.8f),
                Stock(timber = 160, iron = 30), prize = PRIZE,
                tribute = Stock(timber = 20, iron = 2),
                mapX = 0.56f, mapY = 0.8f,
                advice = "Walls and two towers. Colossi take the towers while archers shoot over the wall.",
                mix = mapOf(Troop.Warden to 30, Troop.Archer to 30, Troop.Rider to 30, wisp to 10),
            ),
            Target(
                "chapel", "Drowned chapel", "The marsh rose over an old chapel. Spiders web its pews and guard its books.", 4, "causeway",
                listOf(
                    Site("chapel", 8f, 8f, 3, 600, main = true, label = "Chapel"),
                    store(5f, 6f), store(11f, 10.5f), tower(11f, 5f, 20), tower(5f, 11f, 20),
                ),
                many(UnitKind.Spider, 6.5f to 9.5f, 9.8f to 6.4f, 10f to 9.5f, 5.5f to 7.5f, 6.5f to 11f, 11.5f to 7.5f) +
                    many(UnitKind.Bats, 7f to 6f, 9.5f to 11f, 8f to 4.5f) + many(UnitKind.Bowman, 4.5f to 9f, 12f to 9f),
                Stock(food = 200, iron = 20), prize = PRIZE,
                tribute = Stock(food = 15),
                mapX = 0.68f, mapY = 0.5f,
                advice = "Webs slow everything that comes close. Archers and wisps, with a few brutes in front.",
                mix = mapOf(Troop.Warden to 30, Troop.Archer to 50, wisp to 20),
            ),
            Target(
                "stilts", "Stilt town", "Blight champions rule the town on stilts. Take it and the marsh roads pay you.", 4, "chapel",
                walled(
                    3, 12,
                    listOf(
                        Site("keep", 8f, 8f, 3, 750, main = true, label = "Stilt hall"),
                        tower(4.5f, 4.5f, 22), tower(11.5f, 11.5f, 22), tower(11.5f, 4.5f, 22),
                        hut(8f, 4.5f), hut(4.5f, 8f), store(11.5f, 8f), store(8f, 11.5f),
                    ),
                ),
                many(UnitKind.Knight, 6.5f to 8f, 9.5f to 8f, 8f to 6.5f) + many(UnitKind.Guard, 6f to 10f, 10f to 6f, 2f to 8f) +
                    many(UnitKind.Bowman, 7f to 10f, 10f to 10f, 9f to 5.5f) + many(UnitKind.Bats, 6f to 6f, 10f to 10.5f),
                Stock(food = 150, timber = 300, iron = 40),
                tribute = Stock(food = 15, timber = 30, iron = 2),
                mapX = 0.82f, mapY = 0.68f,
                advice = "Champions sweep three troops at a blow. Keep the wisps close to the brutes and colossi on the towers.",
                mix = mapOf(Troop.Warden to 30, Troop.Archer to 30, Troop.Rider to 20, wisp to 20),
            ),
            Target(
                "nest", "The Mire Mother's nest", "At the heart of the marsh the Mire Mother broods. End her and the marsh is yours.", 4, "stilts",
                walled(
                    2, 13,
                    listOf(
                        Site("nest", 8f, 8f, 3, 950, main = true, label = "Nest"),
                        tower(4.5f, 4.5f, 22), tower(11.5f, 4.5f, 22), tower(4.5f, 11.5f, 22), tower(11.5f, 11.5f, 22),
                        hut(8f, 4.5f), hut(8f, 11.5f), store(4.5f, 8f), store(11.5f, 8f),
                    ),
                ),
                many(UnitKind.MireMother, 6f to 8f) + many(UnitKind.Knight, 5f to 6.5f) + many(UnitKind.Guard, 5f to 9.5f) +
                    many(UnitKind.Spider, 10f to 6.5f, 10f to 9.5f, 8f to 5.8f, 8f to 10.2f) +
                    many(UnitKind.Bats, 7f to 6f, 9f to 10.5f) + many(UnitKind.Bowman, 10.5f to 8f, 3f to 8f),
                Stock(food = 200, timber = 400, iron = 80), prize = PRIZE,
                tribute = Stock(food = 30, timber = 30, iron = 3),
                mapX = 0.86f, mapY = 0.22f,
                advice = "The Mire Mother spits web and calls up spiderlings while she lives, and champions guard her. Archers kill her from range; wisps keep the line up.",
                mix = mapOf(Troop.Warden to 30, Troop.Archer to 40, Troop.Rider to 10, wisp to 20),
            ),
        ).map { t ->
            // The marsh is fought with a Flame army: four camps and troops at level 3. Past the first
            // village every place keeps a second guard beside each of its first, the boss excepted.
            if (t.id in setOf("reeds", "bogcamp")) t
            else t.copy(posts = t.posts + t.posts.filterNot { it.kind.boss }.map { it.copy(x = it.x + 0.6f, z = it.z + 0.5f) })
        }
    }

    /** The army that fits [t] in [room] places: [Target.mix] rounded down, the rest filled with clay brutes. */
    fun fitArmy(t: Target, room: Int): Map<Troop, Int> {
        val out = t.mix.mapValues { (troop, share) -> room * share / 100 / troop.space }.toMutableMap()
        val left = room - out.entries.sumOf { (troop, n) -> troop.space * n }
        out[Troop.Warden] = (out[Troop.Warden] ?: 0) + left
        return out.filterValues { it > 0 }
    }

    /** Open targets are the ones whose predecessor is taken (or won once, for the repeatable camp). */
    fun open(s: GameState, t: Target): Boolean =
        (t.after == null || t.after in s.taken || (s.stars[t.after] ?: 0) > 0) &&
            // A later campaign also waits for the Hearth level its places fight at.
            (t.campaign == 1 || Village.hearth(s) >= t.age)

    fun taken(s: GameState, t: Target): Boolean = !t.repeatable && t.id in s.taken

    /**
     * What a battle with [r] pays at [t]: the destroyed share of the spoils, and the prize only
     * when the target is taken. A target already taken pays nothing; the camp pays [Target.again].
     */
    fun spoils(s: GameState, t: Target, r: BattleResult): Stock {
        if (taken(s, t)) return Stock()
        val won = (s.stars[t.id] ?: 0) > 0
        val base = if (t.repeatable && won) t.again else t.spoils
        val prize = if (r.stars > 0 && !won) t.prize else 0
        return base.share(r.destroyed) + Stock(iron = prize)
    }

    // Defence: raiders come for your own village.

    private fun n(count: Int, k: UnitKind) = List(count) { k }

    /**
     * The defence waves for each Hearth level, index 0 for level 1. A level past the table fights the
     * last entry until a content drop adds its own.
     */
    val WAVES: List<List<Wave>> = listOf(
        listOf(
            Wave(1f, n(3, UnitKind.Wolf)),
            Wave(16f, n(2, UnitKind.Bandit) + n(1, UnitKind.Wolf)),
            Wave(32f, n(2, UnitKind.Bandit) + n(2, UnitKind.Bowman)),
        ),
        listOf(
            Wave(1f, n(4, UnitKind.Wolf) + n(2, UnitKind.Bandit)),
            Wave(16f, n(3, UnitKind.Bandit) + n(2, UnitKind.Bowman) + n(2, UnitKind.Bats)),
            Wave(32f, n(4, UnitKind.Guard) + n(3, UnitKind.Bowman) + n(2, UnitKind.Wolf), level = 2),
        ),
        listOf(
            Wave(1f, n(5, UnitKind.Wolf) + n(3, UnitKind.Spider), level = 2),
            Wave(16f, n(4, UnitKind.Guard) + n(3, UnitKind.Bowman) + n(3, UnitKind.Bats), level = 2),
            Wave(32f, n(2, UnitKind.Knight) + n(4, UnitKind.Guard) + n(2, UnitKind.Spider) + n(3, UnitKind.Bowman), level = 2),
        ),
        listOf(
            Wave(1f, n(6, UnitKind.Wolf) + n(4, UnitKind.Spider) + n(2, UnitKind.Bats), level = 3),
            Wave(16f, n(5, UnitKind.Guard) + n(4, UnitKind.Bowman) + n(3, UnitKind.Bats), level = 3),
            Wave(32f, n(2, UnitKind.Knight) + n(4, UnitKind.Guard) + n(3, UnitKind.Spider) + n(3, UnitKind.Bowman), level = 3),
        ),
        // Blaze: bigger packs on foot, which the ember mortar is for.
        listOf(
            Wave(1f, n(8, UnitKind.Wolf) + n(4, UnitKind.Spider) + n(3, UnitKind.Bats), level = 3),
            Wave(16f, n(6, UnitKind.Guard) + n(5, UnitKind.Bowman) + n(3, UnitKind.Bats), level = 3),
            Wave(32f, n(3, UnitKind.Knight) + n(5, UnitKind.Guard) + n(4, UnitKind.Spider) + n(4, UnitKind.Bowman), level = 3),
        ),
    )

    /** How many of each raider [waves] bring, biggest group first, so a player can plan the defence. */
    fun scout(waves: List<Wave>): List<Pair<UnitKind, Int>> =
        waves.flatMap { it.units }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }

    /** The scout report as one line: "Scouts see 6 fog wolves, 4 bog spiders and 1 bat swarm in 3 waves." */
    fun scoutLine(waves: List<Wave>): String {
        val parts = scout(waves).map { (k, n) -> "$n ${if (n == 1) k.label.lowercase() else k.plural}" }
        val list = if (parts.size <= 1) parts.joinToString() else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        val w = if (waves.size == 1) "1 wave" else "${waves.size} waves"
        return "Scouts see $list in $w."
    }

    /** The waves raiders come in at Hearth [level]. */
    fun waves(level: Int): List<Wave> = WAVES[(level - 1).coerceIn(0, WAVES.lastIndex)]

    /** What holding a defence pays, once a day: iron by Hearth level, and a banner. */
    fun defenceReward(age: Int) = Stock(iron = 4 * age, food = 20 * age)

    /** Campaign targets are laid out on a square field of this many tiles. */
    const val FIELD = 16

    /** The ember mortar reaches further than a tower, fires slowly and cannot hit anyone this close. */
    const val MORTAR_RANGE = 7.5f
    const val MORTAR_COOLDOWN = 4f
    const val MORTAR_BLIND = 2f

    /** A defence of [s]: its buildings and ready troops against the waves of its Hearth level, out of the fog. */
    fun defence(s: GameState, seed: Long): Battle {
        val level = Village.hearth(s)
        return Battle(villageSites(s), villagePosts(s) + NightWatch.posts(s), waves = waves(level), seed = seed, field = Village.SIZE, ring = Village.openStart(level), toughness = Goals.toughness(s))
    }

    /** Your buildings as battle sites. The hall is the one that must stand. */
    fun villageSites(s: GameState): List<Site> = s.buildings.map { b ->
        Site(
            model = Models.building(b), x = b.cx, z = b.cz, size = b.kind.size, hp = b.spec.hp,
            main = b.kind == Kind.Hall, damage = b.spec.damage, label = b.kind.label,
            range = if (b.spec.splash > 0f) MORTAR_RANGE else 5.5f, cooldown = if (b.spec.splash > 0f) MORTAR_COOLDOWN else 1.3f,
            splash = b.spec.splash, blind = if (b.spec.splash > 0f) MORTAR_BLIND else 0f,
        )
    } + s.walls.map { w -> Site(Models.wall(w.level), w.x + 0.5f, w.z + 0.5f, 1, Walls.LEVELS[w.level - 1].hp, label = "Wall", wall = true) }

    /** Every troop in the camps stands in a ring around the hall. */
    fun villagePosts(s: GameState): List<Post> {
        val hall = s.buildings.firstOrNull { it.kind == Kind.Hall }
        val cx = hall?.cx ?: (Village.SIZE / 2f)
        val cz = hall?.cz ?: (Village.SIZE / 2f)
        val units = Troop.entries.flatMap { t -> List(Village.ready(s, t)) { t } }
        return units.mapIndexed { i, t ->
            val ring = 2.6f + (i / 12) * 0.8f
            val a = (i % 12) / 12f * 2 * Math.PI.toFloat() + (i / 12) * 0.26f
            Post(t.unit, cx + kotlin.math.cos(a) * ring, cz + kotlin.math.sin(a) * ring, Village.troopLevel(s, t), t)
        }
    }
}

/** Model file names, shared by the scene and the battle. */
object Models {
    /** The level of the Hearth's fire that burns on [model], or 0 for a model without one. */
    fun fire(model: String): Int = if (model.startsWith("hall_")) model.removePrefix("hall_").toIntOrNull() ?: 0 else 0

    fun building(b: Building): String = look(model(b.kind, b.level), b.id)

    /** A building that upgrades has a model per level, <kind>_<level>; one with a single level has one. */
    fun model(kind: Kind, level: Int): String {
        val name = kind.name.lowercase()
        return if (kind.levels.size > 1) "${name}_${level.coerceIn(1, kind.levels.size)}" else name
    }

    /** How many looks a model has. A village or a camp shows these more than once. */
    private val LOOKS: Map<String, Int> = buildMap {
        for (level in 1..4) {
            put("house_$level", 3); put("farm_$level", 3); put("lumber_$level", 2); put("quarry_$level", 2)
            put("tower_$level", 2)
        }
        putAll(mapOf("hut" to 3, "tent" to 3, "watchtower" to 2, "storehouse" to 3, "stonetower" to 2, "rocks" to 2))
    }

    /** Every model name [building] and [look] can return for a village building, for the asset test. */
    fun buildingModels(): List<String> = Kind.entries.flatMap { k ->
        (1..k.levels.size).map { model(k, it) }.distinct().flatMap { m -> (0 until (LOOKS[m] ?: 1)).map { look(m, it) } }
    }

    /** One of [model]'s looks, the same for the same [key]: plain, mirrored (_b) or recoloured (_c). */
    fun look(model: String, key: Int): String {
        val n = LOOKS[model] ?: return model
        return when (Math.floorMod(key, n)) {
            0 -> model
            1 -> model + "_b"
            else -> model + "_c"
        }
    }

    /** A wall post of [level]; [wallLink] pieces join neighbouring posts. Raider walls are level 0. */
    fun wall(level: Int): String = if (level <= 0) "rotwall" else "wall_${level.coerceIn(1, Walls.LEVELS.size)}"

    /** The piece that joins a [post] to the next post in +x, or in +z. Each has its own light baked in. */
    fun wallLink(post: String, alongX: Boolean): String = post + if (alongX) "_x" else "_z"

    /** Every wall model, for the asset test. */
    fun wallModels(): List<String> = (0..Walls.LEVELS.size).map { wall(it) }.flatMap { listOf(it, wallLink(it, true), wallLink(it, false)) }

    fun unit(k: UnitKind): String = when (k) {
        UnitKind.Warden -> "clay_brute"
        UnitKind.Archer -> "wicker_archer"
        UnitKind.Rider -> "moss_colossus"
        UnitKind.Wolf -> "fog_wolf"
        UnitKind.Bandit -> "rot_imp"
        UnitKind.Bowman -> "bog_slinger"
        UnitKind.Guard -> "mire_troll"
        UnitKind.Knight -> "blight_champion"
        UnitKind.BlightKing -> "blight_king"
        UnitKind.Spider -> "bog_spider"
        UnitKind.Bats -> "bat_swarm"
        UnitKind.Wisp -> "lantern_wisp"
        UnitKind.Spiderling -> "bog_spiderling"
        UnitKind.MireMother -> "mire_mother"
        UnitKind.Ram -> "stone_ram"
    }

    /** How tall a unit's model stands, in tiles; its health bar floats above. */
    fun height(k: UnitKind): Float = when (k) {
        UnitKind.Warden -> 0.68f
        UnitKind.Archer -> 0.75f
        UnitKind.Rider -> 0.56f
        UnitKind.Wolf -> 0.3f
        UnitKind.Bandit -> 0.5f
        UnitKind.Bowman -> 0.53f
        UnitKind.Guard -> 0.85f
        UnitKind.Knight -> 0.95f
        UnitKind.BlightKing -> 1.5f
        UnitKind.Spider -> 0.32f
        UnitKind.Bats -> 1.0f
        UnitKind.Wisp -> 0.95f
        UnitKind.Spiderling -> 0.2f
        UnitKind.MireMother -> 0.75f
        UnitKind.Ram -> 0.6f
    }
}
