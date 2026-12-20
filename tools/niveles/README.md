# Herramientas para diseñar hojas del modo Puzle

Scripts en Python 3 (necesitan Pillow solo para la vista previa).

- `geometria.py`: la misma geometría y reglas que el motor en Kotlin (reflexión, encajes, manchas) y un resolvedor que calcula el mínimo de dobleces de una hoja.
- `generar.py`: busca disposiciones para una lista de diseños (`SPECS`) y escribe `niveles_generados.kt`. Así se creó el capítulo 1.
- `vista_previa.py`: dibuja las hojas de `Chapter1.kt` en `vista_previa.png` para revisarlas de un vistazo.

Flujo para un capítulo nuevo:

1. Edita `SPECS` en `generar.py`: pliegues de la solución, puntos por pliegue y manchas que bloquean.
2. Ejecuta `python3 generar.py` y copia el resultado a un `ChapterN.kt`.
3. Ejecuta `./gradlew test`: `PuzzleLevelsTest` vuelve a calcular el mínimo de cada hoja con el motor real.
