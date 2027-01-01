package io.github.l0gic0l.pepperjack.sim

import io.github.l0gic0l.pepperjack.util.Si
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.min

/** What can be read off a Bode plot. Circuits keep them by their place here, so new ones go last. */
enum class BodeMeasure(val label: String, val short: String, private val unit: String) {
    PEAK("Highest gain", "Gain", "dB"),
    PEAK_AT("Frequency of the highest gain", "Gain at", "Hz"),
    BANDWIDTH("Bandwidth, −3 dB", "Bandw.", "Hz"),
    LOWER("Lower −3 dB corner", "Lower", "Hz"),
    UPPER("Upper −3 dB corner", "Upper", "Hz"),
    UNITY("Unity gain frequency", "0 dB at", "Hz"),
    PHASE_MARGIN("Phase margin of a loop gain", "Ph. m.", "°"),
    GAIN_MARGIN("Gain margin of a loop gain", "Gain m.", "dB"),
    ;

    fun text(value: Double?): String = when {
        unit == "Hz" -> Si.formatFixed(value ?: Double.NaN, unit)
        value == null || value.isNaN() -> if (unit == "°") "—°" else "— $unit"
        unit == "°" -> "%.1f°".format(value)
        else -> "%.1f %s".format(value, unit)
    }

    companion object {
        fun fromMask(mask: Int): List<BodeMeasure> = entries.filter { mask and (1 shl it.ordinal) != 0 }
    }
}

/**
 * Bandwidth and stability margins of a gain over frequency.
 *
 * The margins take the trace as the gain around a loop with negative feedback. It may be plotted with the inversion
 * in it, starting near 180°, or without, starting near 0°; the margin is the same.
 */
class BodeStats private constructor(private val found: Map<BodeMeasure, Double>) {
    operator fun get(measure: BodeMeasure): Double? = found[measure]

    companion object {
        private val HALF_POWER = 10 * log10(2.0)

        /** Reads [gain] over [frequency] between [from] and [to]. */
        fun of(frequency: DoubleArray, gain: Vector, from: Double = Double.NEGATIVE_INFINITY, to: Double = Double.POSITIVE_INFINITY): BodeStats? {
            val at = (0 until min(frequency.size, gain.size)).filter { frequency[it] > 0 && frequency[it] in from..to && !gain.magnitude(it).isNaN() }
            if (at.size < 2) return null
            val f = DoubleArray(at.size) { frequency[at[it]] }
            val db = DoubleArray(at.size) { gain.magnitudeDb(at[it]) }
            val phase = unwrapped(DoubleArray(at.size) { gain.phaseDegrees(at[it]) })
            val found = mutableMapOf<BodeMeasure, Double>()

            /** Where the straight line in log frequency from point [i] to the next reaches [level]. */
            fun reached(y: DoubleArray, i: Int, level: Double): Double {
                val part = (level - y[i]) / (y[i + 1] - y[i])
                return exp(ln(f[i]) + (ln(f[i + 1]) - ln(f[i])) * part)
            }
            fun value(y: DoubleArray, i: Int, frequency: Double) = y[i] + (y[i + 1] - y[i]) * (ln(frequency) - ln(f[i])) / (ln(f[i + 1]) - ln(f[i]))

            val peak = db.indices.maxBy { db[it] }
            found[BodeMeasure.PEAK] = db[peak]
            found[BodeMeasure.PEAK_AT] = f[peak]
            val corner = db[peak] - HALF_POWER
            val lower = (peak - 1 downTo 0).firstOrNull { db[it] <= corner }?.let { reached(db, it, corner) }
            val upper = (peak until f.size - 1).firstOrNull { db[it + 1] <= corner }?.let { reached(db, it, corner) }
            lower?.let { found[BodeMeasure.LOWER] = it }
            upper?.let { found[BodeMeasure.UPPER] = it }
            // A gain that is still up at the lowest frequency reaches down to DC, as far as the sweep can tell.
            upper?.let { found[BodeMeasure.BANDWIDTH] = it - (lower ?: 0.0) }

            // Of several crossings the one with the least margin.
            (0 until f.size - 1).filter { db[it] > 0 && db[it + 1] <= 0 }
                .map { i -> reached(db, i, 0.0).let { it to 180 + value(phase, i, it) } }
                .minByOrNull { abs(it.second) }
                ?.let { (unity, margin) ->
                    found[BodeMeasure.UNITY] = unity
                    found[BodeMeasure.PHASE_MARGIN] = margin
                }
            (0 until f.size - 1).filter { phase[it] > -180 && phase[it + 1] <= -180 }
                .map { i -> -value(db, i, reached(phase, i, -180.0)) }
                .minByOrNull { abs(it) }
                ?.let { found[BodeMeasure.GAIN_MARGIN] = it }
            return BodeStats(found)
        }

        /** [wrapped] without the jumps at ±180°, and without an inversion at its start. */
        private fun unwrapped(wrapped: DoubleArray): DoubleArray {
            val out = wrapped.copyOf()
            for (i in 1 until out.size) {
                var step = (wrapped[i] - wrapped[i - 1]) % 360
                if (step > 180) step -= 360
                if (step < -180) step += 360
                out[i] = out[i - 1] + step
            }
            // A loop's phase only starts at 0° or, with an integrator in it, −90°; anything else has the inversion in it.
            val shift = if (out[0] > 45) -180.0 else if (out[0] < -135) 180.0 else 0.0
            return DoubleArray(out.size) { out[it] + shift }
        }
    }
}
