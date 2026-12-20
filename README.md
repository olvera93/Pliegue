# Pliegue

Juego Android de partidas de 45 segundos: agarras el borde de una hoja, la doblas y llevas los puntos de tinta a sus huecos. Kotlin y Jetpack Compose, sin motores de juego ni servidor.

Decisiones, reglas y pendientes del proyecto: [`docs/CONTEXTO.md`](docs/CONTEXTO.md).

## Abrirlo

1. Abre la carpeta `Pliegue` en Android Studio (*File > Open*).
2. Espera a que termine la sincronización de Gradle. La primera vez descarga Gradle 8.14.3, el plugin de Android y las librerías.
3. Ejecuta la configuración `app` en un emulador o en un teléfono con Android 8.0 o superior.

Si Android Studio ofrece actualizar el plugin de Android (AGP), puedes aceptar con el asistente de actualización. Las versiones del proyecto son una combinación estable conocida: AGP 8.13.2, Kotlin 2.2.20, Compose BOM 2025.08.00, compileSdk y targetSdk 36.

## Modo Puzle

Doce hojas diseñadas a mano en el capítulo 1 (`puzzle/Chapter1.kt`), sin reloj:

- **Objetivo:** meter todos los puntos en sus huecos con el menor número de dobleces.
- **Estrellas:** tres con el mínimo (`par`), dos con uno más y una en cualquier otro caso.
- **Dobleces que no cuentan:** los que no encajan nada. Los que llevan un punto a una mancha se rechazan y la hoja se despliega.
- **Deshacer y Reiniciar** siempre disponibles.
- **Desbloqueo:** cada hoja se abre al resolver la anterior; las estrellas se guardan en el teléfono.

El `par` de cada hoja lo calcula un resolvedor en las pruebas (`PuzzleLevelsTest`), que prueba todos los dobleces útiles con las reglas del propio motor. Si añades o cambias una hoja, la prueba te dice si su `par` es correcto.

## Pruebas

```
./gradlew test
```

Las pruebas cubren el motor: geometría del doblez, puntuación, generador de hojas (1.000 semillas resueltas por su doblez semilla), reglas de la partida y las doce hojas del modo Puzle.

## Estructura

```
app/src/main/java/com/pliegue/game/
├── MainActivity.kt
├── model/        Vec2, GameState, GameConfig (todos los números ajustables)
├── engine/       FoldMath, FoldResolver, SheetGenerator, Scoring, GameEngine (Kotlin puro)
├── puzzle/       PuzzleLevel, Chapter1 (las doce hojas)
├── data/         PrefsRepository (DataStore: récords, medallas, ajustes)
├── feedback/     SoundPlayer (SoundPool), Haptics
└── ui/
    ├── PliegueApp.kt   navegación simple entre Inicio, Puzles, Juego y Ajustes
    ├── game/           GameViewModel, GameScreen, SheetCanvas (dibujo de la hoja)
    ├── puzzle/         PuzzleSelectScreen (lista de hojas con estrellas)
    ├── home/  settings/  common/  theme/
```

- **El motor no depende de Android.** Todo está en coordenadas de hoja (ancho = 1), así que funciona igual en cualquier pantalla.
- **Para ajustar la dificultad**, cambia `GameConfig`: duración, radios de los huecos, fases, manchas y deriva.
- **El reloj arranca con el primer doblez.** Antes, la hoja espera en la fase `Ready`.
- **La primera partida hace de tutorial:** dedo fantasma y tres frases cortas.

## Antes de publicar

- Cambia `applicationId` en `app/build.gradle.kts` por un identificador tuyo.
- Crea una clave de firma y genera un AAB firmado (*Build > Generate Signed App Bundle*).
- La tipografía Inter va incluida con su licencia SIL OFL 1.1 en `licenses/`.
- Los sonidos de `res/raw` son sintéticos y propios del proyecto.

## Herramientas

- `tools/niveles/`: generador y resolvedor de hojas del modo Puzle, y vista previa.
- `tools/reel/`: genera el Reel de Instagram de 15 s.
