package com.keepyourdistance.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

sealed class PlaceResult {
    object Placed : PlaceResult()
    object Unchanged : PlaceResult()
    object Locked : PlaceResult()
    object AboveLimit : PlaceResult()
    class Illegal(val conflicts: List<Int>) : PlaceResult()
}

/**
 * The state of one game: board, fixed clues, undo/redo history and statistics.
 * The board is kept valid at all times: illegal placements are rejected, never stored.
 */
class GameState(
    val size: Int,
    /** "classic", "daily", "puzzle", "discovery", "research" or "tutorial". */
    val mode: String,
    val id: String,
    /** Highest number the player may use (puzzle modes), or 0 for no limit. */
    val maxAllowed: Int = 0,
    givens: IntArray? = null,
) {
    val board = Board(size, givens)
    val locked = BooleanArray(size * size) { givens != null && givens[it] != 0 }
    private val undoStack = ArrayList<IntArray>() // [index, old, new]
    private val redoStack = ArrayList<IntArray>()

    var title: String = ""
    var moves = 0
    var undoCount = 0
    var hintsUsed = 0
    var elapsedMs = 0L
    var completedAt = 0L

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val highest: Int get() = board.highest
    val sum: Int get() = board.sum
    val filled: Int get() = board.filled
    val percent: Int get() = filled * 100 / (size * size)

    /** Full and valid. Computed from scratch so an invalid or unfinished board can never count as done. */
    val isComplete: Boolean get() = Rules.validate(board).isComplete

    fun place(index: Int, value: Int): PlaceResult {
        if (locked[index]) return PlaceResult.Locked
        if (value < 1) return PlaceResult.Unchanged
        if (maxAllowed in 1 until value) return PlaceResult.AboveLimit
        if (board.cells[index] == value) return PlaceResult.Unchanged
        val conflicts = Rules.conflictsFor(board, index, value)
        if (conflicts.isNotEmpty()) return PlaceResult.Illegal(conflicts)
        apply(index, value)
        return PlaceResult.Placed
    }

    fun erase(index: Int): PlaceResult {
        if (locked[index]) return PlaceResult.Locked
        if (board.cells[index] == 0) return PlaceResult.Unchanged
        apply(index, 0)
        return PlaceResult.Placed
    }

    private fun apply(index: Int, value: Int) {
        undoStack.add(intArrayOf(index, board.cells[index], value))
        redoStack.clear()
        board.cells[index] = value
        moves++
    }

    fun undo(): Boolean {
        val m = undoStack.removeLastOrNull() ?: return false
        board.cells[m[0]] = m[1]
        redoStack.add(m)
        undoCount++
        return true
    }

    fun redo(): Boolean {
        val m = redoStack.removeLastOrNull() ?: return false
        board.cells[m[0]] = m[2]
        undoStack.add(m)
        return true
    }

    /** Squares the player changed, most recent first (filled, unlocked squares only). */
    fun recentCells(): List<Int> =
        undoStack.asReversed().map { it[0] }.distinct().filter { board.cells[it] != 0 && !locked[it] }

    /** Clears every square the player filled and resets statistics. Clues stay. */
    fun restart() {
        for (i in board.cells.indices) if (!locked[i]) board.cells[i] = 0
        undoStack.clear(); redoStack.clear()
        moves = 0; undoCount = 0; hintsUsed = 0; elapsedMs = 0; completedAt = 0
    }

    fun toJson(): String = buildJsonObject {
        put("v", 1)
        put("size", size)
        put("mode", mode)
        put("id", id)
        put("title", title)
        put("max", maxAllowed)
        put("cells", JsonArray(board.cells.map { JsonPrimitive(it) }))
        put("locked", JsonArray(locked.map { JsonPrimitive(it) }))
        put("undo", buildJsonArray { for (m in undoStack.takeLast(MAX_HISTORY)) for (x in m) add(JsonPrimitive(x)) })
        put("redo", buildJsonArray { for (m in redoStack.takeLast(MAX_HISTORY)) for (x in m) add(JsonPrimitive(x)) })
        put("moves", moves)
        put("undos", undoCount)
        put("hints", hintsUsed)
        put("elapsed", elapsedMs)
        put("completedAt", completedAt)
    }.toString()

    companion object {
        private const val MAX_HISTORY = 2000

        /** Restores a saved game, or returns null if the text is not a consistent save. */
        fun fromJson(text: String): GameState? = try {
            val o = Json.parseToJsonElement(text).jsonObject
            val size = o.getValue("size").jsonPrimitive.int
            val cells = o.getValue("cells").jsonArray.map { it.jsonPrimitive.int }.toIntArray()
            val locked = o.getValue("locked").jsonArray.map { it.jsonPrimitive.boolean }
            val givens = IntArray(cells.size) { if (locked[it]) cells[it] else 0 }
            val g = GameState(size, o.getValue("mode").jsonPrimitive.content, o.getValue("id").jsonPrimitive.content,
                o.getValue("max").jsonPrimitive.int, givens)
            cells.copyInto(g.board.cells)
            fun moves(key: String) = o.getValue(key).jsonArray.map { it.jsonPrimitive.int }.chunked(3).map { it.toIntArray() }
            g.undoStack.addAll(moves("undo"))
            g.redoStack.addAll(moves("redo"))
            g.title = o["title"]?.jsonPrimitive?.content ?: ""
            g.moves = o.getValue("moves").jsonPrimitive.int
            g.undoCount = o.getValue("undos").jsonPrimitive.int
            g.hintsUsed = o.getValue("hints").jsonPrimitive.int
            g.elapsedMs = o.getValue("elapsed").jsonPrimitive.long
            g.completedAt = o["completedAt"]?.jsonPrimitive?.long ?: 0L
            if (Rules.validate(g.board).isValid) g else null
        } catch (e: Exception) {
            null
        }
    }
}
