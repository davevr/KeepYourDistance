package com.keepyourdistance.engine

/** What mathematics currently knows about the best possible highest number on an n x n grid. */
data class Target(
    val size: Int,
    /** Best known highest number: the proven optimum, or else a published upper bound. */
    val value: Int,
    /** True when [value] is proven to be the minimum. */
    val proven: Boolean,
    /** Proven lower bound (equals [value] when proven). */
    val lowerBound: Int,
    val source: String,
)

object Targets {
    const val INFINITE_GRID = 15
    const val MIN_SIZE = 2
    const val MAX_CLASSIC = 15
    const val MAX_RESEARCH = 20

    // OEIS A362580: a(1..11) = 1, 3, 4, 5, 7, 8, 9, 9, 10, 11, 11
    private val proven = intArrayOf(0, 1, 3, 4, 5, 7, 8, 9, 9, 10, 11, 11)

    // Upper bounds by Martin Ehrenstein (OEIS A362580, May 2023) with explicit example grids.
    private val upper = mapOf(12 to 12, 13 to 13, 14 to 13, 15 to 14)

    fun of(size: Int): Target = when {
        size in 1..10 -> Target(size, proven[size], true, proven[size], "OEIS A362580")
        size == 11 -> Target(
            size, 11, true, 11,
            "OEIS A362580: explicit 11-colouring by D. Musachio (2026) with the lower bound from the 10 × 10 grid",
        )
        size in upper -> Target(size, upper.getValue(size), false, 11, "Upper bound by M. Ehrenstein, OEIS A362580 (2023)")
        else -> Target(
            size, INFINITE_GRID, false, 11,
            "Upper bound from the infinite grid: 15 numbers always suffice (Subercaseaux & Heule, 2023)",
        )
    }

    fun difficulty(size: Int): String = when (size) {
        2, 3 -> "Tutorial"
        4 -> "Easy"
        5 -> "Normal"
        6 -> "Challenging"
        7 -> "Hard"
        8, 9 -> "Expert"
        10 -> "Master"
        else -> "Research"
    }
}

enum class Outcome {
    /** Reached a proven optimum. */
    OPTIMAL,

    /** Matched a published upper bound that is not known to be optimal. */
    MATCHES_BOUND,

    /** Beat a published upper bound: a candidate discovery needing independent verification. */
    BEATS_BOUND,

    /** A valid finish above the target. */
    COMPLETED,
}

data class Score(val highest: Int, val sum: Int, val stars: Int, val outcome: Outcome, val target: Target)

object Scoring {
    /** Scores a board. Returns null unless every square is filled and the whole board is valid. */
    fun score(board: Board): Score? {
        val v = Rules.validate(board)
        if (!v.isComplete) return null
        val t = Targets.of(board.size)
        val diff = v.highest - t.value
        val stars = when {
            diff <= 0 -> 3
            diff == 1 -> 2
            else -> 1
        }
        val outcome = when {
            t.proven && diff <= 0 -> Outcome.OPTIMAL
            !t.proven && diff < 0 -> Outcome.BEATS_BOUND
            !t.proven && diff == 0 -> Outcome.MATCHES_BOUND
            else -> Outcome.COMPLETED
        }
        return Score(v.highest, v.sum, stars, outcome, t)
    }

    /** True if result (highest, sum, timeMs) a is better than b: lower highest, then lower sum, then faster. */
    fun better(aHigh: Int, aSum: Int, aTime: Long, bHigh: Int, bSum: Int, bTime: Long): Boolean =
        compareValuesBy(Triple(aHigh, aSum, aTime), Triple(bHigh, bSum, bTime), { it.first }, { it.second }, { it.third }) < 0
}
