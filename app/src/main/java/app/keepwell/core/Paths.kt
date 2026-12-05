package app.keepwell.core

import java.util.PriorityQueue

/**
 * Dirt paths from every building's door to the hearth's. They follow the layout and are never
 * saved: each path is the cheapest walk over free tiles, and a tile that already carries a path costs
 * less, so later paths join earlier ones and the whole thing grows like a tree from the hall.
 */
object Paths {
    /** What a step onto a tile that already has a path costs, against 1 for open grass. */
    private const val SHARED = 0.35f

    /** The tile in front of [b]'s door. Doors face +z. */
    fun door(b: Building): Pair<Int, Int> = b.x + (b.kind.size - 1) / 2 to b.z + b.kind.size

    /** Every tile a building, a building site or a wall stands on. */
    fun blocked(s: GameState): Set<Pair<Int, Int>> = buildSet {
        for (b in s.buildings) addAll(square(b.x, b.z, b.kind.size))
        for (c in s.sites) if (!c.upgrade) addAll(square(c.x, c.z, c.kind.size))
        for (w in s.walls) add(w.x to w.z)
    }

    private fun square(x: Int, z: Int, n: Int) = (x until x + n).flatMap { i -> (z until z + n).map { i to it } }

    fun tiles(s: GameState): Set<Pair<Int, Int>> {
        val hall = s.buildings.firstOrNull { it.kind == Kind.Hall } ?: return emptySet()
        val blocked = blocked(s)
        val start = door(hall)
        if (start in blocked || !inside(start)) return emptySet()
        val laid = mutableSetOf(start)
        val others = s.buildings.filter { it.kind != Kind.Hall }
            .sortedBy { val (x, z) = door(it); (x - start.first) * (x - start.first) + (z - start.second) * (z - start.second) }
        for (b in others) {
            val goal = door(b)
            if (goal in blocked || !inside(goal)) continue
            walk(goal, laid, blocked)?.let { laid += it }
        }
        return laid
    }

    private fun inside(t: Pair<Int, Int>) = t.first in 0 until Village.SIZE && t.second in 0 until Village.SIZE

    /** The cheapest walk from [from] to any tile of [laid], or null when walls or buildings cut it off. */
    private fun walk(from: Pair<Int, Int>, laid: Set<Pair<Int, Int>>, blocked: Set<Pair<Int, Int>>): List<Pair<Int, Int>>? {
        if (from in laid) return emptyList()
        val cost = HashMap<Pair<Int, Int>, Float>()
        val back = HashMap<Pair<Int, Int>, Pair<Int, Int>>()
        val open = PriorityQueue<Pair<Float, Pair<Int, Int>>>(compareBy { it.first })
        cost[from] = 0f
        open += 0f to from
        while (open.isNotEmpty()) {
            val (c, t) = open.poll()
            if (c > (cost[t] ?: Float.MAX_VALUE)) continue
            if (t in laid) {
                val path = mutableListOf<Pair<Int, Int>>()
                var at: Pair<Int, Int>? = t
                while (at != null) { path += at; at = back[at] }
                return path
            }
            for ((dx, dz) in STEPS) {
                val n = t.first + dx to t.second + dz
                if (!inside(n) || n in blocked) continue
                val nc = c + if (n in laid) SHARED else 1f
                if (nc < (cost[n] ?: Float.MAX_VALUE)) {
                    cost[n] = nc
                    back[n] = t
                    open += nc to n
                }
            }
        }
        return null
    }

    private val STEPS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
}
