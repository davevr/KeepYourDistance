package com.keepyourdistance.engine

import org.junit.Assert.*
import org.junit.Test

class GameStateTest {
    @Test fun undoAndRedoRestoreStates() {
        val g = GameState(4, "classic", "classic:4")
        g.place(0, 1); g.place(1, 2); g.place(0, 3) // replace
        val after = g.board.cells.copyOf()
        assertTrue(g.undo())
        assertEquals(1, g.board.cells[0])
        assertTrue(g.undo()); assertTrue(g.undo())
        assertTrue(g.board.cells.all { it == 0 })
        assertFalse(g.undo())
        assertTrue(g.redo()); assertTrue(g.redo()); assertTrue(g.redo())
        assertArrayEquals(after, g.board.cells)
        assertFalse(g.redo())
        g.undo()
        g.place(5, 4) // a new move clears redo
        assertFalse(g.canRedo)
        assertEquals(4, g.undoCount)
    }

    @Test fun eraseIsUndoable() {
        val g = GameState(3, "classic", "x")
        g.place(4, 4); g.erase(4)
        assertEquals(0, g.board.cells[4])
        g.undo()
        assertEquals(4, g.board.cells[4])
    }

    @Test fun highestIsComputedFromCurrentBoard() {
        val g = GameState(4, "classic", "x")
        g.place(0, 9); g.place(1, 2)
        assertEquals(9, g.highest)
        g.erase(0)
        assertEquals(2, g.highest)
        g.place(1, 1)
        assertEquals(1, g.highest)
    }

    @Test fun illegalPlacementsAreRejectedAndNotStored() {
        val g = GameState(4, "classic", "x")
        g.place(0, 1)
        val r = g.place(1, 1)
        assertTrue(r is PlaceResult.Illegal && r.conflicts == listOf(0))
        assertEquals(0, g.board.cells[1])
        assertEquals(1, g.moves)
    }

    @Test fun cluesAreLockedAndLimitIsEnforced() {
        val givens = IntArray(9).also { it[4] = 4 }
        val g = GameState(3, "puzzle", "p", maxAllowed = 4, givens = givens)
        assertTrue(g.place(4, 1) is PlaceResult.Locked)
        assertTrue(g.erase(4) is PlaceResult.Locked)
        assertTrue(g.place(0, 5) is PlaceResult.AboveLimit)
        g.place(0, 2); g.restart()
        assertEquals(4, g.board.cells[4]); assertEquals(0, g.board.cells[0])
    }

    @Test fun completionRequiresFullValidBoard() {
        val g = GameState(3, "classic", "x")
        val target = Board.parse("2 1 3\n1 4 1\n3 1 2")
        for (i in 0 until 8) { g.place(i, target.cells[i]); assertFalse(g.isComplete) }
        g.place(8, target.cells[8])
        assertTrue(g.isComplete)
        assertEquals(100, g.percent)
        g.erase(3)
        assertFalse(g.isComplete)
    }

    @Test fun saveAndRestorePreserveState() {
        val givens = IntArray(16).also { it[5] = 4; it[10] = 5 }
        val g = GameState(4, "puzzle", "p007", maxAllowed = 6, givens = givens)
        g.title = "Puzzle 7"
        g.place(0, 1); g.place(2, 1); g.place(3, 3); g.undo(); g.place(15, 2); g.erase(2); g.undo(); g.undo()
        g.elapsedMs = 123_456; g.hintsUsed = 2
        val r = GameState.fromJson(g.toJson())!!
        assertEquals(g.size, r.size); assertEquals(g.mode, r.mode); assertEquals(g.id, r.id)
        assertEquals(g.maxAllowed, r.maxAllowed); assertEquals(g.title, r.title)
        assertArrayEquals(g.board.cells, r.board.cells)
        assertArrayEquals(g.locked, r.locked)
        assertEquals(g.moves, r.moves); assertEquals(g.undoCount, r.undoCount)
        assertEquals(g.hintsUsed, r.hintsUsed); assertEquals(g.elapsedMs, r.elapsedMs)
        // History survives too: both copies behave identically under undo/redo.
        while (g.canRedo) { assertTrue(r.canRedo); g.redo(); r.redo(); assertArrayEquals(g.board.cells, r.board.cells) }
        while (g.canUndo) { assertTrue(r.canUndo); g.undo(); r.undo(); assertArrayEquals(g.board.cells, r.board.cells) }
        assertFalse(r.canUndo)
        assertEquals(g.toJson(), r.toJson())
    }

    @Test fun corruptSavesAreRejected() {
        assertNull(GameState.fromJson("not json"))
        assertNull(GameState.fromJson("{}"))
        val g = GameState(3, "classic", "x"); g.place(0, 1)
        val tampered = g.toJson().replace("\"cells\":[1,0", "\"cells\":[1,1")
        assertNull("a save with adjacent 1s must not load", GameState.fromJson(tampered))
    }

    @Test fun formatsRoundTripAndValidate() {
        val b = Board.parse("1 2 1 3\n3 1 4 1\n1 5 1 2\n2 1 3 .")
        for (text in listOf(Formats.toText(b), Formats.toCsv(b), Formats.toJson(b, "demo"))) {
            val r = Formats.import(text)
            assertNull(text, r.error)
            assertEquals(b, r.board)
            assertTrue(r.validation!!.isValid); assertFalse(r.validation!!.isComplete)
        }
        assertEquals("demo", Formats.import(Formats.toJson(b, "demo")).name)
        val bad = Formats.import("1,1\n2,3")
        assertNull(bad.error); assertFalse(bad.validation!!.isValid)
        assertNotNull(Formats.import("1 2 3\n4 5").error)
        assertNotNull(Formats.import("hello").error)
        assertNotNull(Formats.import("").error)
        assertTrue(Formats.describe(Rules.validate(Board.parse("2 1 3\n1 4 1\n3 1 2"))).contains("optimal"))
    }
}
