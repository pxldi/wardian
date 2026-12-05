package app.keepwell.core

import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimedHabitTest {
    private val today = LocalDate.of(2026, 12, 4)
    private val seven = Window(LocalTime.of(7, 0))
    private fun t(h: Int, m: Int) = LocalTime.of(h, m)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()
    private val wake = Habit("wake", "Get up", window = seven, yields = Res.Food)
    private fun state(vararg habits: Habit) = Start.village().copy(habits = habits.toList(), store = Stock(food = 200, timber = 400))

    @Test fun theWindowRunsFromEarlyToLate() {
        assertEquals(t(6, 45), seven.opens)
        assertEquals(t(7, 15), seven.closes)
        assertTrue(seven.contains(t(6, 45)))
        assertTrue(seven.contains(t(7, 15)))
        assertFalse(seven.contains(t(6, 44)))
        assertFalse(seven.contains(t(7, 16)))
    }

    @Test fun aTimedHabitTicksOnlyInsideItsWindow() {
        val s = state(wake)
        assertEquals(s, Actions.checkHabit(s, "wake", today, t(6, 30)))
        assertEquals(s, Actions.checkHabit(s, "wake", today, t(7, 20)))
        assertEquals("a tick without a time cannot keep a timed habit", s, Actions.checkHabit(s, "wake", today))
        assertTrue(today in Actions.checkHabit(s, "wake", today, t(7, 5)).habits.single().doneOn)
    }

    @Test fun anUntimedHabitTicksAtAnyTime() {
        val s = state(Habit("read", "Read"))
        assertTrue(today in Actions.checkHabit(s, "read", today, t(23, 50)).habits.single().doneOn)
        assertTrue(today in Actions.checkHabit(s, "read", today).habits.single().doneOn)
    }

    /** Default 1: a missed window counts as a missed day for momentum. */
    @Test fun aMissedWindowIsAMissedDayForMomentum() {
        val kept = state(wake.copy(doneOn = days(2, 3, 4)))
        val late = Actions.checkHabit(kept, "wake", today.minusDays(1), t(9, 0))
        val tomorrow = Rules.momentum(late.habits.single(), today)
        assertEquals(Rules.momentum(kept.habits.single(), today), tomorrow)
        assertEquals(3, tomorrow)
    }

    /** Default 3: the comeback bonus applies as usual after a missed window. */
    @Test fun theComebackBonusComesAfterAMissedWindow() {
        val s = state(wake.copy(doneOn = days(2, 3)))
        val after = Actions.checkHabit(s, "wake", today, t(7, 0))
        assertEquals(Rules.HABIT_BASE + 2 + Rules.COMEBACK_BONUS, after.store.food - s.store.food - Village.dailyYield(s).food)
    }

    @Test fun aWindowIsTrimmedToTheDay() {
        val s = Actions.saveHabit(GameState(), Habit("late", "Lights out", window = Window(t(23, 50), 15, 30)))
        val w = s.habits.single().window!!
        assertEquals(t(23, 35), w.opens)
        assertEquals(t(23, 59), w.closes)
        assertEquals(t(0, 0), Window(t(0, 5), 15, 15).fitted().opens)
    }

    @Test fun aReminderAfterTheWindowStaysQuiet() {
        val h = wake.copy(remindAt = t(6, 45))
        assertTrue(Rules.shouldRemind(h, today, t(6, 45)))
        assertFalse(Rules.shouldRemind(h, today, t(7, 30)))
    }

    @Test fun theWindowSurvivesASave() {
        val s = Actions.saveHabit(GameState(), wake)
        assertEquals(s, Save.decode(Save.encode(s)))
        assertTrue(Save.encode(s).contains("\"at\":\"07:00\""))
    }

    @Test fun anOldSaveHasNoWindows() {
        val s = Save.decode("""{"version":4,"state":{"habits":[{"id":"a","name":"Read"}],"store":{"food":5}}}""")
        assertNull(s.habits.single().window)
        assertEquals(Stock(food = 5), s.store)
        assertEquals(Trade(), s.trade)
    }

    @Test fun anOldDaysEmberSaleStillLoads() {
        val s = Save.decode("""{"version":5,"state":{"trade":{"day":"2026-12-04","embers":3,"offer":true}}}""")
        assertEquals(Trade(today, offer = true), s.trade)
    }

    @Test fun aTimedHabitKeptInItsWindowPaysEmbers() {
        val untimed = Actions.checkHabit(state(wake.copy(window = null)), "wake", today, t(7, 0))
        val timed = Actions.checkHabit(state(wake), "wake", today, t(7, 0))
        assertEquals(untimed.store.food, timed.store.food)
        assertEquals(untimed.store.embers + Rules.TIMED_EMBERS, timed.store.embers)
    }

    @Test fun twoTimedHabitsPayTwice() {
        val s = state(wake, Habit("walk", "Walk", window = Window(t(7, 0))))
        val one = Actions.checkHabit(s, "wake", today, t(7, 0))
        val both = Actions.checkHabit(one, "walk", today, t(7, 0))
        assertEquals(one.store.embers + Rules.TIMED_EMBERS, both.store.embers)
    }

    // The trader.

    @Test fun theCartStandsWhileAWindowIsOpenAndALittleAfter() {
        val s = state(wake)
        assertFalse(Trader.here(s, t(6, 44)))
        assertTrue(Trader.here(s, t(6, 45)))
        assertTrue(Trader.here(s, t(7, 15).plusMinutes(Trader.STAYS.toLong())))
        assertFalse(Trader.here(s, t(7, 16).plusMinutes(Trader.STAYS.toLong())))
        assertFalse("no timed habit, no cart", Trader.here(state(Habit("read", "Read")), t(7, 0)))
    }

    @Test fun aLateWindowDoesNotWrapPastMidnight() {
        val s = state(Habit("bed", "In bed", window = Window(t(23, 40), 10, 19)))
        assertTrue(Trader.here(s, t(23, 59)))
        assertFalse(Trader.here(s, t(0, 5)))
    }

    @Test fun theCartShowsAsAPropByTheHearth() {
        val s = state(wake)
        assertTrue(Props.of(s, today, t(6, 0)).isEmpty())
        val p = Props.of(s, today, t(7, 0)).single()
        assertEquals(Trader.MODEL, p.model)
        val hall = s.buildings.first { it.kind == Kind.Hall }
        assertTrue("next to the hearth", p.x in hall.x - 1f..hall.x + 4f && p.z in hall.z - 2f..hall.z + 5f)
        assertTrue("on free ground", Village.fits(s, 1, p.x.toInt(), p.z.toInt()))
    }

    @Test fun theOfferRotatesByDay() {
        val week = (0L until Offer.entries.size).map { Trader.offer(today.plusDays(it)) }.toSet()
        assertEquals(Offer.entries.toSet(), week)
        assertEquals(Trader.offer(today), Trader.offer(today.plusDays(Offer.entries.size.toLong())))
    }

    private fun dayWith(o: Offer): LocalDate = generateSequence(today) { it.plusDays(1) }.first { Trader.offer(it) == o }

    @Test fun eachOfferGivesWhatItSays() {
        for (o in Offer.entries) {
            val d = dayWith(o)
            val s = state(wake).copy(sites = listOf(Construction(9, Kind.Farm, 1, 12, 12, 90 * 60_000L)), clock = 0L, army = emptyMap())
            val after = Trader.buyOffer(s, d, t(7, 0), now = 0L)
            assertNotNull("$o", after)
            after!!
            when (o) {
                Offer.Brute -> assertEquals((s.army[Troop.Warden] ?: 0) + 1, after.army[Troop.Warden])
                Offer.Iron -> assertEquals(s.store.iron + 5, after.store.iron)
                Offer.Grain -> assertEquals(s.store.food + 20, after.store.food)
                Offer.BuildersHour -> assertEquals(30 * 60_000L, after.sites.single().left)
            }
            assertNull("one a day", Trader.buyOffer(after, d, t(7, 0), now = 0L))
        }
    }

    @Test fun aBuildersHourFinishesASiteWithLessToGo() {
        val d = dayWith(Offer.BuildersHour)
        val s = state(wake).copy(sites = listOf(Construction(9, Kind.Farm, 1, 12, 12, 10 * 60_000L)))
        val after = Trader.buyOffer(s, d, t(7, 0), now = 0L)!!
        assertTrue(after.sites.isEmpty())
        assertTrue(after.buildings.any { it.id == 9 && it.kind == Kind.Farm })
    }

    @Test fun aBruteNeedsRoomInCamp() {
        val d = dayWith(Offer.Brute)
        assertEquals("No room in camp", Trader.blockedOffer(state(wake), d, t(7, 0)))
    }

    @Test fun theOfferDoesNotNeedTheHabitKept() {
        val d = dayWith(Offer.Iron)
        assertNotNull(Trader.buyOffer(state(wake), d, t(7, 0), now = 0L))
        assertNull("but it needs the cart", Trader.buyOffer(state(wake), d, t(12, 0), now = 0L))
    }

    @Test fun theCartHasAModel() {
        val missing = Props.models().filterNot { File("src/main/assets/models/$it.glb").exists() }
        assertTrue("missing: $missing", missing.isEmpty())
    }
}
