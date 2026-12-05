package app.keepwell.core

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalsTest {
    private val today = LocalDate.of(2026, 12, 4)
    private val read = Habit("read", "Read", goal = Goal.Study, yields = Res.Food)
    private val wake = Habit("wake", "Get up", window = Window(LocalTime.of(7, 0)), goal = Goal.Sleep)
    private fun with(vararg h: Habit): GameState = h.fold(Start.village()) { s, it -> Actions.saveHabit(s, it) }

    /** Keeps [id] on [n] days in a row ending today. */
    private fun keep(s: GameState, id: String, n: Int, at: LocalTime? = null): GameState =
        (n - 1 downTo 0).fold(s) { acc, back -> Actions.checkHabit(acc, id, today.minusDays(back.toLong()), at) }

    @Test fun aGoalPutsItsBuildingInTheVillage() {
        val s = with(read)
        val b = Goals.building(s, Goal.Study)
        assertNotNull(b)
        assertEquals(1, b!!.level)
        assertTrue("it stands on open free ground", Village.inOpen(s, b.kind.size, b.x, b.z))
        assertEquals("one building per goal", 1, with(read, read.copy(id = "write", name = "Write")).buildings.count { it.kind == Kind.Scriptorium })
    }

    @Test fun eachGoalHasItsOwnBuilding() {
        assertEquals(Goal.entries.size, Goal.entries.map { it.kind }.toSet().size)
        for (g in Goal.entries) assertEquals(g, Goals.goalOf(g.kind))
    }

    @Test fun goalBuildingsAreNotInTheBuildList() {
        for (g in Goal.entries) assertNotNull(Village.blockedBuild(Start.village(), g.kind))
    }

    @Test fun anUntimedGoalLevelsByDaysKept() {
        var s = keep(with(read), "read", Goals.DAYS[1] - 1)
        assertEquals(1, Goals.level(s, Goal.Study))
        s = keep(s, "read", Goals.DAYS[1])
        assertEquals(2, Goals.level(s, Goal.Study))
        s = (1..Goals.DAYS[2]).fold(s) { acc, i -> Actions.checkHabit(acc, "read", today.plusDays(i.toLong())) }
        assertEquals("level 3 waits for a harder version", 2, Goals.level(s, Goal.Study))
        s = Growth.accept(s, "read", today.plusDays(30), s.habits.single().copy(name = "Read 5 pages"))
        assertEquals(3, Goals.level(s, Goal.Study))
    }

    @Test fun twoHabitsOfOneGoalCountADayOnce() {
        var s = with(read, read.copy(id = "write", name = "Write"))
        s = Actions.checkHabit(Actions.checkHabit(s, "read", today), "write", today)
        assertEquals(1, Goals.days(s, Goal.Study))
    }

    @Test fun aTimedGoalIsRaisedWithEmbersNotDays() {
        var s = keep(with(wake), "wake", 30, LocalTime.of(7, 0))
        assertEquals("days alone do not level it", 1, Goals.level(s, Goal.Sleep))
        val tower = Goals.building(s, Goal.Sleep)!!
        val cost = Kind.BellTower.levels[1].cost.embers
        assertNull(Actions.upgrade(s.copy(store = s.store.copy(embers = cost - 1)), tower.id, 0L))
        s = Actions.upgrade(s.copy(store = s.store.copy(embers = cost + 90)), tower.id, 0L)!!
        assertEquals("instant, no builder", 2, Goals.level(s, Goal.Sleep))
        assertEquals(90, s.store.embers)
        assertTrue(s.sites.isEmpty())
        assertNull("level 3 waits for a harder version", Actions.upgrade(s, s.buildings.first { it.kind == Kind.BellTower }.id, 0L))
    }

    @Test fun aDeletedTimedHabitKeepsTheLevelAndCountsDaysFromZero() {
        var s = keep(with(wake, wake.copy(id = "early", name = "Lights on", window = null)), "early", 5)
        val tower = Goals.building(s, Goal.Sleep)!!
        s = Actions.upgrade(s.copy(store = s.store + Stock(embers = 36)), tower.id, 0L)!!
        s = Actions.deleteHabit(s, "wake")
        assertEquals(2, Goals.level(s, Goal.Sleep))
        assertEquals(0, Goals.days(s, Goal.Sleep))
        s = s.copy(goals = s.goals + (Goal.Sleep to s.goals.getValue(Goal.Sleep).copy(raised = 1)))
        s = (1..Goals.DAYS[2]).fold(s) { acc, i -> Actions.checkHabit(acc, "early", today.plusDays(i.toLong())) }
        assertEquals(3, Goals.level(s, Goal.Sleep))
    }

    @Test fun aGoalWithoutHabitsKeepsItsBuilding() {
        val s = Actions.deleteHabit(keep(with(read), "read", 8), "read")
        assertEquals(2, Goals.level(s, Goal.Study))
    }

    @Test fun theHearthWaitsForEveryLiveGoalBuilding() {
        var s = with(read).copy(activeDays = (0L..20L).map { today.minusDays(it) }.toSet(), store = Stock(9999, 9999, 9999, 9999))
        val hall = s.buildings.first { it.kind == Kind.Hall }
        s = Actions.upgrade(s, hall.id, 0L)!!.let { Actions.finishAll(it, 0L) }
        assertEquals("level 1 is enough for Hearth 2", 2, Village.hearth(s))
        assertEquals("Needs the scriptorium at level 2", Village.blockedUpgrade(s, s.buildings.first { it.kind == Kind.Hall }))
        s = keep(s, "read", Goals.DAYS[1])
        assertNull(Village.blockedUpgrade(s, s.buildings.first { it.kind == Kind.Hall }))
    }

    @Test fun aGoalWithNoHabitDoesNotGateTheHearth() {
        val s = Actions.deleteHabit(with(read), "read").copy(activeDays = (0L..20L).map { today.minusDays(it) }.toSet())
        val hall = s.buildings.first { it.kind == Kind.Hall }.copy(level = 2)
        assertNull(Goals.blockedHearth(s.copy(buildings = s.buildings.map { if (it.kind == Kind.Hall) hall else it }), 3))
    }

    @Test fun theHearthAsksNoMoreThanAGoalBuildingsCap() {
        val active = (0L..60L).map { today.minusDays(it) }.toSet()
        val base = keep(with(read), "read", Goals.DAYS[2]).copy(activeDays = active)
        assertEquals("the scriptorium stops at its cap", Goals.BASE_CAP, Goals.level(base, Goal.Study))
        val hall = base.buildings.first { it.kind == Kind.Hall }.copy(level = 3)
        val s = base.copy(buildings = base.buildings.map { if (it.kind == Kind.Hall) hall else it })
        assertNull("declining the harder habit does not block Flame", Goals.blockedHearth(s, 4))
        val raised = s.copy(goals = s.goals + (Goal.Study to s.goals.getValue(Goal.Study).copy(raised = 1)))
        assertEquals("Needs the scriptorium at level 3", Goals.blockedHearth(raised, 4))
    }

    @Test fun theScriptoriumYieldsFood() {
        val s = with(read)
        assertEquals(Village.dailyYield(Start.village()).food + 4, Village.dailyYield(s).food)
    }

    @Test fun theStandingStoneRaisesEveryYield() {
        val farm = Building(50, Kind.Farm, 3, 2, 2)
        val plain = Start.village().copy(buildings = Start.village().buildings + farm)
        val stone = Actions.saveHabit(plain, Habit("tidy", "Tidy", goal = Goal.Other))
        assertEquals(30, Village.dailyYield(plain).food)
        assertEquals(31, Village.dailyYield(stone).food)
    }

    @Test fun theTrainingYardGivesTroopsHealth() {
        val s = with(Habit("run", "Run", goal = Goal.Exercise))
        assertEquals(1.05f, Goals.toughness(s))
        val b = Battle(emptyList(), emptyList(), mapOf(Troop.Warden to 1), toughness = Goals.toughness(s), field = 16)
        b.deploy(Troop.Warden, 1f, 1f)
        assertEquals((UnitKind.Warden.hp * 1.05f).toInt(), b.fighters.single().maxHp)
    }

    @Test fun theBellRingsWhenTheWakeHabitIsKeptAndSpeedsBuilders() {
        val hour = 3_600_000L
        var s = with(wake.copy(window = null))
        s = s.copy(sites = listOf(Construction(90, Kind.Farm, 1, 3, 3, 10 * hour)), clock = 0L)
        s = Actions.checkHabit(s, "wake", today, null, now = 0L)
        assertEquals(0L, s.bellAt)
        val after = Actions.advance(s, 2 * hour)
        // One hour at 1.5x and one at 1x.
        assertEquals(10 * hour - (hour * 3 / 2 + hour), after.sites.single().left)
    }

    @Test fun focusAndBellDoNotAddUp() {
        val hour = 3_600_000L
        val s = with(wake.copy(window = null)).let { Actions.checkHabit(it, "wake", today, null, now = 0L) }
            .copy(sites = listOf(Construction(90, Kind.Farm, 1, 3, 3, 10 * hour)), clock = 0L, focus = FocusSession(60, 0L))
        assertEquals(10 * hour - 5 * hour, Actions.advance(s, hour).sites.single().left)
    }

    @Test fun goalsSurviveASave() {
        val s = keep(with(read, wake), "read", 3)
        assertEquals(s, Save.decode(Save.encode(s)))
        assertTrue(Save.encode(s).contains("\"Study\""))
    }

    @Test fun aRoutinePlayerClimbsAsFastAsAPlainOne() {
        var s = Playthrough.routineStart()
        var d = LocalDate.of(2026, 1, 1)
        val reached = mutableMapOf<Int, Int>()
        for (day in 1..40) {
            s = Playthrough.day(s, d)
            reached.putIfAbsent(Village.hearth(s), day)
            d = d.plusDays(1)
        }
        println("routine: hearth levels on days $reached; bell ${Goals.level(s, Goal.Sleep)}, scriptorium ${Goals.level(s, Goal.Study)}, embers ${s.store.embers}")
        assertTrue("Hearth 2 on day ${reached[2]}", (reached[2] ?: 99) <= 9)
        assertTrue("Hearth 3 on day ${reached[3]}", (reached[3] ?: 99) <= 19)
        assertEquals(3, Goals.level(s, Goal.Sleep))
        assertEquals(3, Goals.level(s, Goal.Study))
    }
}
