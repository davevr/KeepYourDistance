package com.keepyourdistance.engine.tools

import com.keepyourdistance.engine.*
import java.io.File
import kotlin.random.Random

/**
 * Development tool: generates the bundled puzzle collection.
 * Every puzzle is carved from a solver-found solution and keeps a clue unless uniqueness was proven
 * without it, so each bundled puzzle has exactly one solution. Difficulty comes from [Logic.grade].
 */
fun main(args: Array<String>) {
    val out = File(args[0])
    val perLevel = 15
    // target level -> list of (size, maxValue); attempts are made round-robin until the quota is met.
    val plans = mapOf(
        1 to listOf(4 to 6, 4 to 7, 5 to 8, 5 to 9, 6 to 9),
        2 to listOf(4 to 6, 5 to 7, 5 to 8, 6 to 9, 7 to 10),
        3 to listOf(5 to 7, 6 to 8, 6 to 9, 7 to 10, 8 to 10),
        4 to listOf(5 to 7, 6 to 8, 7 to 9, 7 to 10, 8 to 10),
    )
    val chosen = ArrayList<Puzzle>()
    val seenKeys = HashSet<String>()
    for ((level, list) in plans) {
        val t0 = System.currentTimeMillis()
        val picked = ArrayList<Puzzle>()
        var attempt = 0
        while (picked.size < perLevel && attempt < 3000) {
            val (size, max) = list[attempt % list.size]
            val p = Generator.generate("tmp", size, max, Random(level * 1_000_003L + attempt * 7919L), maxLevel = level)
            attempt++
            if (p == null || p.level != level || p.clueCount < 2) continue
            // Skip puzzles equivalent (by symmetry) to one we already have.
            if (!seenKeys.add("$max:" + Symmetry.canonicalKey(Board(size, p.givens)))) continue
            // Independent re-check of the uniqueness claim with the backtracking solver.
            check(Solver.hasUniqueSolution(Board(size, p.givens), max)) { "not unique" }
            if (picked.count { it.size == size && it.maxValue == max } >= (perLevel + list.size - 1) / list.size) continue
            picked.add(p)
        }
        println("level $level: ${picked.size} puzzles in $attempt attempts (${System.currentTimeMillis() - t0} ms)")
        chosen.addAll(picked.sortedWith(compareBy({ it.size }, { it.maxValue }, { -it.clueCount })))
    }
    val json = chosen.mapIndexed { i, p ->
        val id = "p%03d".format(i + 1)
        """  {"id":"$id","size":${p.size},"max":${p.maxValue},"level":${p.level},"unique":true,""" +
            """"givens":"${p.givens.joinToString(",")}","solution":"${p.solution.joinToString(",")}"}"""
    }
    out.parentFile.mkdirs()
    out.writeText("[\n" + json.joinToString(",\n") + "\n]\n")
    println("wrote ${chosen.size} puzzles: " + chosen.groupingBy { it.level }.eachCount() + " sizes " + chosen.groupingBy { it.size }.eachCount())
}
