package com.keepyourdistance.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Import and export of arrangements. Every import is validated independently by [Rules.validate]. */
object Formats {
    private val pretty = Json { prettyPrint = true }

    fun toText(board: Board): String = board.toString()

    fun toCsv(board: Board): String = (0 until board.size).joinToString("\n") { r ->
        (0 until board.size).joinToString(",") { c -> board[r, c].let { if (it == 0) "" else it.toString() } }
    }

    fun toJson(board: Board, name: String? = null): String {
        val v = Rules.validate(board)
        val t = Targets.of(board.size)
        val obj = buildJsonObject {
            put("format", "keep-your-distance")
            put("version", 1)
            if (name != null) put("name", name)
            put("size", board.size)
            put("rule", "equal numbers k must be at Manhattan distance > k")
            put("highest", v.highest)
            put("sum", v.sum)
            put("complete", v.isComplete)
            put("valid", v.isValid)
            put("emptySquares", v.emptyCount)
            put("publishedValue", t.value)
            put("publishedValueIsProvenOptimum", t.proven)
            put("cells", buildJsonArray {
                for (r in 0 until board.size) add(buildJsonArray { for (c in 0 until board.size) add(JsonPrimitive(board[r, c])) })
            })
        }
        return pretty.encodeToString(JsonObject.serializer(), obj)
    }

    class ImportResult(val board: Board?, val name: String?, val validation: Validation?, val error: String?)

    /** Detects JSON, CSV or plain text and parses it. Never throws; problems are reported in [ImportResult.error]. */
    fun import(text: String): ImportResult {
        val t = text.trim().removePrefix("﻿")
        if (t.isEmpty()) return ImportResult(null, null, null, "Nothing to import.")
        return try {
            var name: String? = null
            val rows: List<List<Int>> = if (t.startsWith("{") || t.startsWith("[")) {
                val el = Json.parseToJsonElement(t)
                val arr: JsonArray = if (el is JsonArray) el else {
                    name = (el.jsonObject["name"] as? JsonPrimitive)?.content
                    el.jsonObject["cells"]?.jsonArray ?: return ImportResult(null, null, null, "JSON has no \"cells\" array.")
                }
                arr.map { row -> row.jsonArray.map { it.jsonPrimitive.int } }
            } else {
                t.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
                    val parts = if (line.contains(',') || line.contains(';')) line.split(',', ';').map { it.trim() }
                    else line.split(Regex("\\s+"))
                    parts.map { p -> if (p.isEmpty() || p == "." || p == "_" || p == "-") 0 else p.toInt() }
                }
            }
            val n = rows.size
            when {
                rows.any { it.size != n } -> ImportResult(null, name, null, "The grid must be square: found $n rows but a row with ${rows.first { it.size != n }.size} entries.")
                n > 40 -> ImportResult(null, name, null, "Grids larger than 40 × 40 are not supported.")
                rows.any { r -> r.any { it < 0 || it > 62 } } -> ImportResult(null, name, null, "Entries must be whole numbers from 1 to 62 (or empty).")
                else -> {
                    val b = Board(n, rows.flatten().toIntArray())
                    ImportResult(b, name, Rules.validate(b), null)
                }
            }
        } catch (e: Exception) {
            ImportResult(null, null, null, "Could not read this as JSON, CSV or a text grid.")
        }
    }

    /** Short report used when importing or exporting. */
    fun describe(v: Validation): String = buildString {
        val t = Targets.of(v.size)
        append("${v.size} × ${v.size} grid, highest number ${v.highest}, sum ${v.sum}. ")
        when {
            !v.isValid -> append("Invalid: ${v.conflicts.size} pair(s) of equal numbers are too close.")
            v.emptyCount > 0 -> append("Valid so far, ${v.emptyCount} empty square(s).")
            t.proven && v.highest == t.value -> append("Complete and optimal (proven minimum ${t.value}).")
            t.proven -> append("Complete and valid (proven minimum is ${t.value}).")
            v.highest < t.value -> append("Complete and valid — below the published upper bound ${t.value}. A candidate discovery that needs independent verification.")
            v.highest == t.value -> append("Complete and valid — matches the published upper bound ${t.value}.")
            else -> append("Complete and valid (published upper bound is ${t.value}).")
        }
    }
}
