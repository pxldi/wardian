package app.keepwell.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlaythroughTest {
    /** Saves the state for screenshots of the art: push build/showcase/<name>.json as files/keepwell.json. */
    private fun showcase(name: String, s: GameState) {
        java.io.File("build/showcase").apply { mkdirs() }.resolve("$name.json").writeText(Save.encode(s))
    }

    @Test fun somethingMeaningfulHappensEveryDayOrTwo() {
        var s = Playthrough.start()
        var d = LocalDate.of(2026, 1, 1)
        val days = mutableListOf<List<String>>()
        var flame: Int? = null
        var blaze: Int? = null
        // The run covers Blaze, the second drop: it ends three weeks after the Hearth reaches it.
        while (days.size < 250 && (blaze == null || days.size < blaze + BLAZE_RUN)) {
            val before = s
            s = Playthrough.day(s, d)
            days += Playthrough.events(before, s)
            if (flame == null && Village.hearth(s) >= 4) flame = days.size
            if (blaze == null && Village.hearth(s) >= 5) blaze = days.size
            d = d.plusDays(1)
        }
        days.forEachIndexed { i, e -> println("day ${i + 1}: " + if (e.isEmpty()) "-" else e.joinToString(", ")) }
        // The longest run of days with nothing, in each stretch of the game.
        fun gap(from: Int, to: Int): Int {
            var worst = 0
            var run = 0
            for (i in from until minOf(to, days.size)) { if (days[i].isEmpty()) run++ else run = 0; worst = maxOf(worst, run) }
            return worst
        }
        val f = flame ?: days.size
        val b = blaze ?: days.size
        // Blaze's content runs out on the last day anything happens; the next drop has to land by then.
        val last = days.indexOfLast { it.isNotEmpty() } + 1
        println("longest quiet stretch: first 2 weeks ${gap(0, 14)}, to Flame ${gap(14, f)}, Flame to Blaze ${gap(f, b)}, Blaze ${gap(b, last)}")
        println("Blaze on day $b; its content lasts until day $last, ${last - b} days")
        assertTrue("first two weeks", gap(0, 14) <= 1)
        assertTrue("up to Flame", gap(14, f) <= 2)
        assertTrue("Flame to Blaze", gap(f, b) <= 3)
        assertTrue("Blaze, while its content lasts", gap(b, last) <= 3)
        assertTrue("Blaze's content lasts two weeks or more: ${last - b} days", last - b >= 14)
    }

    @Test fun aPlainPlayerWinsTheCampaign() {
        var s = Playthrough.start()
        var d = LocalDate.of(2026, 1, 1)
        val log = mutableListOf<String>()
        var days = 0
        val ageDay = mutableMapOf<Int, Int>()
        val takenDay = mutableMapOf<String, Int>()
        while (days < 250 && (ageDay[5] == null || days < ageDay[5]!! + BLAZE_RUN)) {
            s = Playthrough.day(s, d, log)
            days++
            for (id in s.taken) takenDay.putIfAbsent(id, days)
            if (ageDay.putIfAbsent(Village.hearth(s), days) == null) showcase("hearth${Village.hearth(s)}", s)
            d = d.plusDays(1)
        }
        showcase("end", s)
        log.forEach(::println)
        println("hearth levels reached on days $ageDay; places taken on days $takenDay; store ${s.store}; army ${s.army}; levels ${s.troopLevels}")
        println("buildings: " + s.buildings.groupBy { it.kind }.map { (k, v) -> "$k x${v.size} L${v.maxOf { it.level }}" })
        assertTrue("the Mire Mother's nest taken", "nest" in s.taken)
        println("outposts ${s.outposts}")
        val varn = takenDay["varn"]!!
        // Pacing targets from docs/CONTENT.md: Kindling on day 7, Ember on day 19.
        assertTrue("Hearth 2 on day ${ageDay[2]}", ageDay[2]!! in 6..9)
        assertTrue("Hearth 3 on day ${ageDay[3]}", ageDay[3]!! in 18..21)
        assertTrue("Varn and the Blight King fell on day $varn", varn in 40..52)
        // The plain player raises the Hearth to Flame after Varn; the marsh takes about three weeks, one drop.
        assertTrue("Hearth 4 on day ${ageDay[4]}", ageDay[4]!! in varn + 1..varn + 7)
        val nest = takenDay["nest"]!!
        assertTrue("the Mire Mother fell on day $nest", nest in ageDay[4]!! + 17..ageDay[4]!! + 27)
        // Blaze comes a few days after the nest: the Hearth waits for its active days, not for stock.
        assertTrue("Hearth 5 on day ${ageDay[5]}", ageDay[5]!! in nest + 1..nest + 6)
        assertTrue("an outpost built in the Blaze weeks", s.outposts.isNotEmpty())
        assertTrue("an ember mortar stands", s.buildings.any { it.kind == Kind.Mortar })
        assertTrue("stone rams researched", Village.troopLevel(s, Troop.Ram) > 1)
        for (k in listOf(Kind.Farm, Kind.Lumber)) assertTrue("$k at level 4", Village.level(s, k) == 4)
    }

    private companion object {
        /** Days the run goes on after Blaze: about one drop. */
        const val BLAZE_RUN = 21
    }
}
