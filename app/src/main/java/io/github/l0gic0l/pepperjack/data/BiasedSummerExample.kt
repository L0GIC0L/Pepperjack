package io.github.l0gic0l.pepperjack.data

import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.PartKind.LCD_VOLTMETER
import io.github.l0gic0l.pepperjack.model.PartKind.OPAMP5
import io.github.l0gic0l.pepperjack.model.PartKind.POT
import io.github.l0gic0l.pepperjack.model.PartKind.RESISTOR
import io.github.l0gic0l.pepperjack.model.PartKind.SPDT
import io.github.l0gic0l.pepperjack.model.PartKind.TEXT

/** Rotations: H runs a two-pin part left to right; L runs it right to left (a pot's wiper then points down). */
private const val H = 3
private const val L = 1

/**
 * A four-channel analog summer with bias: OUT = ±A·a ± B·b ± C·c ± D·(d + Dbias) + K.
 *
 * U1–U4 are sign changers with ± jumpers, U5–U8 inverting gain stages with the GAIN trimmers in
 * their feedback (0–1), and U11 an inverting summer. The K and D biases are pots dividing ±6.25 V
 * into the followers U10 (TP11) and U9 (TP12). K enters U11's non-inverting input, adding TP11 to
 * OUT one for one; the D bias goes into U8 through 10 k, adding TP12 to channel D one for one.
 */
internal fun biasedSummer(): Circuit = Sheet().run {
    val model = "LM308"
    val channels = listOf('A' to "DC 5", 'B' to "DC 3", 'C' to "DC 0", 'D' to "DC 0")
    val gains = listOf("10k 100%", "10k 50%", "10k 50%", "10k 50%")
    var r = 0
    fun nextR() = "R${++r}"

    channels.forEachIndexed { i, (ch, input) ->
        val y = i * 18
        val lower = ch.lowercaseChar()
        // The input, 0–10 V from COM, and its probe.
        supply("E$ch", -6, y - 1, input, "in$lower")
        w(-6, y - 1, 4, y - 1)
        probe(0, y - 1)

        // U1–U4: a sign changer. The jumper puts IN+ on the input (+1) or on COM (−1).
        part(RESISTOR, nextR(), 4, y - 1, H, "10k")
        w(8, y - 1, 11, y - 1)
        amp(OPAMP5, "U${i + 1}", 14, y, model)
        w(9, y - 1, 9, y - 6)
        part(RESISTOR, nextR(), 9, y - 6, H, "10k")
        w(13, y - 6, 18, y - 6, 18, y)
        // Pins at rotation H: B (6, y + 2), A (6, y + 4), COM (10, y + 3).
        part(SPDT, "J$ch", 6, y + 3, H, "A")
        w(10, y + 3, 10, y + 1, 11, y + 1)
        w(6, y + 4, 2, y + 4, 2, y - 1)
        w(6, y + 2, 4, y + 2)
        ground(4, y + 2)

        // U5–U8: inverting, with the GAIN trimmer as feedback: gain 0–1.
        w(17, y, 20, y, 20, y - 1, 22, y - 1)
        part(RESISTOR, nextR(), 22, y - 1, H, "10k")
        w(26, y - 1, 27, y - 1)
        amp(OPAMP5, "U${i + 5}", 30, y, model)
        ground(27, y + 1)
        w(26, y - 1, 26, y - 6)
        // Pins at rotation H: 1 (26, y - 6), 2 (30, y - 6), wiper (28, y - 8), tied to pin 2.
        part(POT, "${ch}_GAIN", 26, y - 6, H, gains[i])
        w(28, y - 8, 30, y - 8, 30, y - 6)
        w(30, y - 6, 34, y - 6, 34, y)

        // Into the summer.
        w(33, y, 36, y)
        part(RESISTOR, nextR(), 36, y, H, "10k")
    }
    // The summing bus, U11's inverting input.
    w(40, 0, 41, 0, 41, 54, 40, 54)
    w(40, 18, 41, 18)
    w(40, 36, 41, 36)

    // The D bias into U8's summing junction, through the same 10 k as the channel: D·(d + TP12).
    w(24, 57, 26, 57, 26, 53)
    part(RESISTOR, nextR(), 20, 57, H, "10k")
    w(18, 57, 20, 57)
    label(18, 57, "tp12")

    // U11: the summer. Rf 10 k over four 10 k inputs is a noise gain of 5, so K enters IN+
    // through 40 k / 10 k (a fifth of TP11) and adds TP11 to OUT one for one.
    val ys = 27
    w(41, ys - 1, 43, ys - 1)
    amp(OPAMP5, "U11", 46, ys, model)
    w(41, ys - 6, 43, ys - 6)
    part(RESISTOR, nextR(), 43, ys - 6, H, "10k")
    w(47, ys - 6, 50, ys - 6, 50, ys)
    w(43, ys + 1, 43, ys + 7)
    part(RESISTOR, nextR(), 43, ys + 7, value = "10k")
    ground(43, ys + 11)
    w(43, ys + 5, 45, ys + 5)
    part(RESISTOR, nextR(), 45, ys + 5, H, "40k")
    label(49, ys + 5, "tp11")
    w(49, ys, 56, ys)
    label(53, ys, "out")
    part(LCD_VOLTMETER, "OUT", 56, ys)
    ground(56, ys + 4)

    // Supplies and the ±6.25 V references.
    val yb = 72
    supply("VCC", -20, yb, "DC 15", "vcc")
    supply("VEE", -13, yb, "DC -15", "vee")
    supply("VREFP", -6, yb, "DC 6.25", "refp")
    supply("VREFN", 1, yb, "DC -6.25", "refn")

    // The biases: a pot across ±6.25 V into a follower. U10 is K (TP11), U9 is D (TP12).
    listOf(Triple("K_BIAS", "U10", "tp11") to yb, Triple("D_BIAS", "U9", "tp12") to yb + 14).forEach { (names, y0) ->
        val (pot, op, tp) = names
        // Pins at rotation L: 1 (20, y0), 2 (16, y0), wiper (18, y0 + 2). 0% is −6.25 V, 100% +6.25 V.
        w(16, y0, 12, y0)
        label(12, y0, "refp")
        w(20, y0, 20, y0 - 3)
        label(20, y0 - 3, "refn")
        part(POT, pot, 20, y0, L, "10k 50%")
        w(18, y0 + 2, 23, y0 + 2)
        amp(OPAMP5, op, 26, y0 + 1, model)
        w(23, y0, 23, y0 - 5, 30, y0 - 5, 30, y0 + 1)
        w(29, y0 + 1, 36, y0 + 1)
        label(32, y0 + 1, tp)
        part(LCD_VOLTMETER, tp.uppercase(), 36, y0 + 1)
        ground(36, y0 + 5)
    }

    part(
        TEXT, "TXT1", 44, 66,
        value = "Four-channel summer with bias\n" +
            "OUT = ±A·a ± B·b ± C·c ± D·(d + Dbias) + K\n" +
            "U1–U4: sign changers with ± jumpers JA–JD\n" +
            "U5–U8: inverting, the 10 k GAIN trimmer as feedback (0–1)\n" +
            "U11: inverting summer, 10 k in and out\n" +
            "K_BIAS and D_BIAS divide ±6.25 V into U10 (TP11) and U9 (TP12).\n" +
            "K adds TP11 to OUT one for one through 40 k / 10 k at U11's + input;\n" +
            "D bias adds TP12 to channel D one for one through 10 k.",
    )
    circuit(
        "Four-channel summer with bias",
        AnalysisConfig(AnalysisType.OP),
        // At the default 1e-3, U11's operating point near its swing limit (K at 100 %) can stop
        // early, pinned at the limit with OUT 0.66 V high; 1e-4 settles it where a transient does.
        ".options reltol=1e-4",
    )
}
