package com.keepyourdistance.engine

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private fun board(n: Int, vararg placed: Triple<Int, Int, Int>) = Board(n).also { b -> placed.forEach { (r, c, v) -> b[r, c] = v } }
    private fun legal(b: Board, r: Int, c: Int, v: Int) = Rules.isLegal(b, r * b.size + c, v)

    @Test fun manhattanDistance() {
        assertEquals(0, Rules.distance(2, 3, 2, 3))
        assertEquals(1, Rules.distance(0, 0, 0, 1))
        assertEquals(2, Rules.distance(0, 0, 1, 1))
        assertEquals(7, Rules.distance(0, 0, 3, 4))
        assertEquals(7, Rules.distance(3, 4, 0, 0))
        assertEquals(5, Rules.distance(4, 1, 1, 3))
        assertEquals(3, Geometry.distance(5, 0, 5 * 1 + 2))
    }

    @Test fun adjacentOnesRejected() {
        val b = board(5, Triple(2, 2, 1))
        assertFalse(legal(b, 2, 3, 1)); assertFalse(legal(b, 2, 1, 1))
        assertFalse(legal(b, 1, 2, 1)); assertFalse(legal(b, 3, 2, 1))
    }

    @Test fun diagonalOnesAccepted() {
        val b = board(5, Triple(2, 2, 1))
        assertTrue(legal(b, 1, 1, 1)); assertTrue(legal(b, 3, 3, 1))
        assertTrue(legal(b, 1, 3, 1)); assertTrue(legal(b, 3, 1, 1))
        assertTrue(legal(b, 2, 4, 1))
    }

    @Test fun twosAtDistanceTwoRejectedThreeAccepted() {
        val b = board(6, Triple(2, 2, 2))
        assertFalse(legal(b, 2, 4, 2)); assertFalse(legal(b, 3, 3, 2)); assertFalse(legal(b, 2, 3, 2))
        assertTrue(legal(b, 2, 5, 2)); assertTrue(legal(b, 3, 4, 2)); assertTrue(legal(b, 4, 3, 2))
    }

    @Test fun threesAtDistanceThreeRejectedFourAccepted() {
        val b = board(7, Triple(0, 0, 3))
        assertFalse(legal(b, 0, 3, 3)); assertFalse(legal(b, 1, 2, 3)); assertFalse(legal(b, 3, 0, 3))
        assertTrue(legal(b, 0, 4, 3)); assertTrue(legal(b, 2, 2, 3)); assertTrue(legal(b, 1, 3, 3))
    }

    @Test fun generalRuleDistanceMustExceedValue() {
        for (k in 1..12) {
            val b = board(14, Triple(0, 0, k))
            for (i in 1 until 14 * 14) {
                val d = Geometry.distance(14, 0, i)
                assertEquals("k=$k d=$d", d > k, Rules.isLegal(b, i, k))
            }
        }
    }

    @Test fun differentIntegersCanBeAdjacent() {
        val b = board(4, Triple(1, 1, 3))
        for (v in listOf(1, 2, 4, 5, 9)) assertTrue(legal(b, 1, 2, v))
        b[1, 2] = 2
        assertTrue(Rules.validate(b).isValid)
    }

    @Test fun replacingASquareDoesNotConflictWithItself() {
        val b = board(5, Triple(2, 2, 3))
        assertTrue("same value on its own square", legal(b, 2, 2, 3))
        assertTrue(Rules.conflictsFor(b, 2 * 5 + 2, 3).isEmpty())
        // Replacing the 3 by a 1 is fine even though a 1 next to another 1 would not be.
        b[2, 3] = 1
        assertFalse(legal(b, 2, 2, 1))
        b[2, 3] = 0
        assertTrue(legal(b, 2, 2, 1))
        // A lone 2 being replaced by 2 elsewhere-in-zone is blocked only by OTHER copies.
        val g = GameState(5, "classic", "t")
        assertTrue(g.place(12, 2) is PlaceResult.Placed)
        assertTrue(g.place(12, 2) is PlaceResult.Unchanged)
        assertTrue(g.place(12, 4) is PlaceResult.Placed)
        assertTrue("old 2 is gone, so its zone is free", g.place(13, 2) is PlaceResult.Placed)
    }

    @Test fun erasingUpdatesExclusionZones() {
        val g = GameState(5, "classic", "t")
        g.place(12, 2)
        var z = Rules.exclusionCounts(g.board, 2)
        assertEquals(12, z.count { it > 0 })   // diamond of radius 2 minus the centre
        assertEquals(0, z[12])
        assertTrue(g.place(13, 2) is PlaceResult.Illegal)
        g.erase(12)
        z = Rules.exclusionCounts(g.board, 2)
        assertTrue(z.all { it == 0 })
        assertTrue(g.place(13, 2) is PlaceResult.Placed)
    }

    @Test fun overlappingZonesAreCounted() {
        val b = board(7, Triple(3, 0, 2), Triple(3, 3, 2))
        val z = Rules.exclusionCounts(b, 2)
        assertEquals(2, z[3 * 7 + 1]); assertEquals(2, z[3 * 7 + 2])
        assertEquals(1, z[3 * 7 + 5]); assertEquals(0, z[3 * 7 + 6])
        assertEquals(0, z[3 * 7 + 0]) // the two 2s are 3 apart: neither lies in the other's zone
    }

    @Test fun conflictsNameTheOffender() {
        val b = board(5, Triple(0, 0, 3))
        val c = Rules.conflictsFor(b, 0 * 5 + 3, 3)
        assertEquals(listOf(0), c)
        val msg = Rules.explain(5, 3, 0, 3)
        assertTrue(msg, msg.contains("A1") && msg.contains("3 steps") && msg.contains("at least 4"))
    }

    @Test fun knownValidArrangementsAccepted() {
        val b3 = Board.parse("2 1 3\n1 4 1\n3 1 2")
        val b4 = Board.parse("1 2 1 3\n3 1 4 1\n1 5 1 2\n2 1 3 1")
        for (b in listOf(b3, b4)) assertTrue(Rules.validate(b).isComplete)
        assertEquals(4, b3.highest); assertEquals(5, b4.highest)
        assertEquals(Outcome.OPTIMAL, Scoring.score(b3)!!.outcome)
        assertEquals(3, Scoring.score(b4)!!.stars)
    }

    @Test fun invalidCompletedBoardsRejected() {
        val bad = Board.parse("1 1 3\n1 4 1\n3 1 2")
        val v = Rules.validate(bad)
        assertFalse(v.isValid); assertFalse(v.isComplete)
        assertNull(Scoring.score(bad))
        val twos = Board.parse("2 1 2\n1 3 1\n4 1 5") // 2s at distance 2
        assertEquals(listOf(Conflict(0, 2, 2, 2)), Rules.validate(twos).conflicts)
        assertNull(Scoring.score(twos))
    }

    @Test fun incompleteBoardsAreNeverScored() {
        val b = Board.parse("2 1 3\n1 . 1\n3 1 2")
        assertTrue(Rules.validate(b).isValid)
        assertFalse(Rules.validate(b).isComplete)
        assertNull(Scoring.score(b))
    }

    @Test fun oeisExampleGridsAreValidAndMatchTargets() {
        val text = javaClass.getResource("/oeis_a362580_grids.txt")!!.readText()
        val blocks = text.trim().split(Regex("\\n\\s*\\n"))
        assertEquals(8, blocks.size)
        for (block in blocks) {
            val lines = block.trim().lines()
            val (n, k) = lines[0].trim().split(Regex("\\s+")).map { it.toInt() }
            val b = Board.parse(lines.drop(1).joinToString("\n"))
            assertEquals(n, b.size)
            assertTrue("n=$n", Rules.validate(b).isComplete)
            assertEquals(k, b.highest)
            assertTrue("published value for n=$n must not exceed this example", Targets.of(n).value <= k)
        }
    }

    /** Explicit 11-colouring of the 11 x 11 grid from D. Musachio's note linked at OEIS A362580 (2026). */
    @Test fun elevenByElevenWithElevenNumbers() {
        val b = Board.parse(
            """
            3 1 2 1 9 1 3 1 2 1 11
            1 4 1 3 1 2 1 4 1 8 1
            2 1 6 1 5 1 7 1 3 1 2
            1 3 1 2 1 3 1 2 1 5 1
            5 1 8 1 4 1 10 1 6 1 3
            1 2 1 3 1 2 1 3 1 2 1
            3 1 7 1 11 1 5 1 9 1 4
            1 4 1 2 1 3 1 2 1 3 1
            2 1 3 1 6 1 4 1 7 1 2
            1 9 2 5 1 2 1 3 1 5 1
            3 10 1 4 3 1 8 1 2 1 6
            """.trimIndent()
        )
        val v = Rules.validate(b)
        assertTrue(v.conflicts.toString(), v.isComplete)
        assertEquals(11, v.highest)
        assertEquals(Targets.of(11).value, v.highest)
    }

    @Test fun scoringStarsAndOutcomes() {
        // 3 x 3 with highest 5 (one above optimum) and highest 6.
        val two = Board.parse("2 1 3\n1 5 1\n3 1 2")
        assertEquals(2, Scoring.score(two)!!.stars)
        val one = Board.parse("2 1 3\n1 6 1\n3 1 2")
        assertEquals(1, Scoring.score(one)!!.stars)
        assertEquals(Outcome.COMPLETED, Scoring.score(one)!!.outcome)
        assertEquals(20, Scoring.score(one)!!.sum)
        assertTrue(Targets.of(8).proven); assertTrue(Targets.of(11).proven)
        assertFalse(Targets.of(12).proven); assertEquals(15, Targets.of(20).value)
        assertTrue(Scoring.better(7, 40, 99, 8, 30, 1)); assertTrue(Scoring.better(7, 39, 99, 7, 40, 1))
    }
}
