package com.keepyourdistance.engine.tools

import com.keepyourdistance.engine.*

/** Development tool: verifies optimum values and counts optimal arrangements up to symmetry. */
fun main(args: Array<String>) {
    val maxProve = args.getOrNull(0)?.toInt() ?: 6
    val maxEnum = args.getOrNull(1)?.toInt() ?: 5
    for (n in 2..maxProve) {
        val t0 = System.currentTimeMillis()
        val m = Solver.minimize(n, SolveLimits.time(600_000))
        println("n=$n minimum=${m.value} proven=${m.proven} published=${Targets.of(n).value} (${System.currentTimeMillis() - t0} ms)")
        if (n <= maxEnum) {
            val seen = HashSet<String>()
            var total = 0L
            val done = Solver.enumerate(Board(n), m.value, SolveLimits.time(600_000)) { cells ->
                if (cells.max() == m.value) { total++; seen.add(Symmetry.canonical(n, cells).joinToString(",")) }
                false
            }
            println("   optimal boards: $total, up to symmetry: ${seen.size}, exhaustive=$done (${System.currentTimeMillis() - t0} ms)")
        }
    }
}
