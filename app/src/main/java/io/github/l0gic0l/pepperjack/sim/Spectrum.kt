package io.github.l0gic0l.pepperjack.sim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The spectrum of a waveform: its level at each frequency, in dB relative to 1 V (or 1 A) rms.
 * The mean is left out, as a frequency axis in decades has no place for it.
 */
class Spectrum(val frequency: DoubleArray, val db: DoubleArray) {
    companion object {
        /** How far below the highest level the lowest is drawn: what is under it is rounding. */
        private const val RANGE = 140.0

        /**
         * Resamples [values] evenly between [from] and [to], as SPICE's time points are not, and transforms
         * them through a Hann window. Null when there is too little to work with.
         */
        fun of(
            times: DoubleArray,
            values: DoubleArray,
            from: Double = Double.NEGATIVE_INFINITY,
            to: Double = Double.POSITIVE_INFINITY,
        ): Spectrum? {
            val window = Window.of(times, values, from, to) ?: return null
            var size = 1024
            while (size < window.points && size < 65536) size *= 2
            val span = window.end - window.start
            val re = DoubleArray(size) { window.at(window.start + span * it / size) }
            val mean = re.average()
            for (i in re.indices) re[i] = (re[i] - mean) * (0.5 - 0.5 * cos(2 * PI * i / size))
            val im = DoubleArray(size)
            fft(re, im)
            // The window halves the amplitude, and half of it is at the negative frequency.
            val scale = 4.0 / size / sqrt(2.0)
            val bins = size / 2 - 1
            val levels = DoubleArray(bins) { 20 * log10(max(hypot(re[it + 1], im[it + 1]) * scale, 1e-15)) }
            val floor = levels.max() - RANGE
            return Spectrum(DoubleArray(bins) { (it + 1) / span }, DoubleArray(bins) { max(levels[it], floor) })
        }

        /** In place, radix 2. */
        internal fun fft(re: DoubleArray, im: DoubleArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    re[i] = re[j].also { re[j] = re[i] }
                    im[i] = im[j].also { im[j] = im[i] }
                }
            }
            val cosines = DoubleArray(n / 2) { cos(2 * PI * it / n) }
            val sines = DoubleArray(n / 2) { -sin(2 * PI * it / n) }
            var length = 2
            while (length <= n) {
                val half = length / 2
                val stride = n / length
                for (start in 0 until n step length) {
                    for (k in 0 until half) {
                        val a = start + k
                        val b = a + half
                        val c = cosines[k * stride]
                        val s = sines[k * stride]
                        val x = re[b] * c - im[b] * s
                        val y = re[b] * s + im[b] * c
                        re[b] = re[a] - x
                        im[b] = im[a] - y
                        re[a] += x
                        im[a] += y
                    }
                }
                length *= 2
            }
        }
    }
}

/** How far a repeating waveform is from a sine: its fundamental, and its harmonics as a part of that. */
class Distortion(
    /** Frequency of the fundamental. */
    val frequency: Double,
    /** Peak level of the fundamental. */
    val level: Double,
    /** Levels of the second and higher harmonics relative to the fundamental. */
    val harmonics: List<Double>,
    val cycles: Int,
) {
    /** Total harmonic distortion, as a part of the fundamental. */
    val thd: Double get() = sqrt(harmonics.sumOf { it * it })

    companion object {
        const val HARMONICS = 10

        /**
         * Measured over the last whole cycles between [from] and [to], so that the start of a run, where a
         * circuit is still settling, can be cut off with cursors. Null if the waveform does not repeat there.
         */
        fun of(
            times: DoubleArray,
            values: DoubleArray,
            from: Double = Double.NEGATIVE_INFINITY,
            to: Double = Double.POSITIVE_INFINITY,
        ): Distortion? {
            val frequency = WaveStats.of(times, values, from, to)?.frequency ?: return null
            val window = Window.of(times, values, from, to) ?: return null
            val cycles = ((window.end - window.start) * frequency + 1e-6).toInt()
            if (cycles < 1) return null
            val start = window.end - cycles / frequency
            val size = (cycles * 256).coerceIn(4096, 65536)
            val samples = DoubleArray(size) { window.at(start + cycles / frequency * it / size) }
            val mean = samples.average()
            val levels = (1..HARMONICS).map { k ->
                var re = 0.0
                var im = 0.0
                for (i in samples.indices) {
                    val angle = 2 * PI * ((k.toLong() * cycles * i) % size) / size
                    re += (samples[i] - mean) * cos(angle)
                    im -= (samples[i] - mean) * sin(angle)
                }
                hypot(re, im) * 2 / size
            }
            if (levels[0] <= 0) return null
            return Distortion(frequency, levels[0], levels.drop(1).map { it / levels[0] }, cycles)
        }
    }
}

/** Part of a waveform, read in ascending order of time at any point. */
private class Window(private val times: DoubleArray, private val values: DoubleArray, val start: Double, val end: Double, val points: Int) {
    private var index = 0

    fun at(time: Double): Double {
        val last = min(times.size, values.size) - 1
        if (time < times[index]) index = 0
        while (index < last - 1 && times[index + 1] < time) index++
        val span = times[index + 1] - times[index]
        val part = if (span > 0) ((time - times[index]) / span).coerceIn(0.0, 1.0) else 1.0
        return values[index] + (values[index + 1] - values[index]) * part
    }

    companion object {
        fun of(times: DoubleArray, values: DoubleArray, from: Double, to: Double): Window? {
            val n = min(times.size, values.size)
            if (n < 8 || values.any { !it.isFinite() }) return null
            val start = max(times[0], min(from, to))
            val end = min(times[n - 1], max(from, to))
            val points = (0 until n).count { times[it] in start..end }
            if (end <= start || points < 8) return null
            return Window(times, values, start, end, points)
        }
    }
}
