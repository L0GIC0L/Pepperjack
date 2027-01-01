package io.github.l0gic0l.pepperjack.spice

import io.github.l0gic0l.pepperjack.util.Si

/** The temperature a circuit is simulated at, in °C. */
object Temperature {
    private const val ABSOLUTE_ZERO = -273.15
    private val line = Regex("""(?im)^[ \t]*\.temp\b.*$""")

    /** The degrees in "85", "-40 °C" or "25C"; null for anything else and for what is too cold to exist. */
    fun parse(text: String): Double? =
        Si.parse(text.trim().removeSuffix("°C").trim())?.takeIf { it > ABSOLUTE_ZERO }

    fun spice(degrees: Double): String = Si.formatSpice(degrees)

    fun isIn(netlist: String): Boolean = line.containsMatchIn(netlist)

    /** [netlist] without the temperatures it sets. */
    fun removeFrom(netlist: String): String = netlist.lines().filterNot { line.matches(it) }.joinToString("\n")
}
