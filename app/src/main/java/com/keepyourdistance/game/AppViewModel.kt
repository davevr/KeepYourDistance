package com.keepyourdistance.game

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keepyourdistance.engine.Puzzle
import com.keepyourdistance.engine.PuzzleBank
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Classic : Screen
    data object Daily : Screen
    data object Puzzles : Screen
    data object Discovery : Screen
    data class Collection(val size: Int) : Screen
    data object Research : Screen
    data object Tutorial : Screen
    data object Learn : Screen
    data object Settings : Screen
    data class Game(val id: String) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val store = Store(app)
    val prefs: StateFlow<Preferences?> = store.data.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val feedback = Feedback()
    val puzzles: List<Puzzle> by lazy {
        PuzzleBank.parse(app.assets.open("puzzles.json").bufferedReader().use { it.readText() })
    }
    private var controller: GameController? = null

    fun open(screen: Screen) { stack.add(screen) }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false
    fun replace(screen: Screen) { stack[stack.lastIndex] = screen }

    fun controllerFor(id: String): GameController {
        controller?.let { if (it.id == id) return it }
        return GameController(id, this).also { controller = it; it.load() }
    }

    fun set(key: String, value: String) { viewModelScope.launch { store.put(key, value) } }
}
