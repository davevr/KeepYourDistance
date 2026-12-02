package com.keepyourdistance.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.keepyourdistance.game.ui.ClassicScreen
import com.keepyourdistance.game.ui.CollectionScreen
import com.keepyourdistance.game.ui.DailyScreen
import com.keepyourdistance.game.ui.DiscoveryScreen
import com.keepyourdistance.game.ui.GameScreen
import com.keepyourdistance.game.ui.HomeScreen
import com.keepyourdistance.game.ui.KydTheme
import com.keepyourdistance.game.ui.LearnScreen
import com.keepyourdistance.game.ui.LocalKyd
import com.keepyourdistance.game.ui.PuzzlesScreen
import com.keepyourdistance.game.ui.ResearchScreen
import com.keepyourdistance.game.ui.SettingsScreen
import com.keepyourdistance.game.ui.TutorialScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val prefs by vm.prefs.collectAsState()
    val settings = prefs?.settings() ?: Settings()
    val view = LocalView.current
    KydTheme(settings.theme, settings.colorBlind) {
        val kyd = LocalKyd.current
        SideEffect {
            vm.feedback.haptics = settings.haptics
            vm.feedback.sound = settings.sound
            vm.feedback.view = view
            (view.context as? ComponentActivity)?.window?.let { w ->
                val bars = WindowCompat.getInsetsController(w, view)
                bars.isAppearanceLightStatusBars = !kyd.dark
                bars.isAppearanceLightNavigationBars = !kyd.dark
            }
        }
        Box(Modifier.fillMaxSize().background(kyd.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            val p = prefs ?: return@Box
            BackHandler(enabled = vm.stack.size > 1) { vm.back() }
            Crossfade(vm.stack.last(), animationSpec = tween(160), label = "screen") { screen ->
                when (screen) {
                    Screen.Home -> HomeScreen(vm, p)
                    Screen.Classic -> ClassicScreen(vm, p)
                    Screen.Daily -> DailyScreen(vm, p)
                    Screen.Puzzles -> PuzzlesScreen(vm, p)
                    Screen.Discovery -> DiscoveryScreen(vm, p)
                    is Screen.Collection -> CollectionScreen(vm, p, screen.size)
                    Screen.Research -> ResearchScreen(vm, p)
                    Screen.Tutorial -> TutorialScreen(vm)
                    Screen.Learn -> LearnScreen(vm)
                    Screen.Settings -> SettingsScreen(vm, p)
                    is Screen.Game -> GameScreen(vm, screen.id)
                }
            }
        }
    }
}
