package io.github.l0gic0l.pepperjack.sim

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The first rising and falling edge of a waveform, and how far it overshoots in percent of its step.
 *
 * The levels it steps between are those it spends the most time near, one in its lower half and one in its upper
 * half: the histogram method of bench scopes. Ringing on a step then counts as overshoot and not as its height.
 */
class Edges(val rise: Double?, val fall: Double?, val overshoot: Double) {
    companion object {
        private const val BINS = 100

        fun of(t: List<Double>, v: List<Double>, min: Double, max: Double): Edges? {
            val span = max - min
            if (t.size < 3 || span <= 1e-9 * max(abs(min), abs(max)) || span <= 0) return null
            val time = DoubleArray(BINS)
            val area = DoubleArray(BINS)
            for (i in 0 until t.size - 1) {
                val a = min(v[i], v[i + 1])
                val b = max(v[i], v[i + 1])
                val dt = t[i + 1] - t[i]
                if (a.isNaN() || b.isNaN() || dt <= 0) continue
                val first = (((a - min) / span) * BINS).toInt().coerceIn(0, BINS - 1)
                val last = (((b - min) / span) * BINS).toInt().coerceIn(0, BINS - 1)
                // A long straight piece passes through several bins, and spends its time evenly in them.
                for (bin in first..last) {
                    val lo = max(a, min + span * bin / BINS)
                    val hi = if (bin == last) b else min(b, min + span * (bin + 1) / BINS)
                    val share = if (first == last) dt else dt * ((hi - lo) / (b - a)).coerceIn(0.0, 1.0)
                    time[bin] += share
                    area[bin] += share * (lo + hi) / 2
                }
            }
            // Only passing through, as an RC step does through its lower half, is not a level: then the extreme stands in.
            fun level(bins: IntRange, extreme: Double): Double {
                val most = bins.maxBy { time[it] }
                return if (time[most] > 3 * bins.sumOf { time[it] } / bins.count()) area[most] / time[most] else extreme
            }
            val base = level(0 until BINS / 2, min)
            val top = level(BINS / 2 until BINS, max)
            val step = top - base
            if (step <= 0) return null
            val negative = v.map { -it }
            return Edges(
                rise = edge(t, v, base + 0.1 * step, base + 0.9 * step),
                fall = edge(t, negative, -(top - 0.1 * step), -(base + 0.1 * step)),
                overshoot = max(max - top, base - min).coerceAtLeast(0.0) / step * 100,
            )
        }

        /** How long the first way up from [low] to [high] takes, the last time it leaves [low] counting. */
        private fun edge(t: List<Double>, v: List<Double>, low: Double, high: Double): Double? {
            var left = Double.NaN
            for (i in 0 until t.size - 1) {
                val a = v[i]
                val b = v[i + 1]
                fun at(level: Double) = t[i] + (t[i + 1] - t[i]) * (level - a) / (b - a)
                if (a <= low && b > low) left = at(low)
                if (!left.isNaN() && a < high && b >= high) return at(high) - left
                if (b <= low) left = Double.NaN
            }
            return null
        }
    }
}
