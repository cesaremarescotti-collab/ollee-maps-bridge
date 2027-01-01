package it.marescotti.olleemaps

import kotlin.math.roundToInt

/**
 * Turns the text of a Google Maps navigation notification into the short
 * message the Ollee Watch face understands:  N<symbol>|<metres>|<minutes>
 *
 * Maps writes this text for a human, in the phone's language, and the wording
 * changes between versions. Everything here is therefore best effort, and the
 * app's log screen always shows the raw fields so the patterns can be fixed.
 */
object NavParser {

    data class Nav(val symbol: Char, val metres: Int, val minutes: Int)

    /** '300 m', '1,2 km', '0.5 km'. 'm' must not be the start of another word. */
    private val DISTANCE = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m)(?![a-zA-Z])""")

    private val MINUTES = Regex("""(\d+)\s*min""", RegexOption.IGNORE_CASE)
    private val HOURS = Regex("""(\d+)\s*(?:h|or[ae])(?:\s*(\d+))?""", RegexOption.IGNORE_CASE)

    /** Checked in this order: the first match wins. */
    private val SYMBOLS: List<Pair<Char, List<String>>> = listOf(
        'A' to listOf("arrivat", "arrivo", "destinazione", "arrive", "destination"),
        'U' to listOf("inversione", "u-turn", "uturn", "torna indietro"),
        'E' to listOf("rotatoria", "rotonda", "roundabout", "uscita", "svincolo", "exit"),
        'L' to listOf("sinistra", "left"),
        'R' to listOf("destra", "right"),
        'S' to listOf("dritto", "diritto", "prosegui", "continua", "straight", "continue", "head")
    )

    fun symbolOf(text: String): Char {
        val t = text.lowercase()
        for ((symbol, words) in SYMBOLS) {
            for (w in words) if (t.contains(w)) return symbol
        }
        return '?'
    }

    /** Metres, or -1 when the text carries no distance. */
    fun metresIn(text: String): Int {
        val m = DISTANCE.find(text) ?: return -1
        val value = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return -1
        return if (m.groupValues[2].lowercase() == "km") (value * 1000).roundToInt()
        else value.roundToInt()
    }

    /**
     * Minutes, or -1 when the text carries no duration.
     * Hours are checked first on purpose: in '1 h 5 min' the minutes pattern
     * alone would find 5 and throw the hour away.
     */
    fun minutesIn(text: String): Int {
        HOURS.find(text)?.let {
            val h = it.groupValues[1].toIntOrNull() ?: return@let
            val m = it.groupValues[2].toIntOrNull() ?: 0
            return h * 60 + m
        }
        MINUTES.find(text)?.let { return it.groupValues[1].toInt() }
        return -1
    }

    /**
     * turnText carries the next manoeuvre, etaText the trip summary.
     * The distance is only ever read from turnText: the summary holds the
     * distance to the destination, and showing that as the distance to the
     * next turn would be worse than showing nothing.
     */
    fun parse(turnText: String, etaText: String): Nav? {
        val symbol = symbolOf(turnText)
        val metres = metresIn(turnText)
        var minutes = minutesIn(etaText)
        if (minutes < 0) minutes = minutesIn(turnText)
        if (symbol == '?' && metres < 0) return null
        return Nav(symbol, metres, minutes)
    }

    fun message(n: Nav): String = "N" + n.symbol + "|" + n.metres + "|" + n.minutes
}
