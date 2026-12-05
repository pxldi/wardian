package app.keepwell.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

class SaveTest {
    private val day = LocalDate.of(2026, 12, 4)

    private val full = GameState(
        habits = listOf(
            Habit("read", "Read", Schedule.Daily, "1 page", setOf(day, day.minusDays(1)), yields = Res.Food),
            Habit("run", "Run", Schedule.TimesPerWeek(3), null, setOf(day.minusDays(2))),
        ),
        tasks = listOf(Task("tax", "Tax letter", listOf(Step("Open the envelope", done = true), Step("Post it")))),
        store = Stock(food = 12, iron = 28),
        buildings = listOf(Building(1, Kind.Hall, 2, 6, 6), Building(2, Kind.House, 1, 2, 3)),
        army = mapOf(Troop.Warden to 4, Troop.Archer to 2),
        sites = listOf(Construction(3, Kind.Farm, 1, 0, 0, 120_000L)),
        clock = 1_000L,
        troopLevels = mapOf(Troop.Archer to 2),
        taken = setOf("den"),
        stars = mapOf("den" to 3, "mill" to 0),
        defendedOn = day,
        banners = 2,
        nextId = 3,
        activeDays = setOf(day, day.minusDays(3)),
    )

    @Test fun roundTripKeepsEverything() {
        assertEquals(full, Save.decode(Save.encode(full)))
    }

    @Test fun daysAreIsoStrings() {
        assertTrue(Save.encode(full).contains("\"2026-12-04\""))
    }

    @Test fun schedulesUseStableNames() {
        val text = Save.encode(full)
        assertTrue(text.contains("\"type\":\"daily\""))
        assertTrue(text.contains("\"type\":\"per-week\""))
    }

    @Test fun missingFieldsTakeDefaultsAndUnknownOnesAreIgnored() {
        val s = Save.decode("""{"version":1,"state":{"banners":5,"later":"field"}}""")
        assertEquals(GameState(banners = 5), s)
    }

    @Test fun enumsAreStoredByName() {
        val text = Save.encode(full)
        assertTrue(text.contains("\"Hall\""))
        assertTrue(text.contains("\"Warden\":4"))
    }

    @Test fun versionOneVillagesMoveToTheMiddleOfTheBiggerPlot() {
        val old = Save.encode(full).replace("\"version\":${Save.CURRENT}", "\"version\":1")
        val s = Save.decode(old)
        val shift = (Village.SIZE - 16) / 2
        assertEquals(full.buildings.map { it.x + shift to it.z + shift }, s.buildings.filter { it.kind != Kind.Camp }.map { it.x to it.z })
        assertEquals(full.sites.map { it.x + shift to it.z + shift }, s.sites.map { it.x to it.z })
        assertEquals("the checker under a building stays the same colour", 0, shift % 2)
    }

    @Test fun versionThreeVillagesMoveToTheMiddleOfTheFoggedPlot() {
        val walled = full.copy(walls = listOf(Wall(5, 5), Wall(6, 5, 2)))
        val s = Save.decode(Save.encode(walled).replace("\"version\":${Save.CURRENT}", "\"version\":3"))
        val shift = (Village.SIZE - 24) / 2
        assertEquals(walled.buildings.map { it.x + shift to it.z + shift }, s.buildings.filter { it.kind != Kind.Camp }.map { it.x to it.z })
        assertEquals(walled.walls.map { it.copy(x = it.x + shift, z = it.z + shift) }, s.walls)
        assertEquals("the checker under a building stays the same colour", 0, shift % 2)
    }

    /** A real version 2 save from the playthrough: the end village, with a Wonder. */
    private val v2 = javaClass.getResource("/saves/v2-wonder.json")!!.readText()

    /** An older file's store of eight resources, as the four it becomes. */
    private fun storeOf(text: String): Stock {
        val store = Json.parseToJsonElement(text).jsonObject.getValue("state").jsonObject.getValue("store").jsonObject
        fun n(key: String) = store[key]?.jsonPrimitive?.content?.toInt() ?: 0
        return Stock(
            food = n("food") + n("lore"),
            timber = n("timber") + n("stone"),
            iron = n("iron") + n("relics") * Save.RELIC_IRON,
            embers = n("work") + n("embers") * Save.OLD_EMBER,
        )
    }

    @Test fun aWonderIsTakenAwayAndPaidBack() {
        val buildings = Json.parseToJsonElement(v2).jsonObject.getValue("state").jsonObject.getValue("buildings").jsonArray
        assertEquals(1, buildings.count { it.jsonObject["kind"]?.jsonPrimitive?.content == "Wonder" })
        val s = Save.decode(v2)
        assertEquals("every other building stays", buildings.size - 1, s.buildings.count { it.kind != Kind.Camp })
        assertEquals(storeOf(v2) + Save.WONDER_REFUND, s.store)
        // Six level 3 houses held 34 troops; three level 3 camps hold as many.
        assertEquals(listOf(3, 3, 3), s.buildings.filter { it.kind == Kind.Camp }.map { it.level })
        assertEquals(34, Village.space(s))
        assertTrue("the hearth stands", s.buildings.any { it.kind == Kind.Hall && it.level == 3 })
        assertEquals("it saves again as the current version", s, Save.decode(Save.encode(s)))
    }

    @Test fun aWonderSiteIsTakenAwayAndPaidBack() {
        val old = Save.encode(full).replace("\"version\":${Save.CURRENT}", "\"version\":2")
            .replace("\"sites\":[", "\"sites\":[{\"id\":9,\"kind\":\"Wonder\",\"level\":1,\"x\":12,\"z\":12,\"left\":5000},")
        val s = Save.decode(old)
        val shift = (Village.SIZE - 24) / 2
        assertEquals(full.sites.map { it.copy(x = it.x + shift, z = it.z + shift) }, s.sites)
        assertEquals(full.store + Save.WONDER_REFUND, s.store)
    }

    @Test fun eightResourcesBecomeFourAndNothingIsLost() {
        val old = """{"version":5,"state":{
            "habits":[{"id":"a","name":"Stretch","yields":"Stone"},{"id":"b","name":"Read","yields":"Lore"},{"id":"c","name":"Walk","yields":"Timber"}],
            "store":{"food":10,"timber":20,"stone":30,"lore":40,"iron":5,"relics":2,"work":7,"embers":4},
            "buildings":[{"id":1,"kind":"Hall","level":3,"x":14,"z":14},{"id":2,"kind":"Quarry","level":2,"x":8,"z":8},{"id":3,"kind":"Library","level":3,"x":20,"z":8}],
            "sites":[{"id":2,"kind":"Quarry","level":3,"x":8,"z":8,"left":1000,"upgrade":true}],
            "nextId":4}}"""
        val s = Save.decode(old)
        assertEquals(Stock(food = 50, timber = 50, iron = 55, embers = 19), s.store)
        assertEquals(listOf(Res.Timber, Res.Food, Res.Timber), s.habits.map { it.yields })
        assertEquals(listOf(Kind.Hall, Kind.Lumber, Kind.Farm), s.buildings.map { it.kind })
        assertEquals("levels and places stay", listOf(3 to (14 to 14), 2 to (8 to 8), 3 to (20 to 8)), s.buildings.map { it.level to (it.x to it.z) })
        assertEquals(Kind.Lumber, s.sites.single().kind)
        assertEquals("loading it again changes nothing", s, Save.decode(Save.encode(s)))
    }

    @Test fun refusesFilesFromANewerVersion() {
        assertThrows(IllegalArgumentException::class.java) {
            Save.decode("""{"version":${Save.CURRENT + 1},"state":{}}""")
        }
    }

    private fun asVersion(s: GameState, v: Int) = Save.encode(s).replace("\"version\":${Save.CURRENT}", "\"version\":$v")

    @Test fun anOldVillageGetsCampsForTheRoomItsHousesGave() {
        val old = GameState(
            buildings = listOf(Building(1, Kind.Hall, 2, 14, 14), Building(2, Kind.House, 2, 19, 14), Building(3, Kind.House, 2, 10, 14), Building(4, Kind.House, 1, 14, 19)),
            army = mapOf(Troop.Warden to 8, Troop.Archer to 7),
            nextId = 5,
        )
        val s = Save.decode(asVersion(old, Save.CAMPS - 1))
        // The houses gave 4 + 4 + 4 + 3 = 15 places; two level 2 camps give 4 + 8 + 8 = 20.
        val camps = s.buildings.filter { it.kind == Kind.Camp }
        assertEquals(listOf(2, 2), camps.map { it.level })
        assertTrue(Village.space(s) >= 15)
        assertEquals("no troop is lost", old.army, s.army)
        assertEquals("every house still stands", old.buildings, s.buildings.filter { it.kind != Kind.Camp })
        assertTrue("camps stand on open free ground", camps.all { c -> Village.fits(s.copy(buildings = s.buildings - c), 3, c.x, c.z) })
        assertEquals("the ids move on", 7, s.nextId)
        assertEquals("loading it again changes nothing", s, Save.decode(Save.encode(s)))
    }

    @Test fun aCurrentVillageWithoutCampsIsLeftAlone() {
        val s = Start.village()
        assertEquals(s, Save.decode(Save.encode(s)))
    }
}
