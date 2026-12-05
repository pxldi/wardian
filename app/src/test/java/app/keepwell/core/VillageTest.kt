package app.keepwell.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VillageTest {
    private val day = LocalDate.of(2026, 12, 4)
    private val start = Start.village()
    private val t0 = 1_000_000_000L
    private val later = t0 + 24 * 3_600_000L

    /** The corner of the open ground at Hearth 1. */
    private val o = Village.openStart(1)

    /** Builds [k] at [x], [z] and waits until the builders are done. */
    private fun built(s: GameState, k: Kind, x: Int, z: Int) = Actions.advance(Actions.build(s, k, x, z, t0)!!, later)

    @Test fun everyTableByHearthLevelReachesTheTopLevel() {
        // A table that stops short would quietly reuse its last row, so Hearth 5 must be written out.
        val top = Kind.Hall.levels.size
        assertEquals(5, top)
        for (k in Kind.entries) {
            assertEquals("$k counts", top, k.counts.size)
            assertEquals("$k max levels", top, k.maxLevel.size)
            assertTrue("$k levels", k.maxLevel.all { it <= k.levels.size })
        }
        assertEquals(top, Walls.COUNTS.size)
        assertEquals(top, Walls.MAX_LEVEL.size)
        assertEquals(top, Village.OPEN.size)
        assertEquals(top, Campaign.WAVES.size)
        assertTrue(Village.HEARTH_NAMES.size >= top)
    }

    @Test fun theFirstSessionCanBuildAndWinTheFirstFight() {
        var s = start
        // The Hearth and the starting house give two builders: a workshop and a camp go up together.
        for (k in listOf(Kind.Barracks, Kind.Camp)) {
            val spot = Village.freeSpot(s, k)!!
            s = Actions.build(s, k, spot.first, spot.second, t0) ?: error("could not build $k with ${s.store}")
        }
        s = Actions.advance(s, later)
        for (k in listOf(Kind.Barracks, Kind.Camp)) {
            assertEquals(1, Village.count(s, k))
        }
        val den = Campaign.target("den")!!
        assertTrue(Campaign.open(s, den))
        val r = Playthrough.attackWest(den, s.army, s.troopLevels, seed = 1)
        s = Actions.settleRaid(s, "den", r)
        assertTrue("den" in s.taken)
        assertTrue(Campaign.open(s, Campaign.target("mill")!!))
    }

    @Test fun buildingsNeedRoomMoneyAndTheirAge() {
        val hall = start.buildings.first { it.kind == Kind.Hall }
        assertNull("no room on the hall", Actions.build(start, Kind.House, hall.x, hall.z, t0))
        assertNull("too poor", Actions.build(start.copy(store = Stock()), Kind.House, o, o, t0))
        assertNull("forge needs age II", Actions.build(start.copy(store = Stock(9999, 9999, 9999, 9999)), Kind.Forge, o, o, t0))
        assertNull("one house at Hearth 1, and the village starts with it", Actions.build(start, Kind.House, o, o, t0))
        val built = Actions.build(start, Kind.Farm, o, o, t0)!!
        assertEquals(start.store - Kind.Farm.levels[0].cost, built.store)
        assertFalse(Village.fits(built, 2, o + 1, o + 1))
        assertNull("nothing new goes under the fog", Actions.build(start, Kind.Farm, o - 2, o, t0))
    }

    @Test fun theHallWaitsForActiveDays() {
        val rich = start.copy(store = Stock(9999, 9999, 9999, 9999))
        val hall = rich.buildings.first { it.kind == Kind.Hall }
        assertNull(Actions.upgrade(rich, hall.id, t0))
        val need = Kind.Hall.levels[1].activeDays.toLong()
        assertNull(Actions.upgrade(rich.copy(activeDays = (1L until need).map { day.minusDays(it) }.toSet()), hall.id, t0))
        val days = rich.copy(activeDays = (0L until need).map { day.minusDays(it) }.toSet())
        val going = Actions.upgrade(days, hall.id, t0)!!
        assertEquals("the age changes when the work is done", 1, Village.hearth(going))
        assertEquals(2, Village.hearth(Actions.advance(going, later)))
    }

    @Test fun theVillageYieldsOnceADay() {
        var s = built(start, Kind.Farm, o, o)
        val food = s.store.food
        s = Actions.startTask(s, day)
        assertEquals(food + 12, s.store.food)
        s = Actions.startTask(s, day)
        assertEquals(food + 12, s.store.food)
    }

    @Test fun buildingTakesTimeAndFocusSpeedsItUp() {
        val minute = 60_000L
        val site = Actions.build(start, Kind.Camp, o, o, t0)!!
        assertEquals(0, site.buildings.count { it.kind == Kind.Camp })
        assertEquals(1, Village.count(site, Kind.Camp))
        // A camp takes 10 minutes: not done after 9, done after 10.
        assertEquals(1, Actions.advance(site, t0 + 9 * minute).sites.size)
        assertEquals(1, Actions.advance(site, t0 + 10 * minute).buildings.count { it.kind == Kind.Camp })
        // With a focus session running, 2 minutes are enough.
        val focused = site.copy(focus = FocusSession(25, t0))
        assertEquals(1, Actions.advance(focused, t0 + 2 * minute).buildings.count { it.kind == Kind.Camp })
        // Time before the session started counts at the normal speed.
        val late = site.copy(focus = FocusSession(25, t0 + 5 * minute))
        assertEquals(1, Actions.advance(late, t0 + 6 * minute).buildings.count { it.kind == Kind.Camp })
        assertEquals(1, Actions.advance(late, t0 + 5 * minute + 50_000L).sites.size)
    }

    @Test fun buildersLimitWhatIsUnderWay() {
        val rich = start.copy(store = Stock(9999, 9999, 9999, 9999))
        var s = Actions.build(rich, Kind.Camp, o, o, t0)!!
        s = Actions.build(s, Kind.Farm, o + 4, o, t0)!!
        assertEquals("All 2 builders are busy", Village.blockedBuild(s, Kind.Lumber))
        assertNull(Actions.build(s, Kind.Lumber, o + 6, o, t0))
    }

    @Test fun anUpgradingBuildingKeepsWorking() {
        val rich = start.copy(store = Stock(9999, 9999, 9999, 9999), activeDays = (0L until Kind.Hall.levels[1].activeDays.toLong()).map { day.minusDays(it) }.toSet())
        val farm = built(rich, Kind.Farm, o, o)
        val id = farm.buildings.first { it.kind == Kind.Farm }.id
        // A farm goes past level 1 only in the Town age, so the hall goes first.
        val town = Actions.advance(Actions.upgrade(farm, 1, later)!!, later + 24 * 3_600_000L)
        assertEquals(2, Village.hearth(town))
        val up = Actions.upgrade(town, id, later + 24 * 3_600_000L)!!
        assertEquals(1, up.buildings.first { it.id == id }.level)
        assertEquals(Village.dailyYield(town), Village.dailyYield(up))
        assertEquals("Already being upgraded", Village.blockedUpgrade(up, up.buildings.first { it.id == id }))
    }

    @Test fun aSiteCanBeMovedAndFinishesWhereItStands() {
        val site = Actions.build(start, Kind.Farm, o, o, t0)!!
        val id = site.sites.single().id
        val moved = Actions.move(site, id, o, o + 3)!!
        assertTrue("the old spot is free", Village.fits(moved, 2, o, o))
        assertFalse("the new spot is taken", Village.fits(moved, 2, o, o + 3))
        val done = Actions.advance(moved, later)
        assertEquals(o to o + 3, done.buildings.first { it.id == id }.let { it.x to it.z })
    }

    @Test fun takenTargetsPayTribute() {
        val s = start.copy(taken = setOf("mill"))
        assertEquals(Campaign.target("mill")!!.tribute, Village.dailyYield(s))
    }

    @Test fun troopsSentIntoAnAttackAreSpent() {
        val s = start.copy(army = mapOf(Troop.Warden to 5, Troop.Archer to 2))
        val r = BattleResult(0.6f, true, mapOf(Troop.Warden to 3), 2, 40)
        val after = Actions.settleRaid(s, "den", r)
        assertEquals(2, Village.ready(after, Troop.Warden))
        assertEquals(2, Village.ready(after, Troop.Archer))
        // Spending them all leaves no empty entry behind.
        val all = Actions.settleRaid(s, "den", BattleResult(0.6f, true, mapOf(Troop.Warden to 5, Troop.Archer to 2), 2, 40))
        assertTrue(all.army.isEmpty())
    }

    @Test fun aDefenceSpendsNobody() {
        val s = start.copy(army = mapOf(Troop.Warden to 5))
        assertEquals(s.army, Actions.settleDefence(s, day, held = false).army)
        assertEquals(s.army, Actions.settleDefence(s, day, held = true).army)
    }

    @Test fun trainingNeedsBarracksAndRoom() {
        assertEquals("Build a workshop first", Actions.blockedTrain(start, Troop.Warden))
        val s = built(start, Kind.Barracks, o, o)
        // Four wardens fill the four places there are before any camp.
        assertEquals("No room. Build or upgrade an army camp", Actions.blockedTrain(s, Troop.Warden))
        val camp = built(s, Kind.Camp, o + 3, o)
        assertEquals(Village.BASE_SPACE + 6, Village.space(camp))
        assertNotNull(Actions.train(camp, Troop.Warden))
        assertEquals("Needs workshop level 2", Actions.blockedTrain(camp, Troop.Rider))
    }

    @Test fun aRaidPaysItsShareAndThePrizeOnlyOnTaking() {
        val ford = Campaign.target("ford")!!
        assertEquals(Campaign.PRIZE, ford.prize)
        val half = Campaign.spoils(start, ford, BattleResult(0.4f, false, emptyMap(), 0, 60))
        assertEquals((ford.spoils.iron * 0.4f).toInt(), half.iron)
        assertEquals((ford.spoils.timber * 0.4f).toInt(), half.timber)
        val won = Campaign.spoils(start, ford, BattleResult(1f, true, emptyMap(), 0, 60))
        assertEquals(ford.spoils.iron + ford.prize, won.iron)
        val after = Actions.settleRaid(start, "ford", BattleResult(1f, true, emptyMap(), 0, 60))
        assertTrue(Campaign.spoils(after, ford, BattleResult(1f, true, emptyMap(), 0, 60)).isEmpty)
    }

    @Test fun theCampPaysLessAfterTheFirstWin() {
        val camp = Campaign.target("camp")!!
        val s = start.copy(stars = mapOf("camp" to 3))
        assertEquals(camp.again, Campaign.spoils(s, camp, BattleResult(1f, true, emptyMap(), 0, 30)))
    }

    @Test fun aDefencePaysOnceADayAndBreaksNothing() {
        val s = Actions.settleDefence(start, day, held = true)
        assertEquals(start.buildings, s.buildings)
        assertEquals(1, s.banners)
        assertEquals(s, Actions.settleDefence(s, day, held = true))
        assertEquals(start, Actions.settleDefence(start, day, held = false))
    }

    @Test fun freeSpotsLeaveGrassBetweenBuildings() {
        var s = start
        for (k in listOf(Kind.Camp, Kind.Camp, Kind.Farm, Kind.Lumber, Kind.Tower, Kind.Farm, Kind.Lumber)) {
            val (x, z) = Village.freeSpot(s, k)!!
            assertTrue("$k at $x,$z has grass round it", Village.roomy(s, k.size, x, z))
            s = s.copy(buildings = s.buildings + Building(s.nextId, k, 1, x, z), nextId = s.nextId + 1)
        }
    }

    @Test fun eachHouseGivesABuilderUpToTheHearthLimit() {
        assertEquals("the Hearth and the starting house", 2, Village.builders(start))
        val bare = start.copy(buildings = start.buildings.filter { it.kind == Kind.Hall })
        assertEquals(1, Village.builders(bare))
        // An old save with six houses at Hearth 1 still has only two builders.
        val crowded = start.copy(buildings = start.buildings + (0 until 5).map { Building(10 + it, Kind.House, 1, o + it * 3, o) })
        assertEquals(2, Village.builders(crowded))
        val hearth3 = crowded.copy(buildings = crowded.buildings.map { if (it.kind == Kind.Hall) it.copy(level = 3) else it })
        assertEquals(4, Village.builders(hearth3))
    }

    @Test fun upgradedHousesMakeBuildersFaster() {
        assertEquals(100, Village.buildPercent(start))
        val up = start.copy(buildings = start.buildings.map { if (it.kind == Kind.House) it.copy(level = 3) else it })
        assertEquals(100 + 2 * Village.HOUSE_SPEED, Village.buildPercent(up))
        val minute = 60_000L
        // A 10-minute camp is done in 10 / 1.1 minutes.
        val site = Actions.build(up, Kind.Camp, o, o, t0)!!
        assertEquals(1, Actions.advance(site, t0 + 545_000L).sites.size)
        assertEquals(0, Actions.advance(site, t0 + 546_000L).sites.size)
        assertEquals(10 * minute * 100 / 110 + 1, Actions.timeLeft(site, site.sites.single(), focusing = false))
    }

    @Test fun troopsWanderInsideTheirCamp() {
        val camp = Building(9, Kind.Camp, 1, o, o)
        val s = start.copy(buildings = start.buildings + camp, army = mapOf(Troop.Warden to 6))
        var walked = false
        var stood = false
        for (i in 0 until 6) for (step in 0 until 400) {
            val p = Camps.pose(s, i, step * 0.25f)
            assertTrue("troop $i at ${p.x},${p.z} is inside the camp", p.x > camp.x + 0.1f && p.x < camp.x + 2.9f && p.z > camp.z + 0.1f && p.z < camp.z + 2.9f)
            assertFalse("troop $i stays out of the pavilion", p.x < camp.cx - 0.35f && p.z < camp.cz - 0.35f)
            if (p.moving) walked = true else stood = true
        }
        assertTrue(walked && stood)
        // The same moment always gives the same place.
        assertEquals(Camps.pose(s, 3, 12.5f), Camps.pose(s, 3, 12.5f))
    }

    @Test fun troopsShareTheCamps() {
        val a = Building(9, Kind.Camp, 1, o, o)
        val b = Building(10, Kind.Camp, 1, o + 5, o)
        val s = start.copy(buildings = start.buildings + a + b, army = mapOf(Troop.Warden to 4))
        val near = (0 until 4).map { i -> val p = Camps.pose(s, i, 1f); if (p.x < o + 4) a.id else b.id }
        assertEquals(listOf(a.id, b.id, a.id, b.id), near)
    }
}
