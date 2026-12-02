package com.keepyourdistance.engine

/** The eight symmetries of a square (rotations and reflections). Numbers are never relabelled. */
object Symmetry {
    const val COUNT = 8

    /** Applies symmetry [t] (0..7) to a row-major size x size array. t = 0 is the identity. */
    fun transform(size: Int, cells: IntArray, t: Int): IntArray {
        val out = IntArray(cells.size)
        val m = size - 1
        for (r in 0 until size) for (c in 0 until size) {
            val (rr, cc) = when (t) {
                0 -> r to c            // identity
                1 -> c to m - r        // rotate 90
                2 -> m - r to m - c    // rotate 180
                3 -> m - c to r        // rotate 270
                4 -> r to m - c        // mirror left-right
                5 -> m - r to c        // mirror top-bottom
                6 -> c to r            // transpose
                else -> m - c to m - r // anti-transpose
            }
            out[rr * size + cc] = cells[r * size + c]
        }
        return out
    }

    fun all(size: Int, cells: IntArray): List<IntArray> = (0 until COUNT).map { transform(size, cells, it) }

    /** Lexicographically smallest of the eight images: equal for boards that differ by a symmetry. */
    fun canonical(size: Int, cells: IntArray): IntArray {
        var best = cells
        for (t in 1 until COUNT) {
            val x = transform(size, cells, t)
            if (compare(x, best) < 0) best = x
        }
        return best.copyOf()
    }

    fun canonical(board: Board): Board = Board(board.size, canonical(board.size, board.cells))

    /** Compact text key of the canonical form, usable as a collection id. */
    fun canonicalKey(board: Board): String = canonical(board.size, board.cells).joinToString(",")

    fun equivalent(a: Board, b: Board): Boolean =
        a.size == b.size && canonical(a.size, a.cells).contentEquals(canonical(b.size, b.cells))

    private fun compare(a: IntArray, b: IntArray): Int {
        for (i in a.indices) if (a[i] != b[i]) return a[i].compareTo(b[i])
        return 0
    }
}
