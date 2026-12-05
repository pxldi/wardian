package app.keepwell.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class OnboardingTest {
    private val day = LocalDate.of(2026, 12, 5)
    private val evening = LocalTime.of(18, 30)
    private val walk = Habit("walk", "Walk", yields = Res.Timber, goal = Goal.Exercise)

    /** What the game does after each action: the tour moves on for every goal met. */
    private fun act(s: GameState) = Onboarding.advance(s)

    @Test fun aNewGameStartsAtTheWelcomeWithRoomToTrain() {
        val s = Onboarding.start()
        assertEquals(Tour.Welcome, s.tour)
        assertEquals(Onboarding.START_ARMY, s.army[Troop.Warden])
        assertEquals(Start.village().buildings, s.buildings)
        assertEquals(Start.village().store, s.store)
        assertTrue(Village.used(s) < Village.space(s))
    }

    @Test fun theWholeTourPlaysThroughWithTheRealRules() {
        var s = Onboarding.next(Onboarding.start())
        assertEquals(Tour.Habit, s.tour)

        s = act(Actions.saveHabit(s, walk))
        assertEquals(Tour.Keep, s.tour)
        assertEquals(KeepStage.Open(s.habits[0]), Onboarding.keep(s, day, evening))
        assertTrue("a goal places its building", s.buildings.any { it.kind == Kind.TrainingYard })

        s = act(Actions.checkHabit(s, "walk", day, evening))
        assertEquals("the keep step waits for a tap", Tour.Keep, s.tour)
        val kept = Onboarding.keep(s, day, evening) as KeepStage.Kept
        assertEquals(Rules.HABIT_BASE, kept.amount)
        assertEquals(Start.village().store.timber + Rules.HABIT_BASE, s.store.timber)

        s = Onboarding.next(s)
        assertEquals(Tour.Build, s.tour)
        val spot = Village.freeSpot(s, Onboarding.BUILD)!!
        val t0 = 1_000_000L
        s = act(Onboarding.quick(Actions.build(s, Onboarding.BUILD, spot.first, spot.second, t0)!!))
        val site = s.sites.single()
        assertEquals(Onboarding.QUICK_MS, site.left)
        assertEquals("the bar starts empty", 0f, site.progress, 0.001f)
        assertEquals(Tour.Build, s.tour)
        s = act(Actions.advance(s, t0 + Onboarding.QUICK_MS))
        assertEquals(1, Village.level(s, Kind.Barracks))
        assertEquals(Tour.Fight, s.tour)

        assertEquals(FightStage.Train(2), Onboarding.fight(s))
        s = act(Actions.train(s, Troop.Warden)!!)
        assertEquals(FightStage.Train(1), Onboarding.fight(s))
        s = act(Actions.train(s, Troop.Warden)!!)
        assertEquals(FightStage.Attack, Onboarding.fight(s))

        val den = Campaign.target(Onboarding.TARGET)!!
        val r = attack(den, s.army)
        assertTrue("$r", r.stars > 0)
        s = act(Actions.settleRaid(s, den.id, r))
        assertEquals(Tour.Farewell, s.tour)

        s = Onboarding.next(s)
        assertEquals(Tour.Done, s.tour)
        assertEquals("finishing the tour gives nothing back", 0, s.army[Troop.Warden] ?: 0)
    }

    @Test fun skippingTheHabitStepPassesOverTheKeep() {
        val s = Onboarding.next(Onboarding.next(Onboarding.start()))
        assertEquals(Tour.Build, s.tour)
    }

    @Test fun skippingTheBuildWhenTheWorkshopStandsGoesToTheFight() {
        val s = Onboarding.start().copy(tour = Tour.Keep, buildings = Onboarding.start().buildings + Building(9, Kind.Barracks, 1, 4, 4))
        assertEquals(Tour.Fight, Onboarding.next(s).tour)
    }

    @Test fun everyStepCanBeSkippedToTheEnd() {
        var s = Onboarding.start()
        val seen = mutableListOf(s.tour)
        while (s.tour != Tour.Done) { s = Onboarding.next(s); seen += s.tour }
        assertEquals(Tour.Done, seen.last())
        assertTrue(seen.size <= Tour.entries.size)
    }

    @Test fun leavingBeforeTheFightGivesTheStartersBrutesBack() {
        val left = Onboarding.end(Onboarding.start())
        assertEquals(Tour.Done, left.tour)
        assertEquals(Start.village().army, left.army)
    }

    @Test fun leavingDuringTheFightGivesNothingBack() {
        val s = Onboarding.start().copy(tour = Tour.Fight)
        assertEquals(s.army, Onboarding.end(s).army)
    }

    @Test fun anEndedTourStaysEnded() {
        val s = Onboarding.end(Onboarding.start())
        assertEquals(s, Onboarding.next(s))
        assertEquals(s, Onboarding.end(s))
        assertEquals(s, Onboarding.advance(s))
    }

    @Test fun onlyTheToursWorkshopIsQuick() {
        val s = Onboarding.start().copy(tour = Tour.Build)
        val (x, z) = Village.freeSpot(s, Kind.Farm)!!
        val farm = Actions.build(s, Kind.Farm, x, z, 0L)!!
        assertEquals(farm, Onboarding.quick(farm))
        val later = Actions.build(s.copy(tour = Tour.Done), Kind.Barracks, x, z, 0L)!!
        assertEquals(later, Onboarding.quick(later))
        assertEquals(Kind.Barracks.levels[0].minutes * 60_000L, later.sites.single().total)
    }

    @Test fun aTimedHabitOutsideItsWindowSaysWhenItOpens() {
        val wake = Habit("wake", "Wake up", window = Window(LocalTime.of(7, 0)), goal = Goal.Sleep)
        val s = Actions.saveHabit(Onboarding.start().copy(tour = Tour.Habit), wake)
        val early = Onboarding.keep(s, day, LocalTime.of(5, 0)) as KeepStage.Shut
        assertEquals(LocalTime.of(6, 45), early.opens)
        assertTrue(!early.closed)
        assertTrue((Onboarding.keep(s, day, evening) as KeepStage.Shut).closed)
        assertEquals(KeepStage.Open(s.habits[0]), Onboarding.keep(s, day, LocalTime.of(7, 5)))
    }

    @Test fun theFightAsksForAWorkshopWhenNobodyCanTrain() {
        val s = Onboarding.start().copy(tour = Tour.Fight, army = emptyMap())
        assertEquals(FightStage.Workshop, Onboarding.fight(s))
        assertEquals("brutes in camp can attack without one", FightStage.Attack, Onboarding.fight(Onboarding.start()))
    }

    @Test fun aLostFightSendsThePlayerBackToTrain() {
        val s = Onboarding.start().copy(tour = Tour.Fight, army = emptyMap(), buildings = Onboarding.start().buildings + Building(9, Kind.Barracks, 1, 4, 4))
        assertEquals(FightStage.Train(Onboarding.ARMY), Onboarding.fight(s))
        assertTrue("the start's food trains a second army", s.store.covers(Troop.Warden.cost * (Onboarding.ARMY * 2 - Onboarding.START_ARMY)))
    }

    @Test fun fourBrutesTakeTheDenFromAnySide() {
        val den = Campaign.target(Onboarding.TARGET)!!
        val army = mapOf(Troop.Warden to Onboarding.ARMY)
        val sides = listOf(-1f to 8f, 17f to 8f, 8f to -1f, 8f to 17f, -1f to -1f)
        for (seed in 1L..10L) for ((x, z) in sides) {
            val b = Battle(den.sites, den.posts, army, seed = seed, field = Campaign.FIELD)
            repeat(Onboarding.ARMY) { assertTrue(b.deploy(Troop.Warden, x, z)) }
            val r = b.run()
            assertTrue("seed $seed from $x,$z: $r", r.stars > 0)
        }
    }

    @Test fun noRaidersGatherDuringTheTour() {
        val s = Actions.saveHabit(Onboarding.start().copy(tour = Tour.Keep), walk)
        assertNull(Nudges.observe(s, day, evening).nudge.day)
        assertNotNull(Nudges.observe(s.copy(tour = Tour.Done), day, evening).nudge.day)
    }

    @Test fun theStepIsSavedAndAnOldSaveNeverShowsTheTour() {
        val s = Onboarding.start().copy(tour = Tour.Build)
        assertEquals(Tour.Build, Save.decode(Save.encode(s)).tour)
        val old = """{"version":5,"state":{"habits":[],"nextId":3}}"""
        assertEquals(Tour.Done, Save.decode(old).tour)
    }

    @Test fun theStartersBringWhatTheMockupSays() {
        assertEquals(listOf("Wake up", "Walk", "Cook", "Read", "Stretch"), Onboarding.STARTERS.map { it.name })
        assertEquals(listOf(Res.Timber, Res.Timber, Res.Food, Res.Food, Res.Timber), Onboarding.STARTERS.map { it.yields })
    }
}
