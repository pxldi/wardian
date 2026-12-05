package app.keepwell.core

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightWatchTest {
    private val today = LocalDate.of(2026, 12, 4)
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)
    private val bed = Habit("bed", "In bed by 23:00", window = Window(t(23)), yields = Res.Food)
    private val wake = Habit("wake", "Get up", window = Window(t(7)))
    private fun state(vararg habits: Habit) = Start.village().copy(habits = habits.toList())

    @Test fun anEveningTargetMakesABedtimeHabit() {
        assertTrue(NightWatch.bedtime(bed))
        assertTrue(NightWatch.bedtime(bed.copy(window = Window(t(20)))))
        assertFalse(NightWatch.bedtime(bed.copy(window = Window(t(19, 59)))))
        assertFalse(NightWatch.bedtime(wake))
        assertFalse("an untimed habit is never a bedtime habit", NightWatch.bedtime(Habit("read", "Read")))
    }

    @Test fun keepingItInItsWindowSetsTheWatch() {
        val s = Actions.checkHabit(state(bed), "bed", today, t(22, 50))
        assertEquals(Watch(on = today, wisp = true), s.watch)
    }

    @Test fun aMissedWindowBringsNoWispsAndIsAMissedDay() {
        val s = state(bed.copy(doneOn = setOf(today.minusDays(2), today.minusDays(3))))
        val late = Actions.checkHabit(s, "bed", today.minusDays(1), t(23, 30))
        assertEquals(Watch(), late.watch)
        assertEquals("the missed night counts as missed for momentum", 2, Rules.momentum(late.habits.single(), today))
    }

    @Test fun otherTimedHabitsDoNotSetTheWatch() {
        val s = Actions.checkHabit(state(wake), "wake", today, t(7, 5))
        assertEquals(Watch(), s.watch)
    }

    @Test fun aWindowPastMidnightEndsAt2359() {
        val late = bed.copy(window = Window(t(23, 50), early = 30, late = 30)).let { it.copy(window = it.window!!.fitted()) }
        assertEquals(t(23, 59), late.window!!.closes)
        val s = Actions.checkHabit(state(late), "bed", today, t(23, 59))
        assertTrue(s.watch.wisp)
        assertEquals("past midnight is the next day, outside the window", state(late), Actions.checkHabit(state(late), "bed", today.plusDays(1), t(0, 10)))
    }

    @Test fun theWispsGuardUntilDawn() {
        val s = Actions.checkHabit(state(bed), "bed", today, t(23))
        assertEquals(NightWatch.GUARDS, NightWatch.props(s, today, t(23, 5)).size)
        assertTrue(NightWatch.props(s, today, t(23, 5)).all { it.model == "lantern_wisp" })
        assertTrue(NightWatch.watching(s, today.plusDays(1), t(6, 59)))
        assertFalse(NightWatch.watching(s, today.plusDays(1), t(7)))
        assertTrue(Props.of(s, today, t(23, 5)).any { it.model == NightWatch.MODEL })
    }

    @Test fun theNextDefenceStartsWithAFreeWisp() {
        val s = Actions.checkHabit(state(bed), "bed", today, t(23))
        val wisps = Campaign.defence(s, seed = 1).fighters.count { it.side == Side.Defend && it.kind == UnitKind.Wisp }
        assertEquals(1, wisps)
        val none = Campaign.defence(state(bed), seed = 1).fighters.count { it.kind == UnitKind.Wisp }
        assertEquals(0, none)
    }

    @Test fun theWispJoinsOneDefenceOnly() {
        val s = Actions.checkHabit(state(bed), "bed", today, t(23))
        val tomorrow = today.plusDays(1)
        val after = Actions.settleDefence(s, tomorrow, held = false)
        assertFalse("lost or held, the wisp has had its turn", after.watch.wisp)
        assertEquals(today, after.watch.on)
        assertEquals(0, Campaign.defence(after, seed = 1).fighters.count { it.kind == UnitKind.Wisp })
    }

    @Test fun theRaidersAtTheFogEdgeAlsoMeetTheWisp() {
        val s = Actions.checkHabit(state(bed, Habit("read", "Read")), "bed", today.minusDays(1), t(23))
        val gathered = Nudges.observe(s, today, t(12))
        assertEquals(1, Nudges.battle(gathered, seed = 1).fighters.count { it.side == Side.Defend && it.kind == UnitKind.Wisp })
        assertFalse(Nudges.settle(gathered, today, held = true).watch.wisp)
        assertFalse(Nudges.settle(gathered, today, held = false).watch.wisp)
    }

    @Test fun theWatchSurvivesASave() {
        val s = Actions.checkHabit(state(bed), "bed", today, t(23))
        assertEquals(s.watch, Save.decode(Save.encode(s)).watch)
    }
}
