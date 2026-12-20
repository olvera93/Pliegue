package com.pliegue.game.puzzle

import com.pliegue.game.model.Vec2

/**
 * Capítulo 1: doce hojas diseñadas a mano. Cada `par` es el mínimo de dobleces que encontró el
 * resolvedor (ver PuzzleLevelsTest); con ese número se consiguen tres estrellas.
 */
object Chapter1 {
    val levels: List<PuzzleLevel> = listOf(
        PuzzleLevel(
            number = 1,
            title = "Primer doblez",
            hint = "Agarra un borde y lleva el punto a su hueco",
            par = 1,
            dots = listOf(Vec2(0.302f, 0.765f)),
            holes = listOf(Vec2(0.739f, 0.765f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 2,
            title = "En diagonal",
            hint = "El pliegue puede ir en cualquier ángulo",
            par = 1,
            dots = listOf(Vec2(0.197f, 0.976f)),
            holes = listOf(Vec2(0.566f, 0.527f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 3,
            title = "Dos en uno",
            hint = "Un solo doblez puede llevar varios puntos",
            par = 1,
            dots = listOf(Vec2(0.204f, 1.087f), Vec2(0.437f, 1.364f)),
            holes = listOf(Vec2(0.872f, 1.082f), Vec2(0.643f, 1.363f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 4,
            title = "Arriba y abajo",
            hint = "Busca qué puntos comparten pliegue",
            par = 2,
            dots = listOf(Vec2(0.453f, 0.381f), Vec2(0.702f, 0.503f), Vec2(0.752f, 1.373f)),
            holes = listOf(Vec2(0.438f, 1.013f), Vec2(0.692f, 0.903f), Vec2(0.253f, 1.358f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 5,
            title = "Tres de golpe",
            hint = "Los tres caben en el mismo doblez",
            par = 1,
            dots = listOf(Vec2(0.550f, 0.963f), Vec2(0.214f, 1.127f), Vec2(0.514f, 1.318f)),
            holes = listOf(Vec2(0.435f, 0.731f), Vec2(0.101f, 0.900f), Vec2(0.130f, 0.545f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 6,
            title = "Primera mancha",
            hint = "Una mancha bloquea el doblez que la cruza",
            par = 2,
            dots = listOf(Vec2(0.271f, 1.330f), Vec2(0.375f, 0.331f), Vec2(0.152f, 0.442f)),
            holes = listOf(Vec2(0.553f, 1.304f), Vec2(0.679f, 0.331f), Vec2(0.903f, 0.442f)),
            stains = listOf(Vec2(0.783f, 1.330f)),
        ),
        PuzzleLevel(
            number = 7,
            title = "Dos parejas",
            hint = "Dos dobleces, dos parejas",
            par = 2,
            dots = listOf(Vec2(0.654f, 1.009f), Vec2(0.360f, 0.451f), Vec2(0.371f, 1.374f), Vec2(0.097f, 1.209f)),
            holes = listOf(Vec2(0.838f, 0.917f), Vec2(0.568f, 0.347f), Vec2(0.459f, 0.808f), Vec2(0.148f, 0.882f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 8,
            title = "Esquinas",
            hint = "Prueba con las diagonales",
            par = 2,
            dots = listOf(Vec2(0.747f, 0.459f), Vec2(0.557f, 0.211f), Vec2(0.414f, 0.575f), Vec2(0.189f, 0.979f)),
            holes = listOf(Vec2(0.393f, 0.840f), Vec2(0.132f, 0.669f), Vec2(0.795f, 0.960f), Vec2(0.388f, 1.180f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 9,
            title = "Orden",
            hint = "Quita primero lo que estorba",
            par = 2,
            dots = listOf(Vec2(0.828f, 0.472f), Vec2(0.185f, 0.137f), Vec2(0.518f, 0.142f), Vec2(0.260f, 0.504f)),
            holes = listOf(Vec2(0.563f, 0.454f), Vec2(0.101f, 1.179f), Vec2(0.431f, 1.227f), Vec2(0.234f, 0.829f)),
            stains = listOf(Vec2(0.789f, 0.950f)),
        ),
        PuzzleLevel(
            number = 10,
            title = "Cinco",
            hint = "Un trío y una pareja",
            par = 2,
            dots = listOf(Vec2(0.225f, 0.245f), Vec2(0.212f, 0.488f), Vec2(0.353f, 1.034f), Vec2(0.647f, 1.204f), Vec2(0.473f, 1.389f)),
            holes = listOf(Vec2(0.604f, 0.140f), Vec2(0.740f, 0.341f), Vec2(0.901f, 0.881f), Vec2(0.591f, 0.906f), Vec2(0.362f, 0.796f)),
            stains = emptyList(),
        ),
        PuzzleLevel(
            number = 11,
            title = "Dos manchas",
            hint = "Cada mancha decide un orden",
            par = 2,
            dots = listOf(Vec2(0.870f, 1.276f), Vec2(0.275f, 1.140f), Vec2(0.202f, 1.361f), Vec2(0.208f, 0.103f), Vec2(0.151f, 0.369f)),
            holes = listOf(Vec2(0.892f, 0.859f), Vec2(0.286f, 0.932f), Vec2(0.238f, 0.704f), Vec2(0.666f, 0.102f), Vec2(0.724f, 0.367f)),
            stains = listOf(Vec2(0.603f, 1.139f), Vec2(0.677f, 1.360f)),
        ),
        PuzzleLevel(
            number = 12,
            title = "Gran pliegue",
            hint = "Seis puntos, la menor cantidad de dobleces",
            par = 2,
            dots = listOf(Vec2(0.809f, 1.326f), Vec2(0.662f, 1.121f), Vec2(0.428f, 1.194f), Vec2(0.181f, 0.160f), Vec2(0.909f, 0.344f), Vec2(0.394f, 0.265f)),
            holes = listOf(Vec2(0.630f, 0.626f), Vec2(0.600f, 0.877f), Vec2(0.359f, 0.925f), Vec2(0.138f, 0.738f), Vec2(0.885f, 0.664f), Vec2(0.365f, 0.666f)),
            stains = emptyList(),
        ),
    )
}
