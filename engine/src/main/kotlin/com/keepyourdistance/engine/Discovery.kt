package com.keepyourdistance.engine

/**
 * Discovery mode: collecting optimal arrangements that are genuinely different, i.e. not rotations or
 * reflections of each other.
 */
object Discovery {
    val sizes = 2..7

    /**
     * Number of distinct optimal arrangements up to symmetry, established by exhaustive enumeration with
     * [Solver.enumerate] (see tools/Enumerate.kt; re-verified for 2..5 in the unit tests).
     * Null when no exhaustive count has been made — the app then shows no total.
     */
    fun totalFor(size: Int): Int? = when (size) {
        2 -> 1
        3 -> 1
        4 -> 2
        5 -> 532
        6 -> 7751
        else -> null
    }

    /** Collection key for a completed optimal board, or null if the board is not an optimal arrangement. */
    fun keyFor(board: Board): String? {
        val t = Targets.of(board.size)
        val v = Rules.validate(board)
        return if (v.isComplete && t.proven && v.highest == t.value) Symmetry.canonicalKey(board) else null
    }
}
