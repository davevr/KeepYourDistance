package com.keepyourdistance.engine

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** A square grid of positive integers. 0 means the square is empty. Row-major, row 0 at the top. */
class Board(val size: Int, cells: IntArray? = null) {
    val cells: IntArray = cells?.copyOf() ?: IntArray(size * size)

    init {
        require(size >= 1) { "size must be positive" }
        require(this.cells.size == size * size) { "expected ${size * size} cells, got ${this.cells.size}" }
    }

    operator fun get(row: Int, col: Int): Int = cells[row * size + col]
    operator fun set(row: Int, col: Int, value: Int) {
        cells[row * size + col] = value
    }

    fun copy(): Board = Board(size, cells)
    val filled: Int get() = cells.count { it != 0 }
    val isFull: Boolean get() = cells.none { it == 0 }
    val highest: Int get() = cells.maxOrNull() ?: 0
    val sum: Int get() = cells.sum()

    override fun equals(other: Any?): Boolean = other is Board && other.size == size && other.cells.contentEquals(cells)
    override fun hashCode(): Int = cells.contentHashCode() * 31 + size

    override fun toString(): String = buildString {
        val w = maxOf(1, highest.toString().length)
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (c > 0) append(' ')
                val v = this@Board[r, c]
                append((if (v == 0) "." else v.toString()).padStart(w))
            }
            if (r < size - 1) append('\n')
        }
    }

    companion object {
        /** Parses rows of whitespace separated numbers; "." , "_" or "0" mark an empty square. */
        fun parse(text: String): Board {
            val rows = text.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
                .map { line -> line.split(Regex("\\s+")).map { tok -> if (tok == "." || tok == "_") 0 else tok.toInt() } }
            val n = rows.size
            require(rows.all { it.size == n }) { "board must be square" }
            return Board(n, rows.flatten().toIntArray())
        }

        /** Spreadsheet-style name of a square: column letter then row number, e.g. "C2". */
        fun cellName(size: Int, index: Int): String {
            val r = index / size
            val c = index % size
            return "${'A' + c}${r + 1}"
        }
    }
}

/** Precomputed diamond-shaped neighbourhoods on an n x n grid. */
object Geometry {
    private val cache = ConcurrentHashMap<Long, Array<IntArray>>()

    fun distance(r1: Int, c1: Int, r2: Int, c2: Int): Int = abs(r1 - r2) + abs(c1 - c2)

    fun distance(size: Int, a: Int, b: Int): Int = abs(a / size - b / size) + abs(a % size - b % size)

    /** zone(size, k)[i] = all squares other than i whose Manhattan distance to i is at most k. */
    fun zone(size: Int, k: Int): Array<IntArray> {
        val radius = minOf(k, 2 * size - 2)
        return cache.getOrPut(size.toLong() shl 32 or radius.toLong()) {
            Array(size * size) { i ->
                val r = i / size
                val c = i % size
                val out = ArrayList<Int>()
                for (rr in maxOf(0, r - radius)..minOf(size - 1, r + radius)) {
                    val rem = radius - abs(rr - r)
                    for (cc in maxOf(0, c - rem)..minOf(size - 1, c + rem)) {
                        if (rr != r || cc != c) out.add(rr * size + cc)
                    }
                }
                out.toIntArray()
            }
        }
    }
}

/** Two equal numbers that are too close together. */
data class Conflict(val a: Int, val b: Int, val value: Int, val distance: Int)

data class Validation(
    val size: Int,
    val emptyCount: Int,
    val conflicts: List<Conflict>,
    val badValues: List<Int>,
    val highest: Int,
    val sum: Int,
) {
    /** No two equal numbers are too close and every entry is a positive integer (empty squares allowed). */
    val isValid: Boolean get() = conflicts.isEmpty() && badValues.isEmpty()

    /** Every square is filled and the board is valid. Only such boards may be scored. */
    val isComplete: Boolean get() = isValid && emptyCount == 0
}

/** The rules of the game. Everything here is pure and independent of any solver. */
object Rules {
    fun distance(r1: Int, c1: Int, r2: Int, c2: Int): Int = Geometry.distance(r1, c1, r2, c2)

    /**
     * Squares that would clash with [value] placed on [index]: other squares holding the same value at
     * Manhattan distance <= value. The square itself is never reported, so replacing a number cannot
     * conflict with the number being replaced.
     */
    fun conflictsFor(board: Board, index: Int, value: Int): List<Int> {
        if (value <= 0) return emptyList()
        val out = ArrayList<Int>(2)
        for (j in Geometry.zone(board.size, value)[index]) if (board.cells[j] == value) out.add(j)
        return out
    }

    fun isLegal(board: Board, index: Int, value: Int): Boolean {
        if (value <= 0) return false
        for (j in Geometry.zone(board.size, value)[index]) if (board.cells[j] == value) return false
        return true
    }

    /** Values in 1..maxValue that may be placed on [index] given the rest of the board. */
    fun legalValues(board: Board, index: Int, maxValue: Int): List<Int> =
        (1..maxValue).filter { isLegal(board, index, it) }

    /** Squares (empty or not) where [value] may be placed right now. */
    fun legalSquares(board: Board, value: Int): List<Int> =
        board.cells.indices.filter { board.cells[it] != value && isLegal(board, it, value) }

    /**
     * For each square, how many existing copies of [value] (other than the square itself) are too close
     * for [value] to be placed there. 0 means the square is legal for [value].
     */
    fun exclusionCounts(board: Board, value: Int): IntArray {
        val counts = IntArray(board.cells.size)
        if (value <= 0) return counts
        val zone = Geometry.zone(board.size, value)
        for (i in board.cells.indices) if (board.cells[i] == value) for (j in zone[i]) counts[j]++
        return counts
    }

    fun allConflicts(board: Board): List<Conflict> {
        val out = ArrayList<Conflict>()
        val n = board.size
        for (i in board.cells.indices) {
            val v = board.cells[i]
            if (v <= 0) continue
            for (j in Geometry.zone(n, v)[i]) {
                if (j > i && board.cells[j] == v) out.add(Conflict(i, j, v, Geometry.distance(n, i, j)))
            }
        }
        return out
    }

    fun validate(board: Board): Validation = Validation(
        size = board.size,
        emptyCount = board.cells.count { it == 0 },
        conflicts = allConflicts(board),
        badValues = board.cells.indices.filter { board.cells[it] < 0 },
        highest = board.highest,
        sum = board.sum,
    )

    /** Human-readable explanation of a single conflict. */
    fun explain(size: Int, index: Int, other: Int, value: Int): String {
        val d = Geometry.distance(size, index, other)
        val steps = if (d == 1) "1 step" else "$d steps"
        return "Too close to the $value at ${Board.cellName(size, other)}: $steps away, needs at least ${value + 1}."
    }
}
