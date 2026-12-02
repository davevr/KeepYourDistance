package com.keepyourdistance.engine

/** How much reasoning a puzzle needs, measured by a human-style logical solver (not by clue count). */
data class Grade(
    /** 1 Easy: forced squares only. 2 Medium: a few what-if eliminations. 3 Hard: many. 4 Expert: deeper search. */
    val level: Int,
    val singles: Int,
    val eliminations: Int,
    val solved: Boolean,
) {
    val label: String get() = Grade.label(level)

    companion object {
        fun label(level: Int): String = when (level) {
            1 -> "Easy"
            2 -> "Medium"
            3 -> "Hard"
            else -> "Expert"
        }
    }
}

object Logic {
    /**
     * Solves like a person would: (a) fill squares with a single candidate; (b) when stuck, try a candidate,
     * follow the forced consequences, and eliminate it if a square ends up with no candidate.
     * A puzzle that resists both needs genuine search and is graded Expert.
     */
    fun grade(board: Board, maxValue: Int): Grade {
        val d = Domains(board.size, maxValue)
        if (!d.load(board)) return Grade(4, 0, 0, false)
        var singles = 0
        var elims = 0
        while (true) {
            val before = d.assigned
            if (!propagateSingles(d)) return Grade(4, singles, elims, false)
            singles += d.assigned - before
            if (d.assigned == d.cellCount) break
            if (!eliminateOne(d)) return Grade(4, singles, elims, false)
            elims++
        }
        val level = when {
            elims == 0 -> 1
            elims <= 3 -> 2
            else -> 3
        }
        return Grade(level, singles, elims, true)
    }

    /** Assigns every square that has exactly one candidate, repeatedly. False on contradiction. */
    fun propagateSingles(d: Domains): Boolean {
        var progress = true
        while (progress) {
            progress = false
            for (i in 0 until d.cellCount) {
                if (d.value[i] != 0) continue
                val m = d.dom[i]
                if (m == 0L) return false
                if (m and (m - 1) == 0L) {
                    if (!d.assign(i, java.lang.Long.numberOfTrailingZeros(m))) return false
                    progress = true
                }
            }
        }
        return true
    }

    /** Finds one candidate that leads to a contradiction via forced moves and removes it. */
    private fun eliminateOne(d: Domains): Boolean {
        // Try squares with the fewest candidates first, as a person would.
        val cells = (0 until d.cellCount).filter { d.value[it] == 0 }.sortedBy { java.lang.Long.bitCount(d.dom[it]) }
        for (i in cells) {
            var m = d.dom[i]
            while (m != 0L) {
                val v = java.lang.Long.numberOfTrailingZeros(m)
                m = m and (m - 1)
                val mark = d.mark()
                val ok = d.assign(i, v) && propagateSingles(d)
                d.undoTo(mark)
                if (!ok) {
                    d.remove(i, v)
                    return true
                }
            }
        }
        return false
    }
}
