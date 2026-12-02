package com.keepyourdistance.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reads the bundled puzzle collection (assets/puzzles.json). */
object PuzzleBank {
    fun parse(json: String): List<Puzzle> = Json.parseToJsonElement(json).jsonArray.map {
        val o = it.jsonObject
        fun ints(key: String) = o.getValue(key).jsonPrimitive.content.split(",").map(String::toInt).toIntArray()
        Puzzle(
            id = o.getValue("id").jsonPrimitive.content,
            size = o.getValue("size").jsonPrimitive.int,
            maxValue = o.getValue("max").jsonPrimitive.int,
            givens = ints("givens"),
            solution = ints("solution"),
            unique = o.getValue("unique").jsonPrimitive.boolean,
            level = o.getValue("level").jsonPrimitive.int,
        )
    }
}
