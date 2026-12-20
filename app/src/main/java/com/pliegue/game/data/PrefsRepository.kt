package com.pliegue.game.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pliegue.game.engine.Medal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlin.math.max

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pliegue")

data class Prefs(
    val bestScore: Int = 0,
    val dailyDate: String = "",
    val dailyBest: Int = 0,
    val gamesPlayed: Int = 0,
    val medalsTotal: Int = 0,
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    val tutorialDone: Boolean = false,
    /** Mejores estrellas de cada hoja del modo Puzle, por índice (0 = sin resolver). */
    val puzzleStars: List<Int> = emptyList(),
) {
    fun dailyBestFor(dateKey: String): Int = if (dailyDate == dateKey) dailyBest else 0
    fun starsFor(levelIndex: Int): Int = puzzleStars.getOrElse(levelIndex) { 0 }
    fun isUnlocked(levelIndex: Int): Boolean = levelIndex == 0 || starsFor(levelIndex - 1) > 0
    val totalStars: Int get() = puzzleStars.sum()
}

data class PuzzleRecord(
    val stars: Int,
    val bestStars: Int,
    val improved: Boolean,
)

data class RecordResult(
    val newBest: Boolean,
    val best: Int,
    val medal: Medal?,
)

/** Todo lo que se guarda en el teléfono: récords, medallas y ajustes. Sin servidor. */
class PrefsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val best = intPreferencesKey("best_score")
        val dailyDate = stringPreferencesKey("daily_date")
        val dailyBest = intPreferencesKey("daily_best")
        val games = intPreferencesKey("games_played")
        val medals = intPreferencesKey("medals_total")
        val sound = booleanPreferencesKey("sound_on")
        val haptics = booleanPreferencesKey("haptics_on")
        val tutorial = booleanPreferencesKey("tutorial_done")
        val puzzleStars = stringPreferencesKey("puzzle_stars_c1")
    }

    private fun parseStars(raw: String?): List<Int> =
        raw?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList()

    val prefs: Flow<Prefs> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            Prefs(
                bestScore = p[Keys.best] ?: 0,
                dailyDate = p[Keys.dailyDate] ?: "",
                dailyBest = p[Keys.dailyBest] ?: 0,
                gamesPlayed = p[Keys.games] ?: 0,
                medalsTotal = p[Keys.medals] ?: 0,
                soundOn = p[Keys.sound] ?: true,
                hapticsOn = p[Keys.haptics] ?: true,
                tutorialDone = p[Keys.tutorial] ?: false,
                puzzleStars = parseStars(p[Keys.puzzleStars]),
            )
        }

    suspend fun recordGame(score: Int, daily: Boolean, dateKey: String): RecordResult {
        val medal = Medal.forScore(score)
        var result = RecordResult(newBest = false, best = score, medal = medal)
        store.edit { p ->
            p[Keys.games] = (p[Keys.games] ?: 0) + 1
            if (medal != null) p[Keys.medals] = (p[Keys.medals] ?: 0) + 1
            p[Keys.tutorial] = true
            val previous = if (daily) {
                if (p[Keys.dailyDate] == dateKey) p[Keys.dailyBest] ?: 0 else 0
            } else {
                p[Keys.best] ?: 0
            }
            val best = max(previous, score)
            if (daily) {
                p[Keys.dailyDate] = dateKey
                p[Keys.dailyBest] = best
            } else {
                p[Keys.best] = best
            }
            result = RecordResult(newBest = score > previous && score > 0, best = best, medal = medal)
        }
        return result
    }

    /** Guarda las estrellas de una hoja si mejoran las anteriores. */
    suspend fun recordPuzzle(levelIndex: Int, stars: Int): PuzzleRecord {
        var record = PuzzleRecord(stars, stars, improved = true)
        store.edit { p ->
            val list = parseStars(p[Keys.puzzleStars]).toMutableList()
            while (list.size <= levelIndex) list += 0
            val previous = list[levelIndex]
            list[levelIndex] = max(previous, stars)
            p[Keys.puzzleStars] = list.joinToString(",")
            record = PuzzleRecord(stars, list[levelIndex], improved = stars > previous)
        }
        return record
    }

    suspend fun setSound(on: Boolean) {
        store.edit { it[Keys.sound] = on }
    }

    suspend fun setHaptics(on: Boolean) {
        store.edit { it[Keys.haptics] = on }
    }

    /** Borra récords y progreso, pero conserva los ajustes de sonido y vibración. */
    suspend fun resetProgress() {
        store.edit { p ->
            p.remove(Keys.best)
            p.remove(Keys.dailyDate)
            p.remove(Keys.dailyBest)
            p.remove(Keys.games)
            p.remove(Keys.medals)
            p.remove(Keys.tutorial)
            p.remove(Keys.puzzleStars)
        }
    }
}
