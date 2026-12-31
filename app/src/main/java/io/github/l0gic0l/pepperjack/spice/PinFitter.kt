package io.github.l0gic0l.pepperjack.spice

import io.github.l0gic0l.pepperjack.model.GridPoint
import kotlin.math.abs

/** A straight wire. */
internal class Segment(val a: GridPoint, val b: GridPoint) {
    operator fun contains(p: GridPoint): Boolean =
        (b.x - a.x).toLong() * (p.y - a.y) == (b.y - a.y).toLong() * (p.x - a.x) &&
            p.x in minOf(a.x, b.x)..maxOf(a.x, b.x) && p.y in minOf(a.y, b.y)..maxOf(a.y, b.y)
}

/**
 * Puts one program's symbol where another's was: turned and moved so that its pins come closest to the old ones, with
 * short wires from the old pins to the new that touch nothing they should not. Wires may cross; that joins nothing.
 */
internal object PinFitter {
    /** [turn] is the index of the chosen pin offsets; [stubs] are the wires of each pin. */
    class Fit(val turn: Int, val x: Int, val y: Int, val ends: List<GridPoint>, val stubs: List<List<Segment>>)

    private const val CLASH = 100_000

    /**
     * [turns] are the symbol's pin offsets in each of its orientations, [liking] a small cost of each. [wires] and
     * [points] (pins and labels) are what is already on the sheet, whose grid is [step]. Without [wired] the new pins
     * only have to be clear of everything, for joining them by name. Null if there is no such place.
     */
    fun fit(
        turns: List<List<GridPoint>>, liking: List<Int>, pins: List<GridPoint>, wires: List<Segment>, points: List<GridPoint>,
        step: Int, reach: Int = 4, wired: Boolean = true,
    ): Fit? {
        var best: Fit? = null
        var bestCost = CLASH
        // Only what is near the part can be in its way.
        val box = 12 * step
        val xs = pins.minOf { it.x } - box..pins.maxOf { it.x } + box
        val ys = pins.minOf { it.y } - box..pins.maxOf { it.y } + box
        val near = wires.filter { maxOf(it.a.x, it.b.x) >= xs.first && minOf(it.a.x, it.b.x) <= xs.last && maxOf(it.a.y, it.b.y) >= ys.first && minOf(it.a.y, it.b.y) <= ys.last }
        val there = (points + near.flatMap { listOf(it.a, it.b) }).filter { it.x in xs && it.y in ys }.distinct()
        turns.forEachIndexed { turn, offsets ->
            val cx = (pins.sumOf { it.x } - offsets.sumOf { it.x }) / pins.size / step
            val cy = (pins.sumOf { it.y } - offsets.sumOf { it.y }) / pins.size / step
            for (dx in -reach..reach) for (dy in -reach..reach) {
                val x = (cx + dx) * step
                val y = (cy + dy) * step
                val ends = offsets.map { GridPoint(x + it.x, y + it.y) }
                var cost = liking[turn] + pins.indices.sumOf { i ->
                    val steps = (abs(ends[i].x - pins[i].x) + abs(ends[i].y - pins[i].y)) / step
                    4 * steps * steps
                }
                if (cost >= bestCost) continue
                val stubs = mutableListOf<List<Segment>>()
                for (i in pins.indices) {
                    val from = pins[i]
                    val to = ends[i]
                    val paths = if (!wired) listOf(emptyList()) else listOf(GridPoint(to.x, from.y), GridPoint(from.x, to.y)).distinct().map { corner ->
                        listOf(Segment(from, corner), Segment(corner, to)).filter { it.a != it.b }
                    }
                    val clashes = paths.map { path -> clashes(path, i, pins, ends, stubs, near, there) }
                    val least = clashes.min()
                    cost += CLASH * least
                    stubs += paths[clashes.indexOf(least)]
                    if (cost >= bestCost) break
                }
                if (cost < bestCost) {
                    bestCost = cost
                    best = Fit(turn, x, y, ends, stubs)
                }
            }
        }
        return best
    }

    private fun clashes(
        path: List<Segment>, pin: Int, pins: List<GridPoint>, ends: List<GridPoint>, stubs: List<List<Segment>>,
        wires: List<Segment>, points: List<GridPoint>,
    ): Int {
        val from = pins[pin]
        val to = ends[pin]
        // What touches the old pin itself belongs there.
        val corners = (path.flatMap { listOf(it.a, it.b) } + to).filter { it != from }.distinct()
        var n = wires.count { wire -> corners.any { it in wire } }
        n += points.count { p -> p != from && (p == to || path.any { p in it }) }
        n += pins.indices.count { j -> j != pin && (to == pins[j] || to == ends[j] || path.any { pins[j] in it || ends[j] in it }) }
        n += stubs.count { other -> other.any { s -> corners.any { it in s } || path.any { s.a in it || s.b in it } } }
        return n
    }
}
