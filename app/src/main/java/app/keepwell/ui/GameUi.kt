package app.keepwell.ui

import app.keepwell.core.GameState
import app.keepwell.core.Habit
import app.keepwell.core.Kind
import app.keepwell.core.Prop
import app.keepwell.core.Suggestion
import app.keepwell.core.Target
import app.keepwell.core.Task
import app.keepwell.core.Troop
import app.keepwell.core.Wall
import java.time.LocalDate
import java.time.LocalTime

/**
 * What the screens read and call. [GameViewModel] is the only real one; screenshot tests pass a
 * fake with fixed state and a fixed date, so a golden does not change from one day to the next.
 */
interface GameUi {
    val state: GameState
    val today: LocalDate
    val debug: Boolean
    /** The time of day, for timed habits' windows and the trader. */
    val timeOfDay: LocalTime
    val props: List<Prop>

    // Habits and tasks.
    val nowTask: Task?
    val startSecondsLeft: Int?
    fun checkHabit(id: String)
    fun startNow()
    fun finishStep()
    fun newId(): String
    fun saveHabit(habit: Habit)
    fun deleteHabit(id: String)
    fun saveTask(task: Task)
    fun deleteTask(id: String)
    fun pinTask(id: String)

    // A harder version of a habit, after three good weeks.
    val suggestion: Suggestion?
    var growing: String?
    fun acceptGrowth(next: Habit)
    fun declineGrowth()

    // The trader.
    fun buyOffer()

    // Building.
    var placing: Placement?
    val placeFits: Boolean
    var selected: Int?
    var wallDraft: WallDraft?
    var selectedWall: Pair<Int, Int>?
    fun beginWalls()
    fun aimWall(x: Int, z: Int)
    fun confirmWalls()
    fun upgradeWalls(walls: List<Wall>)
    fun removeWall(x: Int, z: Int)
    fun beginBuild(kind: Kind)
    fun beginMove(id: Int)
    fun aim(tileX: Int, tileZ: Int)
    fun confirmPlace()
    fun upgrade(id: Int)

    // Army and war.
    val fight: Fight?
    fun train(t: Troop)
    fun research(t: Troop)
    fun attack(t: Target)
    fun defend()
    /** True while raiders wait at the fog edge for the owner to choose. */
    val raiders: Boolean
    fun fightRaiders()
    /** The taken place whose outpost raiders try to take back today, or null. */
    val outpostRaid: Target?
    fun defendOutpost()
    fun buildOutpost(id: String)
    fun settleFight()
    fun closeFight()

    // Focus.
    var focusPlanned: Int
    val focusSecondsLeft: Int?
    val focusMinutes: Int
    fun startFocus()
    fun leaveFocus()

    // The first-run tour.
    /** On to the tour's next step: the player tapped Next or Skip. */
    fun tourNext()
    /** Leaves the tour for good. */
    fun tourEnd()

    // Debug builds only.
    fun debugSamples()
    fun debugReplayTour()
    fun debugGrant()
    fun debugAddDay()
    fun debugJump(age: Int)
}
