package com.keepyourdistance.game

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.GameState
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every major screen of the real app (same activity, view model and storage) to PNG files in
 * screenshots/. Run with: gradle :app:testDebugUnitTest
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]

    /** The clock is driven by hand: the app has endless animations (hint pulse) and a once-a-second timer. */
    private fun settle(realMs: Long = 250) {
        repeat(4) {
            Thread.sleep(realMs / 4) // background work (storage, solver) runs on real threads
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            rule.mainClock.advanceTimeBy(250)
        }
    }

    private fun shot(name: String) {
        settle()
        captureScreenRoboImage("../screenshots/$name.png")
    }

    private fun go(vararg screens: Screen) {
        rule.runOnUiThread { while (vm.back()) Unit; screens.forEach { vm.open(it) } }
        settle(400)
    }

    private fun seed(id: String, mode: String, title: String, text: String, moves: (GameState) -> Unit = {}) = runBlocking {
        val b = Board.parse(text)
        val g = GameState(b.size, mode, id)
        g.title = title
        for (i in b.cells.indices) if (b.cells[i] != 0) g.place(i, b.cells[i])
        moves(g)
        g.elapsedMs = 222_000
        vm.store.saveGame(g)
    }

    @Test fun captureAll() {
        rule.mainClock.autoAdvance = false
        settle(600)
        shot("01-home")
        go(Screen.Tutorial); shot("02-tutorial")
        go(Screen.Classic); shot("03-classic")

        seed("classic:6", "classic", "Classic 6 × 6", """
            1 2 1 3 1 2
            3 1 5 1 4 1
            1 4 1 2 1 3
            2 1 3 1 . .
            1 . 1 . . .
            . . . . . .
        """.trimIndent())
        go(Screen.Game("classic:6"))
        rule.runOnUiThread { vm.controllerFor("classic:6").select(3) }
        shot("04-game-exclusion-zones")
        rule.runOnUiThread { vm.controllerFor("classic:6").tap(4 * 6 + 3) }
        shot("05-game-illegal-tap")
        rule.runOnUiThread { vm.controllerFor("classic:6").requestHint() }
        settle(2500)
        rule.runOnUiThread { val c = vm.controllerFor("classic:6"); c.requestHint(); c.requestHint() }
        shot("06-game-hint")

        seed("classic:4", "classic", "Classic 4 × 4", "1 2 1 3\n3 1 4 1\n1 5 1 2\n2 1 3 .")
        go(Screen.Game("classic:4"))
        rule.runOnUiThread { val c = vm.controllerFor("classic:4"); c.selected = 1; c.tap(15) }
        settle(600)
        shot("07-completed")

        go(Screen.Daily); shot("08-daily")
        go(Screen.Game("daily:20789")); shot("09-daily-game")
        go(Screen.Puzzles); shot("10-puzzles")
        go(Screen.Game("puzzle:p020")); shot("11-puzzle-game")
        go(Screen.Discovery); shot("12-discovery")
        go(Screen.Collection(4)); shot("13-collection")
        go(Screen.Research); shot("14-research")
        go(Screen.Learn); shot("15-mathematics")
        go(Screen.Settings); shot("16-settings")

        rule.runOnUiThread { vm.set("set.theme", "2") }
        settle(400)
        go(Screen.Game("classic:6"))
        rule.runOnUiThread { vm.controllerFor("classic:6").select(2) }
        shot("17-game-dark")
        go(); shot("18-home-dark")

        // A 15 x 15 research board (the published 14-number arrangement with the last rows cleared).
        rule.runOnUiThread { vm.set("set.theme", "1") }
        val big = javaClass.getResource("/oeis15.txt")!!.readText()
        seed("research:demo", "research", "Experiment 15 × 15", big) { g -> for (i in 0 until 40) g.erase(224 - i) }
        go(Screen.Game("research:demo"))
        rule.runOnUiThread { vm.controllerFor("research:demo").select(5) }
        shot("19-research-15x15")
    }
}
