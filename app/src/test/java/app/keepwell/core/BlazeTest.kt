package app.keepwell.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Drop 2, Blaze (Hearth 5): the stone ram, the ember mortar and outposts. */
class BlazeTest {
    private val today = LocalDate.of(2026, 12, 6)

    /** A wall across the field from x 5 to 6, z 0 to 15, and a hut behind it. */
    private fun walled(): List<Site> =
        listOf(Site("hut", 11f, 8f, 2, 300, main = true)) +
            (0 until Campaign.FIELD).flatMap { z -> listOf(5, 6).map { x -> Site("rotwall", x + 0.5f, z + 0.5f, 1, 600, wall = true) } }

    @Test fun aRamGoesForTheWallFirstAndBreaksIt() {
        val b = Battle(walled(), emptyList(), mapOf(Troop.Ram to 1), field = Campaign.FIELD)
        assertTrue(b.deploy(Troop.Ram, 2f, 8f))
        var firstHit: Structure? = null
        while (!b.ended && firstHit == null) {
            val before = b.structures.associate { it.id to it.hp }
            b.step()
            firstHit = b.structures.firstOrNull { it.hp < before[it.id]!! }
        }
        assertNotNull(firstHit)
        assertTrue("the first thing it hits is a wall", firstHit!!.site.wall)
        b.run()
        assertTrue("the battle ends", b.ended)
        assertTrue("it broke through", b.structures.any { it.site.wall && !it.alive })
    }

    @Test fun aRamBreaksWallsFasterThanABrute() {
        fun downAfter(t: Troop, seconds: Float): Int {
            val b = Battle(walled(), emptyList(), mapOf(t to 1), field = Campaign.FIELD)
            b.deploy(t, 2f, 8f)
            while (!b.ended && b.time < seconds) b.step()
            return b.structures.count { it.site.wall && !it.alive }
        }
        assertTrue(downAfter(Troop.Ram, 20f) > downAfter(Troop.Warden, 20f))
    }

    @Test fun theRamOpensAtBlaze() {
        assertEquals(5, Troop.Ram.hearth)
        assertEquals("stone_ram", Models.unit(UnitKind.Ram))
    }

    private fun mortarField(): Battle {
        val mortar = Site("mortar", 8f, 8f, 2, 400, main = true, damage = 26, range = Campaign.MORTAR_RANGE, cooldown = Campaign.MORTAR_COOLDOWN, splash = 1.2f, blind = Campaign.MORTAR_BLIND)
        return Battle(listOf(mortar), emptyList(), waves = listOf(Wave(0f, emptyList())), field = Campaign.FIELD)
    }

    @Test fun aMortarShotHitsEveryoneOnFootWhereItLands() {
        val b = mortarField()
        // Three wolves bunched far out, one bat with them; none can reach the mortar before the first shot.
        val pack = (0 until 3).map { Fighter(900 + it, Side.Attack, UnitKind.Wolf, null, 1, 14f + it * 0.3f, 8f) }
        val bat = Fighter(950, Side.Attack, UnitKind.Bats, null, 1, 14.3f, 8.2f)
        b.fighters += pack + bat
        while (pack.all { it.hp == it.maxHp } && b.time < 6f) b.step()
        assertTrue("every wolf in the blast is hurt", pack.all { it.hp < it.maxHp })
        assertEquals("a mortar cannot hit what flies", bat.maxHp, bat.hp)
    }

    @Test fun aMortarCannotHitWhatIsCloseBy() {
        val b = mortarField()
        val close = Fighter(901, Side.Attack, UnitKind.Guard, null, 1, 9.2f, 8f)
        b.fighters += close
        repeat(60) { b.step() }
        assertEquals(close.maxHp, close.hp)
    }

    @Test fun theMortarOpensAtBlazeWithOneToBuild() {
        val v = Start.village().copy(store = Stock(food = 999, timber = 999, iron = 999, embers = 999))
        val s = v.copy(buildings = v.buildings.map { if (it.kind == Kind.Hall) it.copy(level = 4) else it })
        assertEquals("Opens at Hearth 5 · Blaze", Village.blockedBuild(s, Kind.Mortar))
        assertEquals(listOf(0, 0, 0, 0, 1), Kind.Mortar.counts)
        val site = Campaign.villageSites(s.copy(buildings = s.buildings + Building(999, Kind.Mortar, 1, 2, 2))).first { it.splash > 0f }
        assertEquals(Campaign.MORTAR_RANGE, site.range)
    }

    @Test fun productionReachesLevel4AtBlaze() {
        for (k in listOf(Kind.Farm, Kind.Lumber)) {
            assertEquals(4, k.levels.size)
            assertEquals(3, k.maxLevel[3])
            assertEquals(4, k.maxLevel[4])
            assertEquals("${k}_4 model", "${k.name.lowercase()}_4", Models.model(k, 4))
        }
        assertEquals(5, Kind.Hall.levels.size)
        assertTrue("Blaze needs iron from war", Kind.Hall.levels[4].cost.iron > Kind.Hall.levels[3].cost.iron)
    }

    // Outposts.

    private fun blaze(): GameState {
        val s = Start.village().copy(taken = setOf("den", "mill", "ford"), store = Stock(timber = 1998, iron = 174, embers = 99))
        return s.copy(buildings = s.buildings.map { if (it.kind == Kind.Hall) it.copy(level = 5) else it })
    }

    @Test fun aTakenPlaceThatPaysTributeCanBeBuiltUp() {
        val s = blaze()
        val mill = Campaign.target("mill")!!
        assertNull(Outposts.blocked(s, mill))
        assertEquals("It pays no tribute to build on", Outposts.blocked(s, Campaign.target("den")!!))
        assertEquals("Take it first", Outposts.blocked(s, Campaign.target("hill")!!))
        val low = s.copy(buildings = s.buildings.map { if (it.kind == Kind.Hall) it.copy(level = 4) else it })
        assertEquals("Outposts open at Hearth 5 · Blaze", Outposts.blocked(low, mill))
        val built = Outposts.build(s, "mill")!!
        assertEquals(s.store - Outposts.cost(mill), built.store)
        assertTrue("iron from war", Outposts.cost(mill).iron > 0)
        assertNull("only once", Outposts.build(built, "mill"))
    }

    @Test fun anOutpostPaysItsTributeTwice() {
        val s = blaze()
        val built = Outposts.build(s, "mill")!!
        assertEquals(Campaign.target("mill")!!.tribute, Village.dailyYield(built) - Village.dailyYield(s))
    }

    @Test fun raidersComeForTheOutpostsInTurnAndTakeNothing() {
        val s = Outposts.build(Outposts.build(blaze(), "mill")!!, "ford")!!
        val days = (0L until 12L).map { today.plusDays(it) }
        val raids = days.mapNotNull { Outposts.underAttack(s, it)?.id }
        assertEquals(4, raids.size)
        assertEquals(setOf("mill", "ford"), raids.toSet())
        val day = days.first { Outposts.underAttack(s, it) != null }
        val lost = Outposts.settle(s, day, held = false)
        assertEquals("a lost fight changes nothing", s, lost)
        assertTrue(s.outposts == lost.outposts)
    }

    @Test fun holdingAnOutpostPaysOnceAndSendsThemAway() {
        val s = Outposts.build(blaze(), "ford")!!
        val day = (0L until 3L).map { today.plusDays(it) }.first { Outposts.underAttack(s, it) != null }
        val held = Outposts.settle(s, day, held = true)
        assertTrue(held.store.iron > s.store.iron)
        assertNull(Outposts.underAttack(held, day))
        assertEquals("no second reward", held, Outposts.settle(held, day, held = true))
    }

    @Test fun theOutpostFightUsesTheCampAndTheFort() {
        val s = Outposts.build(blaze(), "ford")!!.copy(army = mapOf(Troop.Warden to 5))
        val b = Outposts.battle(s, Campaign.target("ford")!!, seed = 1)
        assertEquals(Outposts.MODEL, b.structures.single { it.site.main }.site.model)
        assertEquals(5, b.fighters.count { it.side == Side.Defend })
        assertFalse(b.waves.isEmpty())
        b.run()
        assertTrue(b.ended)
    }

    @Test fun outpostsSurviveASave() {
        val s = Outposts.settle(Outposts.build(blaze(), "ford")!!, today, held = false)
        val back = Save.decode(Save.encode(s))
        assertEquals(s.outposts, back.outposts)
        assertEquals(s.retake, back.retake)
    }
}

class BlazeDefenceTest {
    @Test fun aBlazeVillageWithAFullCampMostlyHoldsAndAnEmptyOneFalls() {
        var s = Playthrough.start()
        var d = LocalDate.of(2026, 1, 1)
        while (Village.hearth(s) < 5 || s.buildings.none { it.kind == Kind.Mortar }) { s = Playthrough.day(s, d); d = d.plusDays(1) }
        val (army, levels) = AgeArmy[4]!!
        val held = (1L..8L).count { seed -> Campaign.defence(s.copy(army = army, troopLevels = levels), seed).also { it.run() }.holding }
        val empty = (1L..8L).count { seed -> Campaign.defence(s.copy(army = emptyMap()), seed).also { it.run() }.holding }
        println("defence at Hearth 5: a full camp holds $held of 8, an empty village $empty of 8")
        assertTrue("held $held of 8", held >= 4)
        assertEquals("nobody home", 0, empty)
    }
}
