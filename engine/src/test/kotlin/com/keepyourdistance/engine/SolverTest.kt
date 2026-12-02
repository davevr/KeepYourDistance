package com.keepyourdistance.engine

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.random.Random

class SolverTest {
    private val published = mapOf(2 to 3, 3 to 4, 4 to 5, 5 to 7, 6 to 8, 7 to 9, 8 to 9, 9 to 10, 10 to 11)

    @Test fun targetsMatchPublishedTable() {
        for ((n, k) in published) { assertEquals(k, Targets.of(n).value); assertTrue(Targets.of(n).proven) }
        assertEquals(mapOf(12 to 12, 13 to 13, 14 to 13, 15 to 14), (12..15).associateWith { Targets.of(it).value })
    }

    /** Exhaustive proof: K-1 is impossible and K is achievable. */
    @Test fun optimumVerifiedExhaustivelyForSmallGrids() {
        for (n in 2..6) {
            val m = Solver.minimize(n)
            assertTrue(m.proven)
            assertEquals("n=$n", published[n], m.value)
            assertTrue(Rules.validate(m.solution!!).isComplete)
            assertEquals(SolveStatus.UNSATISFIABLE, Solver.solve(Board(n), m.value - 1).status)
        }
    }

    /** Slower exhaustive proofs; run with -PslowTests. */
    @Test fun optimumVerifiedExhaustivelyForSevenAndEight() {
        assumeTrue(System.getProperty("kyd.slow") == "true")
        for (n in 7..8) {
            val m = Solver.minimize(n)
            assertTrue(m.proven); assertEquals(published[n], m.value)
        }
    }

    @Test fun solutionsExistAtPublishedValuesForSevenAndEight() {
        for (n in 7..8) {
            val r = Solver.solve(Board(n), published.getValue(n), SolveLimits.time(60_000))
            assertEquals("n=$n", SolveStatus.SOLVED, r.status)
            val v = Rules.validate(r.solution!!)
            assertTrue(v.isComplete); assertTrue(v.highest <= published.getValue(n))
        }
    }

    @Test fun timeoutIsUnknownNeverImpossible() {
        // 9 numbers on a 9 x 9 grid is impossible, but that cannot be shown in 50 nodes.
        val r = Solver.solve(Board(9), 9, SolveLimits.nodes(50))
        assertEquals(SolveStatus.UNKNOWN, r.status)
        val c = Solver.count(Board(6), 8, 1_000_000, SolveLimits.nodes(2_000))
        assertFalse(c.exhaustive)
        assertFalse(Solver.hasUniqueSolution(Board(6), 8, SolveLimits.nodes(100)))
    }

    @Test fun cancellationStopsTheSearch() {
        var polls = 0
        val t0 = System.currentTimeMillis()
        val r = Solver.solve(Board(12), 11, SolveLimits(cancelled = { ++polls > 3 }))
        assertEquals(SolveStatus.UNKNOWN, r.status)
        assertTrue(System.currentTimeMillis() - t0 < 5_000)
    }

    @Test fun contradictoryBoardsAreUnsatisfiable() {
        val b = Board(3); b[0, 0] = 1; b[0, 1] = 1
        assertEquals(SolveStatus.UNSATISFIABLE, Solver.solve(b, 9).status)
        val c = Board(3); c[0, 0] = 7
        assertEquals(SolveStatus.UNSATISFIABLE, Solver.solve(c, 4).status)
    }

    @Test fun enumerationCountsMatchExhaustiveResults() {
        // Optimal arrangements, and classes up to the 8 symmetries (established by exhaustive search).
        val expected = mapOf(2 to (4 to 1), 3 to (2 to 1), 4 to (8 to 2), 5 to (4048 to 532))
        for ((n, e) in expected) {
            val k = published.getValue(n)
            val keys = HashSet<String>()
            var total = 0
            assertTrue(Solver.enumerate(Board(n), k) { cells ->
                assertTrue(Rules.validate(Board(n, cells)).isComplete)
                if (cells.max() == k) { total++; keys.add(Symmetry.canonical(n, cells).joinToString(",")) }
                false
            })
            assertEquals("n=$n", e, total to keys.size)
            assertEquals(Discovery.totalFor(n), keys.size)
        }
    }

    @Test fun symmetryCanonicalisation() {
        val b = Board.parse("1 2 1 3\n3 1 4 1\n1 5 1 2\n2 1 3 1")
        val images = Symmetry.all(4, b.cells)
        assertEquals(8, images.size)
        assertEquals(8, Symmetry.all(3, intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9)).map { it.toList() }.toSet().size)
        val key = Symmetry.canonicalKey(b)
        for (img in images) {
            assertTrue(Rules.validate(Board(4, img)).isComplete)
            assertEquals(key, Symmetry.canonicalKey(Board(4, img)))
            assertTrue(Symmetry.equivalent(b, Board(4, img)))
        }
        // Rotation by 90 degrees moves the top-left corner to the top-right corner.
        val r = Symmetry.transform(3, intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9), 1)
        assertArrayEquals(intArrayOf(7, 4, 1, 8, 5, 2, 9, 6, 3), r)
        assertArrayEquals(intArrayOf(3, 2, 1, 6, 5, 4, 9, 8, 7), Symmetry.transform(3, intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9), 4))
        // Swapping numbers is NOT a symmetry: different numbers have different rules.
        val swapped = Board(4, b.cells.map { when (it) { 1 -> 2; 2 -> 1; else -> it } }.toIntArray())
        assertFalse(Symmetry.equivalent(b, swapped))
        assertFalse(Rules.validate(swapped).isValid)
    }

    @Test fun generatedPuzzlesAreSolvableAndUnique() {
        for (seed in 1..12) {
            val size = 4 + seed % 3
            val max = Targets.of(size).value + seed % 2
            val p = Generator.generate("t$seed", size, max, Random(seed), maxLevel = 1 + seed % 4)!!
            val givens = Board(size, p.givens)
            assertTrue(Rules.validate(givens).isValid)
            assertTrue(Rules.validate(Board(size, p.solution)).isComplete)
            assertTrue(p.solution.max() <= max)
            for (i in p.givens.indices) if (p.givens[i] != 0) assertEquals(p.solution[i], p.givens[i])
            val c = Solver.count(givens, max, 2)
            assertTrue(c.exhaustive); assertEquals(1, c.count)
            assertEquals(Board(size, p.solution), c.first)
            assertTrue(p.level <= 1 + seed % 4)
        }
    }

    @Test fun bundledPuzzlesAreVerifiedUniqueAndGraded() {
        val file = java.io.File("../app/src/main/assets/puzzles.json")
        val puzzles = PuzzleBank.parse(file.readText())
        assertTrue(puzzles.size >= 40)
        assertEquals(puzzles.size, puzzles.map { it.id }.toSet().size)
        for (p in puzzles) {
            val c = Solver.count(Board(p.size, p.givens), p.maxValue, 2)
            assertTrue(p.id, c.exhaustive && c.count == 1)
            assertArrayEquals(p.id, p.solution, c.first!!.cells)
            assertEquals(p.id, p.level, Logic.grade(Board(p.size, p.givens), p.maxValue).level)
        }
        assertEquals(setOf(1, 2, 3, 4), puzzles.map { it.level }.toSet())
    }

    @Test fun dailyChallengesAreDeterministicAndSolvable() {
        for (day in 20800L..20830L) {
            val a = Generator.daily(day)
            val b = Generator.daily(day)
            assertArrayEquals(a.givens, b.givens); assertArrayEquals(a.solution, b.solution)
            assertTrue(Rules.validate(Board(a.size, a.solution)).isComplete)
            assertTrue(a.solution.max() <= a.maxValue)
            for (i in a.givens.indices) if (a.givens[i] != 0) assertEquals(a.solution[i], a.givens[i])
            assertTrue(a.clueCount in 1 until a.size * a.size)
            if (a.unique) assertTrue("day $day", Solver.hasUniqueSolution(Board(a.size, a.givens), a.maxValue))
        }
        assertFalse(Generator.daily(20800).givens.contentEquals(Generator.daily(20807).givens))
    }

    @Test fun gradingReflectsReasoning() {
        // One empty square with one candidate: pure forced move.
        val easy = Board.parse("2 1 3\n1 . 1\n3 1 2")
        val g = Logic.grade(easy, 4)
        assertTrue(g.solved); assertEquals(1, g.level)
        // An empty 5 x 5 grid has thousands of completions: logic alone cannot finish it.
        assertFalse(Logic.grade(Board(5), 7).solved)
    }

    @Test fun hintsDistinguishLegalFromCompletable() {
        // 3 x 3, limit 4. Centre must be the 4 in every completion.
        val b = Board.parse("2 1 3\n1 . 1\n3 1 .")
        val h = Hints.analyze(b, null, 4, SolveLimits.NONE, preferredCell = 4)
        assertEquals(SolveStatus.SOLVED, h.status)
        assertEquals(4, h.cell)
        assertEquals(4, h.forcedValue); assertEquals(4, h.suggestedValue)
        assertEquals(Verdict.BLOCKED, h.reports[0].verdict)   // 1 touches a 1
        assertTrue(h.reports[0].blockers.isNotEmpty())
        assertEquals(Verdict.BLOCKED, h.reports[1].verdict)   // 2 is two steps from the corner 2
        // On an empty 3 x 3 grid a 2 in the centre is legal but can never be completed within 4.
        val e = Hints.analyze(Board(3), null, 4, SolveLimits.NONE, preferredCell = 4)
        assertEquals(listOf(1, 2, 3, 4), e.locallyLegal)
        assertEquals(Verdict.DEAD_END, e.reports[1].verdict)
        assertEquals(Verdict.POSSIBLE, e.reports[3].verdict)
        // A dead end is detected and a culprit square is named.
        val dead = Board(3); dead[1, 1] = 2
        val d = Hints.analyze(dead, null, 4, SolveLimits.NONE)
        assertEquals(SolveStatus.UNSATISFIABLE, d.status); assertEquals(4, d.culprit)
        // Out of budget means unknown.
        val u = Hints.analyze(Board(9), null, 9, SolveLimits.nodes(20))
        assertEquals(SolveStatus.UNKNOWN, u.status)
        assertTrue(u.reports.none { it.verdict == Verdict.DEAD_END })
    }

    @Test fun largeGridsRemainResponsive() {
        val n = 20
        val g = GameState(n, "research", "r")
        val t0 = System.nanoTime()
        // Fill a 20 x 20 board greedily with the smallest legal number, recomputing every overlay each move.
        for (i in 0 until n * n) {
            var v = 1
            while (g.place(i, v) !is PlaceResult.Placed) v++
            Rules.exclusionCounts(g.board, v)
            g.highest; g.sum; g.percent
        }
        assertTrue(g.isComplete)
        repeat(50) { for (v in 1..20) Rules.exclusionCounts(g.board, v) }
        val json = g.toJson()
        assertArrayEquals(g.board.cells, GameState.fromJson(json)!!.board.cells)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("took $ms ms", ms < 3_000)
        // The solver gives up politely on a huge instance instead of hanging.
        val s0 = System.currentTimeMillis()
        Solver.solve(Board(20), 12, SolveLimits.time(300))
        assertTrue(System.currentTimeMillis() - s0 < 2_000)
    }
}
