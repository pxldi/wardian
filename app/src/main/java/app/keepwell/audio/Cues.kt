package app.keepwell.audio

import app.keepwell.core.Battle
import app.keepwell.core.BattleEvent
import app.keepwell.core.Res
import app.keepwell.core.UnitKind

/** Which music, beds and effects fit what the game shows. Pure, so the choices are tested on the JVM. */
object Cues {
    /** A boss on the field sets the music; otherwise the side the owner is on does. */
    fun battleMood(b: Battle, defence: Boolean): Mood = when {
        b.fighters.any { it.kind == UnitKind.BlightKing } -> Mood.BlightKing
        b.fighters.any { it.kind == UnitKind.MireMother } -> Mood.MireMother
        defence -> Mood.Defence
        else -> Mood.Attack
    }

    /** The beds under [mood] at [hour]: birds by day and crickets from 21:00, the Hearth's fire and the forge in the village. */
    fun beds(mood: Mood?, hour: Int, forge: Boolean): Set<Ambience> {
        val day = if (hour in 6..20) Ambience.Day else Ambience.Night
        return when (mood) {
            Mood.Village, Mood.Welcome -> setOfNotNull(day, Ambience.Fire, Ambience.Forge.takeIf { forge })
            Mood.Map -> setOf(Ambience.Wind)
            else -> emptySet()
        }
    }

    /** The effect for one battle event, or null for one that stays quiet. */
    fun battle(e: BattleEvent): Sfx? = when (e) {
        is BattleEvent.Shot -> when {
            e.mortar -> Sfx.Mortar
            e.tower -> Sfx.TowerShot
            (e.by?.web ?: 0f) > 0f -> Sfx.SpellWeb
            else -> Sfx.ArrowShot
        }
        is BattleEvent.Blow -> when (val k = e.by) {
            // A mortar's landing: the shot already boomed.
            null -> null
            else -> if (e.wall && k.rams) Sfx.RamWall else if (k in BLADES) Sfx.SwordHit else Sfx.BlowThud
        }
        is BattleEvent.Heal -> Sfx.SpellHeal
        is BattleEvent.Fell -> Sfx.UnitFall
        is BattleEvent.Razed -> Sfx.Collapse
    }

    /** Fighters that strike with an edge; the rest hit with clay, stone, claws or fists. */
    private val BLADES = setOf(UnitKind.Bandit, UnitKind.Knight, UnitKind.BlightKing)

    /** The sound of a resource coming in. */
    fun income(r: Res): Sfx = when (r) {
        Res.Timber -> Sfx.Timber
        else -> Sfx.Coins
    }
}
