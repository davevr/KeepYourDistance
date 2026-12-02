package com.keepyourdistance.game

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.keepyourdistance.engine.GameState
import kotlinx.coroutines.flow.Flow

private val Context.kydStore by preferencesDataStore("keep_your_distance")

/** Player settings. */
data class Settings(
    val theme: Int = 0,          // 0 follow system, 1 light, 2 dark
    val colorBlind: Boolean = false,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val assist: Boolean = true,   // exclusion-zone shading
    val tutorialDone: Boolean = false,
)

/** A finished result: highest number, sum, time. */
data class Record(val highest: Int, val sum: Int, val timeMs: Long, val stars: Int = 0) {
    fun encode() = "$highest,$sum,$timeMs,$stars"

    companion object {
        fun decode(s: String?): Record? = try {
            s?.split(",")?.let { Record(it[0].toInt(), it[1].toInt(), it[2].toLong(), it.getOrNull(3)?.toInt() ?: 0) }
        } catch (e: Exception) {
            null
        }
    }
}

data class Experiment(val id: String, val name: String, val size: Int)

/**
 * All persistence, on Jetpack DataStore (a single small key-value file; no database needed):
 *  set.*        settings              game:<id>   saved games (JSON from GameState.toJson)
 *  rec:<key>    personal bests        done:<id>   finished dailies and puzzles
 *  disc:<n>     discovered arrangements (canonical keys)
 *  research     index of research experiments     last   id of the game last played
 */
class Store(private val context: Context) {
    val data: Flow<Preferences> = context.kydStore.data

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.kydStore.edit { block(it) }
    }

    suspend fun put(key: String, value: String) = edit { it[stringPreferencesKey(key)] = value }
    suspend fun remove(key: String) = edit { it.remove(stringPreferencesKey(key)) }
    suspend fun saveGame(g: GameState) = edit {
        it[stringPreferencesKey("game:${g.id}")] = g.toJson()
        if (g.mode != "tutorial") it[stringPreferencesKey("last")] = g.id
    }
}

fun Preferences.str(key: String): String? = this[stringPreferencesKey(key)]
fun MutablePreferences.setStr(key: String, value: String) { this[stringPreferencesKey(key)] = value }

fun Preferences.settings() = Settings(
    theme = str("set.theme")?.toIntOrNull() ?: 0,
    colorBlind = str("set.cb") == "1",
    haptics = str("set.haptics") != "0",
    sound = str("set.sound") == "1",
    assist = str("set.assist") != "0",
    tutorialDone = str("set.tutorial") == "1",
)

fun Preferences.game(id: String): GameState? = str("game:$id")?.let { GameState.fromJson(it) }
fun Preferences.record(key: String): Record? = Record.decode(str("rec:$key"))
fun Preferences.done(id: String): Record? = Record.decode(str("done:$id"))
fun Preferences.discovered(size: Int): List<String> = str("disc:$size")?.split("|")?.filter { it.isNotEmpty() } ?: emptyList()
fun Preferences.experiments(): List<Experiment> = str("research")?.lines()?.mapNotNull {
    val p = it.split("\t")
    if (p.size == 3) Experiment(p[0], p[1], p[2].toIntOrNull() ?: return@mapNotNull null) else null
} ?: emptyList()

fun encodeExperiments(list: List<Experiment>) = list.joinToString("\n") { "${it.id}\t${it.name.replace('\t', ' ').replace('\n', ' ')}\t${it.size}" }
