package com.keepyourdistance.engine

import kotlin.random.Random

/** A partially filled grid to be completed using only 1..maxValue. */
class Puzzle(
    val id: String,
    val size: Int,
    val maxValue: Int,
    val givens: IntArray,
    /** One verified completion. When [unique] is true it is the only one. */
    val solution: IntArray,
    /** True only if a solver exhaustively verified that there is exactly one completion. */
    val unique: Boolean,
    /** Reasoning grade, see [Grade]. */
    val level: Int,
) {
    val clueCount: Int get() = givens.count { it != 0 }
}

object Generator {
    /**
     * A random complete board using 1..maxValue, or null if none was found within the node budget.
     * Deterministic for a given [random] seed (budgets are in search nodes, never wall-clock time).
     */
    fun randomSolution(size: Int, maxValue: Int, random: Random, nodesPerTry: Long = 30_000, tries: Int = 40): Board? {
        repeat(tries) {
            val r = Solver.solve(Board(size), maxValue, SolveLimits.nodes(nodesPerTry), random)
            if (r.status == SolveStatus.SOLVED) return r.solution
        }
        return null
    }

    /**
     * Removes clues from [solution] in random order.
     * With [unique] = true a clue is only removed if the solver proves the puzzle still has exactly one
     * completion (an inconclusive check keeps the clue), so the result is always verified unique.
     * [maxLevel] below 4 additionally keeps the puzzle solvable by pure logic of at most that grade.
     * With [unique] = false, clues are removed until about [keepFraction] remain; many completions may exist.
     */
    fun carve(
        id: String, solution: Board, maxValue: Int, random: Random, unique: Boolean,
        nodesPerCheck: Long = 20_000, keepFraction: Double = 0.4, minClues: Int = 0, maxLevel: Int = 4,
    ): Puzzle {
        val n = solution.size
        val work = solution.copy()
        val order = work.cells.indices.shuffled(random)
        if (unique) {
            for (i in order) {
                if (work.filled <= minClues) break
                val keep = work.cells[i]
                work.cells[i] = 0
                // A puzzle the logical solver finishes is necessarily unique, so for capped difficulty
                // the grade check alone is the uniqueness proof.
                val ok = if (maxLevel < 4) Logic.grade(work, maxValue).let { it.solved && it.level <= maxLevel }
                else Solver.hasUniqueSolution(work, maxValue, SolveLimits.nodes(nodesPerCheck))
                if (!ok) work.cells[i] = keep
            }
        } else {
            val remove = (n * n * (1 - keepFraction)).toInt()
            for (i in order.take(remove)) work.cells[i] = 0
        }
        val grade = Logic.grade(work, maxValue)
        return Puzzle(id, n, maxValue, work.cells.copyOf(), solution.cells.copyOf(), unique, grade.level)
    }

    /** A verified-unique puzzle, or null if no base solution was found within budget. */
    fun generate(id: String, size: Int, maxValue: Int, random: Random, maxLevel: Int = 4): Puzzle? {
        val solution = randomSolution(size, maxValue, random) ?: return null
        return carve(id, solution, maxValue, random, unique = true, maxLevel = maxLevel)
    }

    /** Settings of a daily challenge by weekday (0 = Monday). */
    private class DailyPlan(val size: Int, val extra: Int, val unique: Boolean, val maxLevel: Int = 4)

    private val week = arrayOf(
        DailyPlan(4, 1, true, 1),   // Monday: gentle
        DailyPlan(5, 1, true, 1),
        DailyPlan(5, 0, true, 2),
        DailyPlan(6, 1, true, 2),
        DailyPlan(6, 0, true, 3),   // Friday: hard, still pure logic
        DailyPlan(7, 1, false),  // Saturday: open-ended, many completions
        DailyPlan(8, 1, false),  // Sunday
    )

    /** Size of the daily grid for a date and whether its solution is verified unique. */
    fun dailyShape(epochDay: Long): Pair<Int, Boolean> =
        week[Math.floorMod(epochDay + 3, 7L).toInt()].let { it.size to it.unique }

    /**
     * The daily challenge for a date given as days since 1970-01-01. Fully deterministic and offline:
     * the same date always yields the same puzzle on every device.
     */
    fun daily(epochDay: Long): Puzzle {
        val weekday = Math.floorMod(epochDay + 3, 7L).toInt() // 1970-01-01 was a Thursday
        val plan = week[weekday]
        val maxValue = Targets.of(plan.size).value + plan.extra
        val random = Random(epochDay * 2654435761L + 0x4B5944L)
        val id = "daily-$epochDay"
        var solution = randomSolution(plan.size, maxValue, random)
        var k = maxValue
        while (solution == null) { // practically unreachable; keeps the function total
            k++
            solution = randomSolution(plan.size, k, random)
        }
        // A random symmetry adds variety without affecting validity.
        solution = Board(plan.size, Symmetry.transform(plan.size, solution.cells, random.nextInt(Symmetry.COUNT)))
        return carve(id, solution, k, random, plan.unique, keepFraction = 0.42, maxLevel = plan.maxLevel)
    }
}
