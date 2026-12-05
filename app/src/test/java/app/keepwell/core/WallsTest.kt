package app.keepwell.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallsTest {
    private val start = Start.village().copy(store = Stock(timber = 1000, iron = 20))
    private val hall = start.buildings.first { it.kind == Kind.Hall }

    /** The corner of the open ground at Hearth 1. */
    private val o = Village.openStart(1)

    /** The tiles of a square ring of wall [gap] tiles out from the hall's footprint, less the [open] ones. */
    private fun ring(gap: Int, open: Set<Pair<Int, Int>> = emptySet()): List<Pair<Int, Int>> {
        val lo = hall.x - gap - 1
        val hi = hall.x + hall.kind.size + gap
        return (lo..hi).flatMap { x -> (lo..hi).map { x to it } }
            .filter { (x, z) -> x == lo || x == hi || z == lo || z == hi }
            .filterNot { it in open }
    }

    @Test fun aLineRunsAlongItsLongerAxis() {
        assertEquals(listOf(2 to 5, 3 to 5, 4 to 5, 5 to 5), Walls.line(2 to 5, 5 to 6))
        assertEquals(listOf(4 to 9, 4 to 8, 4 to 7), Walls.line(4 to 9, 3 to 7))
    }

    @Test fun wallsCostTimberAndStopAtTheAgeLimit() {
        val tiles = Walls.line(o to o, o + 5 to o)
        val s = Actions.buildWalls(start, tiles)!!
        assertEquals(6, s.walls.size)
        assertEquals(start.store - Stock(timber = 36), s.store)
        assertNull("no wall on the hall", Actions.buildWalls(start, listOf(hall.x to hall.z)))
        assertNull("only ${Walls.max(start)} in the first age", Actions.buildWalls(start, Walls.line(o to o + 2, o + 19 to o + 2)))
        assertFalse("buildings cannot stand on wall", Village.fits(s, 2, o, o))
    }

    @Test fun aRowUpgradesTogetherOnceTheAgeAllows() {
        val s = Actions.buildWalls(start, Walls.line(o to o, o + 3 to o))!!
        assertEquals(4, Walls.row(s, o + 1, o).size)
        assertNotNull(Walls.blockedUpgrade(s, Walls.row(s, o + 1, o)))
        val town = s.copy(buildings = s.buildings.map { it.copy(level = 2) })
        val up = Actions.upgradeWalls(town, Walls.row(town, o + 1, o))!!
        assertTrue(up.walls.all { it.level == 2 })
        assertEquals(town.store - Stock(timber = 48), up.store)
    }

    @Test fun pathsGoRoundWalls() {
        val house = Building(9, Kind.House, 1, hall.x + 6, hall.z)
        val wall = Walls.line(hall.x + 4 to hall.z - 2, hall.x + 4 to hall.z + 5)
        val s = Actions.buildWalls(start.copy(buildings = start.buildings + house), wall)!!
        val paths = Paths.tiles(s)
        assertTrue((paths intersect Paths.blocked(s)).isEmpty())
        assertTrue("the house is reached round the wall", Paths.door(house) in paths)
    }

    private fun defend(s: GameState, seed: Long = 5): Battle {
        val b = Battle(Campaign.villageSites(s), emptyList(), waves = listOf(Wave(0f, List(6) { UnitKind.Guard })), seed = seed, limit = 120f, ring = Village.openStart(Village.hearth(s)))
        b.run()
        return b
    }

    @Test fun raidersWalkThroughAGapRatherThanBreakAWall() {
        // A ring with a two-tile gate on every side.
        val mid = hall.x + 1
        val r = ring(2)
        val gates = r.filter { (x, z) -> x in mid..mid + 1 || z in mid..mid + 1 }.toSet()
        val s = start.copy(walls = (r - gates).map { (x, z) -> Wall(x, z) })
        val b = defend(s)
        val walls = b.structures.filter { it.site.wall }
        assertTrue("the hall fell", !b.holding)
        assertTrue("no wall was broken", walls.all { it.alive })
    }

    @Test fun raidersBreakAClosedRing() {
        val s = start.copy(walls = ring(2).map { (x, z) -> Wall(x, z) })
        val b = defend(s)
        assertTrue("a wall was broken", b.structures.any { it.site.wall && !it.alive })
        assertTrue("the hall fell", !b.holding)
    }

    @Test fun nobodyEverStandsOnAStandingWall() {
        val s = start.copy(walls = ring(2).map { (x, z) -> Wall(x, z) })
        val b = Battle(Campaign.villageSites(s), emptyList(), waves = listOf(Wave(0f, List(6) { UnitKind.Guard })), seed = 2)
        while (!b.ended) {
            b.step()
            for (f in b.fighters) if (f.alive && f.side == Side.Attack) assertNull("${f.kind} at ${f.x},${f.z}", b.wallAt(f.x, f.z))
        }
    }

    @Test fun wallsDoNotCountTowardsTheStars() {
        val s = start.copy(walls = Walls.line(0 to 0, 5 to 0).map { (x, z) -> Wall(x, z) })
        val sites = Campaign.villageSites(s)
        val b = Battle(sites, emptyList(), mapOf(Troop.Warden to 8), field = Village.SIZE)
        repeat(8) { b.deploy(Troop.Warden, hall.cx, hall.z - 1.6f) }
        val r = b.run()
        assertEquals(1f, r.destroyed)
        assertEquals(3, r.stars)
    }
}
