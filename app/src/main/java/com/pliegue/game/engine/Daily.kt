package com.pliegue.game.engine

import com.pliegue.game.model.GameConfig

/** Regla que cambia el Reto diario: un nombre corto, qué cambia y cómo ajusta la configuración. */
class DailyRule(
    val name: String,
    val description: String,
    val apply: (GameConfig) -> GameConfig,
)

/**
 * El Reto diario usa la fecha como semilla, una proporción de hoja fija (la misma hoja en cualquier
 * teléfono) y una regla que rota cada día, para que no se juegue igual que la partida normal.
 */
object Daily {
    /** Proporción fija: con la de cada pantalla, la hoja del día cambiaba entre teléfonos. */
    const val ASPECT = 1.6f

    val rules: List<DailyRule> = listOf(
        DailyRule("Deriva", "Los huecos se mueven desde el principio") { c ->
            c.copy(stages = c.stages.map { it.copy(drift = maxOf(it.drift, 0.02f)) })
        },
        DailyRule("Manchas", "Una mancha más en cada hoja") { c ->
            c.copy(stages = c.stages.map { it.copy(stains = it.stains + 1) })
        },
        DailyRule("Precisión", "Huecos más pequeños") { c ->
            c.copy(stages = c.stages.map { it.copy(holeRadius = it.holeRadius * 0.8f) })
        },
        DailyRule("Tríos", "Tres puntos en cada hoja") { c ->
            c.copy(stages = c.stages.map { it.copy(minDots = 3, maxDots = 3) })
        },
        DailyRule("Sprint", "Solo 30 segundos") { c -> c.withDuration(30_000) },
        DailyRule("Tinta fresca", "Huecos grandes y varios puntos desde el inicio") { c ->
            c.copy(stages = c.stages.map { it.copy(minDots = maxOf(it.minDots, 2), maxDots = 3, holeRadius = it.holeRadius * 1.15f) })
        },
        DailyRule("Maratón", "60 segundos para llegar lejos") { c -> c.withDuration(60_000) },
    )

    /** Una regla distinta cada día, en ciclo. [epochDay] son los días desde el 1 de enero de 1970. */
    fun ruleFor(epochDay: Long): DailyRule {
        val n = rules.size.toLong()
        return rules[(((epochDay % n) + n) % n).toInt()]
    }

    /** Cambia la duración y reparte las fases en la misma proporción. */
    private fun GameConfig.withDuration(ms: Long): GameConfig =
        copy(durationMs = ms, stages = stages.map { it.copy(startMs = it.startMs * ms / durationMs) })
}
