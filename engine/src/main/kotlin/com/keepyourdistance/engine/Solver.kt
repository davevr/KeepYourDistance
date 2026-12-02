package com.keepyourdistance.engine

import kotlin.random.Random

/** Budget for a solver call. Exceeding any limit yields an UNKNOWN answer, never "impossible". */
class SolveLimits(
    val maxNodes: Long = Long.MAX_VALUE,
    val timeoutMs: Long = Long.MAX_VALUE,
    val cancelled: () -> Boolean = { false },
) {
    companion object {
        val NONE = SolveLimits()
        fun nodes(n: Long) = SolveLimits(maxNodes = n)
        fun time(ms: Long, cancelled: () -> Boolean = { false }) = SolveLimits(timeoutMs = ms, cancelled = cancelled)
    }
}

enum class SolveStatus {
    /** A completion was found. */
    SOLVED,

    /** The search space was exhausted: no completion exists. This is a proof. */
    UNSATISFIABLE,

    /** A limit was hit or the search was cancelled. Nothing is known. */
    UNKNOWN,
}

class SolveResult(val status: SolveStatus, val solution: Board?, val nodes: Long)

/** [count] solutions were found; [exhaustive] is true only when the whole search space was covered. */
class CountResult(val count: Int, val exhaustive: Boolean, val first: Board?, val nodes: Long)

/**
 * Candidate sets for every square as bitmasks (bit v set = value v still possible), with trail-based
 * undo. Placing v on a square removes v from every empty square within distance v (forward checking).
 */
class Domains(val size: Int, val maxValue: Int) {
    init {
        require(maxValue in 1..62) { "maxValue must be in 1..62" }
    }

    val cellCount = size * size
    val value = IntArray(cellCount)
    val dom = LongArray(cellCount) { fullMask }
    private val zones: Array<Array<IntArray>?> = arrayOfNulls(maxValue + 1)
    private var trail = IntArray(1024)
    private var trailSize = 0
    var assigned = 0
        private set

    private val fullMask: Long get() = ((1L shl maxValue) - 1) shl 1

    private fun zone(v: Int): Array<IntArray> = zones[v] ?: Geometry.zone(size, v).also { zones[v] = it }

    fun mark(): Int = trailSize

    fun has(cell: Int, v: Int): Boolean = dom[cell] and (1L shl v) != 0L

    /** Places [v] on [cell]. Returns false if some empty square is left without candidates. */
    fun assign(cell: Int, v: Int): Boolean {
        value[cell] = v
        assigned++
        push(cell or ASSIGN)
        val bit = 1L shl v
        var ok = true
        for (j in zone(v)[cell]) {
            if (value[j] == 0 && dom[j] and bit != 0L) {
                dom[j] = dom[j] and bit.inv()
                push(j or (v shl 16))
                if (dom[j] == 0L) ok = false
            }
        }
        return ok
    }

    /** Permanently (until undone) rules out [v] on [cell]. Returns false if the cell has no candidate left. */
    fun remove(cell: Int, v: Int): Boolean {
        val bit = 1L shl v
        if (dom[cell] and bit != 0L) {
            dom[cell] = dom[cell] and bit.inv()
            push(cell or (v shl 16))
        }
        return dom[cell] != 0L
    }

    fun undoTo(mark: Int) {
        while (trailSize > mark) {
            val e = trail[--trailSize]
            if (e and ASSIGN != 0) {
                value[e and 0xFFFF] = 0
                assigned--
            } else {
                dom[e and 0xFFFF] = dom[e and 0xFFFF] or (1L shl (e ushr 16 and 0xFF))
            }
        }
    }

    private fun push(e: Int) {
        if (trailSize == trail.size) trail = trail.copyOf(trail.size * 2)
        trail[trailSize++] = e
    }

    /** Loads a partially filled board. Returns false if it is already contradictory. */
    fun load(board: Board): Boolean {
        require(board.size == size)
        for (i in 0 until cellCount) {
            val v = board.cells[i]
            if (v == 0) continue
            if (v < 0 || v > maxValue) return false
            if (!has(i, v)) return false
            if (!assign(i, v)) return false
        }
        return true
    }

    fun toBoard(): Board = Board(size, value)

    companion object {
        private const val ASSIGN = 1 shl 30
    }
}

/**
 * Backtracking solver: bitset candidate sets, forward checking, minimum-remaining-values branching and a
 * counting bound (each value can only be packed so many more times into the squares that still accept it).
 */
object Solver {

    /** Finds one completion of [board] using only values 1..[maxValue]. */
    fun solve(board: Board, maxValue: Int, limits: SolveLimits = SolveLimits.NONE, random: Random? = null): SolveResult {
        var found: Board? = null
        val s = Search(board, maxValue, limits, random) { found = Board(board.size, it); true }
        val exhaustive = s.run()
        return when {
            found != null -> SolveResult(SolveStatus.SOLVED, found, s.nodes)
            exhaustive -> SolveResult(SolveStatus.UNSATISFIABLE, null, s.nodes)
            else -> SolveResult(SolveStatus.UNKNOWN, null, s.nodes)
        }
    }

    /** Counts completions, stopping once [stopAt] have been found. */
    fun count(board: Board, maxValue: Int, stopAt: Int = 2, limits: SolveLimits = SolveLimits.NONE): CountResult {
        var count = 0
        var first: Board? = null
        val s = Search(board, maxValue, limits, null) {
            if (first == null) first = Board(board.size, it)
            ++count >= stopAt
        }
        val exhaustive = s.run()
        return CountResult(count, exhaustive, first, s.nodes)
    }

    /**
     * Calls [onSolution] for every completion (return true to stop early).
     * Returns true when the enumeration covered the whole search space.
     */
    fun enumerate(
        board: Board, maxValue: Int, limits: SolveLimits = SolveLimits.NONE, onSolution: (IntArray) -> Boolean,
    ): Boolean = Search(board, maxValue, limits, null, onSolution).run()

    /** True only when [board] has exactly one completion and the search proved it. */
    fun hasUniqueSolution(board: Board, maxValue: Int, limits: SolveLimits = SolveLimits.NONE): Boolean {
        val r = count(board, maxValue, 2, limits)
        return r.exhaustive && r.count == 1
    }

    class Minimum(val value: Int, val proven: Boolean, val solution: Board?)

    /**
     * Smallest K for which the empty size x size grid can be filled. [proven] is true only if every
     * smaller K was exhaustively refuted within the limits (applied per K).
     */
    fun minimize(size: Int, limits: SolveLimits = SolveLimits.NONE, from: Int = 1): Minimum {
        var proven = true
        var k = from
        while (true) {
            val r = solve(Board(size), k, limits)
            when (r.status) {
                SolveStatus.SOLVED -> return Minimum(k, proven, r.solution)
                SolveStatus.UNKNOWN -> proven = false
                SolveStatus.UNSATISFIABLE -> {}
            }
            k++
            if (k > 62) return Minimum(-1, false, null)
        }
    }

    private class Search(
        board: Board,
        private val maxValue: Int,
        private val limits: SolveLimits,
        private val random: Random?,
        private val onSolution: (IntArray) -> Boolean,
    ) {
        private val d = Domains(board.size, maxValue)
        private val consistent = Rules.allConflicts(board).isEmpty() && d.load(board)
        private val deadline = if (limits.timeoutMs == Long.MAX_VALUE) Long.MAX_VALUE else System.currentTimeMillis() + limits.timeoutMs
        private var aborted = false
        private var stopped = false
        var nodes = 0L
        private val order = Array(d.cellCount + 1) { IntArray(maxValue) }

        // Upper bound on how many copies of v fit in a size x size grid at all (1 when v spans the board).
        private val packCap = IntArray(maxValue + 1) { v -> if (v == 0) 0 else packingBound(board.size, v) }
        private val used = IntArray(maxValue + 1)
        private val avail = IntArray(maxValue + 1)

        /** Returns true if the search space was fully explored (or legitimately cut short by the callback). */
        fun run(): Boolean {
            if (!consistent) return true
            for (v in d.value) if (v > 0) used[v]++
            dfs(0)
            return !aborted
        }

        private fun dfs(depth: Int) {
            nodes++
            if (nodes and 255L == 0L) {
                if (nodes > limits.maxNodes || System.currentTimeMillis() > deadline || limits.cancelled()) aborted = true
            } else if (nodes > limits.maxNodes) aborted = true
            if (aborted) return

            // Minimum remaining values, plus the counting bound.
            var best = -1
            var bestCount = Int.MAX_VALUE
            var ties = 0
            java.util.Arrays.fill(avail, 0)
            var empties = 0
            for (i in 0 until d.cellCount) {
                if (d.value[i] != 0) continue
                empties++
                var m = d.dom[i]
                val c = java.lang.Long.bitCount(m)
                while (m != 0L) {
                    avail[java.lang.Long.numberOfTrailingZeros(m)]++
                    m = m and (m - 1)
                }
                if (c < bestCount) {
                    bestCount = c; best = i; ties = 1
                } else if (c == bestCount && random != null) {
                    ties++
                    if (random.nextInt(ties) == 0) best = i
                }
            }
            if (best < 0) {
                if (onSolution(d.value)) stopped = true
                return
            }
            var capacity = 0
            for (v in 1..maxValue) capacity += minOf(avail[v], packCap[v] - used[v])
            if (capacity < empties) return

            val vals = order[depth]
            var count = 0
            var m = d.dom[best]
            while (m != 0L) {
                vals[count++] = java.lang.Long.numberOfTrailingZeros(m)
                m = m and (m - 1)
            }
            if (random != null && count > 1) {
                // Mostly ascending (small numbers pack best), with occasional swaps for variety.
                for (i in 0 until count - 1) {
                    if (random.nextInt(4) == 0) {
                        val j = i + random.nextInt(count - i)
                        val t = vals[i]; vals[i] = vals[j]; vals[j] = t
                    }
                }
            }
            for (k in 0 until count) {
                val v = vals[k]
                if (used[v] >= packCap[v]) continue
                val mark = d.mark()
                used[v]++
                if (d.assign(best, v)) dfs(depth + 1)
                used[v]--
                d.undoTo(mark)
                if (aborted || stopped) return
            }
        }
    }

    /**
     * A simple upper bound on the number of copies of [v] in a size x size grid: copies need pairwise
     * distance > v, so balls of radius floor(v/2) (odd v: plus a shared-edge argument is skipped) are
     * disjoint. We use the safe bound "grid squares / smallest clipped ball", and 1 when v >= diameter.
     */
    fun packingBound(size: Int, v: Int): Int {
        if (v >= 2 * size - 2) return 1
        if (v == 1) return (size * size + 1) / 2 // every domino holds at most one 1
        val r = v / 2
        // Smallest ball of radius r clipped to the grid is the one in a corner.
        var corner = 0
        for (dr in 0..minOf(r, size - 1)) corner += minOf(r - dr, size - 1) + 1
        return (size * size) / corner
    }
}
