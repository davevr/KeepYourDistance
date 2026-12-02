package com.keepyourdistance.engine

enum class Verdict {
    /** Not legal right now: an equal number is too close. */
    BLOCKED,

    /** Legal right now, but the solver proved the board could then never be completed. */
    DEAD_END,

    /** A full completion with this placement was found. */
    POSSIBLE,

    /** Legal right now; the solver ran out of time, so nothing more is known. */
    UNKNOWN,
}

data class ValueReport(val value: Int, val verdict: Verdict, val blockers: List<Int>)

class HintAnalysis(
    /** Whether the current board can be completed with 1..maxValue. UNKNOWN means "ran out of time". */
    val status: SolveStatus,
    val maxValue: Int,
    /** The square the hint is about, or -1. */
    val cell: Int,
    /** Values that are legal on [cell] right now (level 2). */
    val locallyLegal: List<Int>,
    /** Per-value explanation for [cell] (level 5). */
    val reports: List<ValueReport>,
    /** The only value that can work on [cell], when that was established; otherwise 0 (level 3). */
    val forcedValue: Int,
    /** A value for [cell] taken from a verified completion; otherwise 0 (level 4). */
    val suggestedValue: Int,
    /** When the board is a dead end: a square whose removal makes it completable again, or -1. */
    val culprit: Int,
)

object Hints {
    /**
     * Analyses the board for the progressive hint system. All solver work is budgeted by [limits]
     * (applied to each sub-search); inconclusive searches are reported as UNKNOWN, never as impossible.
     */
    fun analyze(
        board: Board, locked: BooleanArray?, maxValue: Int, limits: SolveLimits, preferredCell: Int = -1,
        /** Budget for each follow-up search (per candidate value, per culprit trial). */
        valueLimits: SolveLimits = limits,
        /** Squares to try first when looking for the move that broke the board (most recent first). */
        culpritOrder: List<Int>? = null,
    ): HintAnalysis {
        val main = Solver.solve(board, maxValue, limits)
        if (main.status == SolveStatus.UNSATISFIABLE) {
            var culprit = -1
            val order = ((culpritOrder ?: emptyList()) + board.cells.indices.reversed()).distinct().take(40)
            for (i in order) {
                if (board.cells[i] == 0 || locked?.get(i) == true) continue
                val trial = board.copy()
                trial.cells[i] = 0
                if (Solver.solve(trial, maxValue, valueLimits).status == SolveStatus.SOLVED) {
                    culprit = i
                    break
                }
            }
            return HintAnalysis(main.status, maxValue, -1, emptyList(), emptyList(), 0, 0, culprit)
        }
        val cell = if (preferredCell >= 0 && board.cells[preferredCell] == 0) preferredCell else promisingCell(board, maxValue)
        if (cell < 0) return HintAnalysis(main.status, maxValue, -1, emptyList(), emptyList(), 0, 0, -1)

        val reports = ArrayList<ValueReport>()
        for (v in 1..maxValue) {
            val blockers = Rules.conflictsFor(board, cell, v)
            val verdict = when {
                blockers.isNotEmpty() -> Verdict.BLOCKED
                main.solution != null && main.solution.cells[cell] == v -> Verdict.POSSIBLE
                else -> {
                    val trial = board.copy()
                    trial.cells[cell] = v
                    when (Solver.solve(trial, maxValue, valueLimits).status) {
                        SolveStatus.SOLVED -> Verdict.POSSIBLE
                        SolveStatus.UNSATISFIABLE -> Verdict.DEAD_END
                        SolveStatus.UNKNOWN -> Verdict.UNKNOWN
                    }
                }
            }
            reports.add(ValueReport(v, verdict, blockers))
        }
        val legal = reports.filter { it.verdict != Verdict.BLOCKED }.map { it.value }
        val possible = reports.filter { it.verdict == Verdict.POSSIBLE }
        val unknown = reports.count { it.verdict == Verdict.UNKNOWN }
        val forced = when {
            legal.size == 1 -> legal[0]
            possible.size == 1 && unknown == 0 -> possible[0].value
            else -> 0
        }
        val suggested = main.solution?.cells?.get(cell) ?: forced
        return HintAnalysis(main.status, maxValue, cell, legal, reports, forced, suggested, -1)
    }

    /** The empty square with the fewest legal values: the best place to think next. */
    fun promisingCell(board: Board, maxValue: Int): Int {
        var best = -1
        var bestCount = Int.MAX_VALUE
        for (i in board.cells.indices) {
            if (board.cells[i] != 0) continue
            val c = Rules.legalValues(board, i, maxValue).size
            if (c < bestCount) {
                bestCount = c; best = i
            }
        }
        return best
    }
}
