package app.keepwell.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate

class EditTest {
    private val day = LocalDate.of(2026, 12, 4)
    private val read = Habit("read", "Read", doneOn = setOf(day))
    private val tax = Task("tax", "Tax letter", listOf(Step("Open it", done = true), Step("Post it")))
    private val base = GameState(store = Stock(timber = 50, embers = 30), habits = listOf(read), tasks = listOf(tax))

    @Test fun addingAHabitTrimsItsName() {
        val s = Actions.saveHabit(base, Habit("run", "  Run ", Schedule.TimesPerWeek(3)))
        assertEquals(listOf("Read", "Run"), s.habits.map { it.name })
    }

    @Test fun editingAHabitKeepsItsHistory() {
        val s = Actions.saveHabit(base, Habit("read", "Read more", Schedule.TimesPerWeek(5), null))
        val h = s.habits.single()
        assertEquals("Read more", h.name)
        assertEquals(Schedule.TimesPerWeek(5), h.schedule)
        assertEquals(setOf(day), h.doneOn)
    }

    @Test fun deletingAHabitKeepsWhatItEarned() {
        val s = Actions.deleteHabit(base, "read")
        assertEquals(emptyList<Habit>(), s.habits)
        assertEquals(Stock(timber = 50, embers = 30), s.store)
    }

    @Test fun savingATaskDropsBlankStepsAndKeepsDoneOnes() {
        val s = Actions.saveTask(base, tax.copy(steps = tax.steps + Step("  ") + Step(" Pay ")))
        assertEquals(listOf(Step("Open it", true), Step("Post it"), Step("Pay")), s.tasks.single().steps)
    }

    @Test fun aTaskWithoutNameOrStepsIsNotSaved() {
        assertSame(base, Actions.saveTask(base, Task("new", " ", listOf(Step("a")))))
        assertSame(base, Actions.saveTask(base, Task("new", "Call", listOf(Step(" ")))))
    }

    @Test fun pinningMakesATaskTheNowTask() {
        val s = Actions.saveTask(base, Task("call", "Call the bank", listOf(Step("Find the number"))))
        assertEquals(listOf("call", "tax"), Actions.pinTask(s, "call").tasks.map { it.id })
    }

    @Test fun deletingATaskKeepsTheBalance() {
        val s = Actions.deleteTask(base, "tax")
        assertEquals(emptyList<Task>(), s.tasks)
        assertEquals(Stock(timber = 50, embers = 30), s.store)
    }
}
