package app.keepwell.core

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthTest {
    private val today = LocalDate.of(2026, 12, 4)
    private fun back(vararg d: Long) = d.map { today.minusDays(it) }.toSet()
    private val threeWeeks = (1L..21L).map { today.minusDays(it) }.toSet()
    private val read = Habit("read", "Read 1 page", goal = Goal.Study, doneOn = threeWeeks)

    @Test fun threeGoodWeeksBringASuggestion() {
        assertTrue(Growth.goodWeeks(read, today))
        assertEquals("Read 5 pages", Growth.suggest(read, today)!!.next!!.name)
    }

    @Test fun threeMissesInThreeWeeksStillCount() {
        assertTrue(Growth.goodWeeks(read.copy(doneOn = threeWeeks - back(3, 9, 15)), today))
        assertFalse(Growth.goodWeeks(read.copy(doneOn = threeWeeks - back(3, 9, 15, 18)), today))
    }

    @Test fun aWeeklyHabitIsJudgedByItsOwnTarget() {
        val run = Habit("run", "Run", Schedule.TimesPerWeek(2), doneOn = back(1, 4, 8, 11, 15, 18))
        assertTrue(Growth.goodWeeks(run, today))
        assertEquals(Schedule.TimesPerWeek(3), Growth.suggest(run, today)!!.next!!.schedule)
        assertEquals(Schedule.Daily, Growth.suggest(run.copy(schedule = Schedule.TimesPerWeek(6), doneOn = threeWeeks), today)!!.next!!.schedule)
    }

    @Test fun numbersGrowInSteps() {
        assertEquals("Read 5 pages", Growth.raise("Read 1 page"))
        assertEquals("Read 15 pages", Growth.raise("Read 10 pages"))
        assertEquals("Walk 30 min", Growth.raise("Walk 20 min"))
        assertEquals("45 push-ups", Growth.raise("30 push-ups"))
        assertNull(Growth.raise("Stretch"))
    }

    @Test fun aTimedWakeUpMovesFifteenMinutesEarlier() {
        val wake = Habit("wake", "Get up", window = Window(LocalTime.of(7, 0)), goal = Goal.Sleep, doneOn = threeWeeks)
        val next = Growth.suggest(wake, today)!!.next!!
        assertEquals(LocalTime.of(6, 45), next.window!!.at)
    }

    @Test fun withoutANumberTheOwnerSaysHow() {
        val s = Growth.suggest(Habit("tidy", "Tidy", doneOn = threeWeeks), today)!!
        assertNull(s.next)
    }

    @Test fun yesPaysEmbersAndRaisesTheGoalCap() {
        var s = Actions.saveHabit(Start.village(), read.copy(doneOn = emptySet()))
        s = s.copy(habits = s.habits.map { it.copy(doneOn = threeWeeks) }, goals = mapOf(Goal.Study to GoalDays(kept = 25)))
        s = Goals.levelUp(s)
        assertEquals(2, Goals.level(s, Goal.Study))
        val after = Growth.accept(s, "read", today, Growth.suggest(s.habits.single(), today)!!.next!!)
        assertEquals(s.store.embers + Growth.EMBERS, after.store.embers)
        assertEquals(3, Goals.cap(after, Goal.Study))
        assertEquals("25 days kept already earn level 3", 3, Goals.level(after, Goal.Study))
        val h = after.habits.single()
        assertEquals("Read 5 pages", h.name)
        assertEquals("the history stays", threeWeeks, h.doneOn)
        assertEquals(1, h.grown)
    }

    @Test fun noCostsNothingAndWaitsThreeWeeks() {
        val s = Start.village().copy(habits = listOf(read))
        val after = Growth.decline(s, "read", today)
        assertEquals(s.store, after.store)
        assertEquals(s.habits.single().name, after.habits.single().name)
        assertNull(Growth.suggest(after.habits.single(), today.plusDays(20)))
        val later = after.habits.single().copy(doneOn = (1L..21L).map { today.plusDays(21).minusDays(it) }.toSet())
        assertNotNull(Growth.suggest(later, today.plusDays(21)))
    }

    @Test fun anEditKeepsTheGrowthHistory() {
        val s = Growth.accept(Start.village().copy(habits = listOf(read)), "read", today, read.copy(name = "Read 5 pages"))
        val edited = Actions.saveHabit(s, Habit("read", "Read 6 pages", goal = Goal.Study))
        assertEquals(1, edited.habits.single().grown)
        assertEquals(today, edited.habits.single().askedOn)
    }

    @Test fun growthSurvivesASave() {
        val s = Growth.accept(Start.village().copy(habits = listOf(read)), "read", today, read.copy(name = "Read 5 pages"))
        assertEquals(s, Save.decode(Save.encode(s)))
    }
}
