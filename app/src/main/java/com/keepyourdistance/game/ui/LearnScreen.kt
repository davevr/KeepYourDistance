package com.keepyourdistance.game.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.Targets
import com.keepyourdistance.game.AppViewModel

@Composable
fun LearnScreen(vm: AppViewModel) {
    val kyd = LocalKyd.current
    @Composable fun H(t: String) = Text(t, style = MaterialTheme.typography.headlineSmall, color = kyd.ink, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
    @Composable fun P(t: String) = Text(t, color = kyd.ink, fontSize = 16.sp, lineHeight = 25.sp, modifier = Modifier.padding(bottom = 10.dp))
    ScreenColumn {
        TopBar("The mathematics", onBack = { vm.back() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            H("A puzzle mathematicians care about")
            P("The game you are playing has a formal name: finding a packing colouring of a grid. Number every square so that two squares with the same number K are more than K steps apart. The smallest highest number that works is called the packing chromatic number.")
            P("The idea was introduced in the early 2000s by Wayne Goddard, Sandra and Stephen Hedetniemi, John Harris and Douglas Rall, under the name “broadcast chromatic number”. One way to picture it: radio stations on a grid of towns. Stations on channel K are powerful enough to reach K towns away, so two of them must be further apart than that.")
            MiniBoard(4, Board.parse("1 2 1 3\n3 1 4 1\n1 5 1 2\n2 1 3 1").cells, Modifier.size(150.dp).align(Alignment.CenterHorizontally).padding(vertical = 6.dp))
            H("Why it is hard")
            P("The 1s are easy: a chessboard pattern uses half the squares. After that every number is greedier than the last. A 2 claims a diamond of 13 squares, a 5 claims 61, a 10 claims 221. High numbers barely help, so the low ones have to be packed almost perfectly — and the best patterns for 2, 3, 4 and so on keep getting in each other's way.")
            P("Nobody has found a formula. Each answer has been established by a mixture of clever arguments and enormous computer searches, and the number of possible boards explodes as the grid grows.")
            H("The endless grid needs exactly 15")
            P("What if the grid goes on forever? The first paper showed the answer lay somewhere between 9 and 23. Over twenty years, a series of researchers squeezed that gap from both sides, and by 2017 it was known to be 13, 14 or 15.")
            P("In January 2023 Bernardo Subercaseaux and Marijn Heule of Carnegie Mellon University settled it: the answer is 15. A pattern with 15 numbers was already known; they proved that 14 can never work. Their method turned the question into a gigantic logic problem for a SAT solver, using a new, far more compact encoding and a new way to exploit symmetry — about a hundred times more efficient than the previous best approach. The computer's reasoning is recorded as a proof that can be checked independently.")
            H("Finite grids: what is known")
            for (n in 2..15) {
                val t = Targets.of(n)
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text("$n × $n", color = kyd.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(if (t.proven) t.value.toString() else "at most ${t.value}", color = kyd.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(if (t.proven) "proven best" else "upper bound", color = if (t.proven) kyd.good else kyd.gold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                }
            }
            P("")
            P("This app's own solver has re-proved the values up to 8 × 8 from scratch. The 11 × 11 value was settled in 2026 by an explicit board with 11 numbers; this app checks that board in its tests. From 12 × 12 on, the true values are open questions. They can never exceed 15.")
            H("References")
            P("• OEIS sequence A362580, “Packing chromatic number of an n × n grid” (R. C. Lyons, 2023; extensions and bounds by M. Ehrenstein; a(11) by D. Musachio, 2026). oeis.org/A362580")
            P("• B. Subercaseaux and M. J. H. Heule, “The Packing Chromatic Number of the Infinite Square Grid is 15”, TACAS 2023. arxiv.org/abs/2301.09757")
            P("• W. Goddard, S. M. Hedetniemi, S. T. Hedetniemi, J. M. Harris and D. F. Rall, “Broadcast Chromatic Numbers of Graphs”, Ars Combinatoria 86 (2008).")
            P("• K. Hartnett, “The Number 15 Describes the Secret Limit of an Infinite Grid”, Quanta Magazine, April 2023.")
            VSpace(24.dp)
        }
    }
}
