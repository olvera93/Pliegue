# Pliegue: contexto del proyecto

Resumen de las decisiones tomadas al diseñar y construir Pliegue, para retomar el trabajo en cualquier conversación nueva o con cualquier persona. Última actualización: 20 de diciembre de 2026 (regla del día en el Reto diario).

Documento de diseño completo (15 conceptos, evaluación, diseño de Pliegue, arquitectura y plan): https://claude.ai/artifact/289CWwKsAd187adPNFxiWZ

## Qué es

Juego Android para un solo jugador en Kotlin y Jetpack Compose. Propuesta: **un doblez, una decisión**. El jugador agarra el borde de una hoja, la dobla y lleva los puntos de tinta a sus huecos. Estilo elegante y minimalista: papel, tinta y un único color de acento.

## Cómo se eligió

- Se evaluaron 15 conceptos con seis criterios del 1 al 10 (originalidad, aprendizaje, rejugabilidad, atracción, viabilidad y monetización).
- **Pliegue** obtuvo 47 de 60. Quedaron detrás **Grieta** (44), el plan B si el doblez no funcionara, y **Sombra** (43).
- Se descartó «Mitad» (cortar figuras en partes iguales) por parecerse demasiado a juegos existentes.
- Pariente más cercano de Pliegue: los puzles de origami por niveles, como Paperama. Se diferencia en que es rápido, contra reloj y con puntos que van a huecos.

## Mecánica central

- El pliegue es la mediatriz entre el punto agarrado A (a menos de 0,09 unidades del borde) y el dedo B. La solapa es el lado de A.
- Un punto P está en la solapa si (P − M) · n < 0, con M el punto medio de AB y n el vector unitario de A a B. Su reflejo es P' = P − 2((P − M) · n) n.
- Solo reciben puntos los huecos de la parte fija. La asignación es voraz, del más cercano al más lejano.
- Animación de plegado en 3D falso: Q(t) = P − (1 − cos πt)((P − M) · n) n.
- Coordenadas en unidades de hoja: ancho 1, alto igual a la proporción. El motor no sabe nada de píxeles.

## Modo contrarreloj (Jugar y Reto diario)

| Aspecto | Valor |
| --- | --- |
| Duración | 45 s; el reloj arranca con el primer doblez |
| Puntos por doblez | 100 × n² (100, 400 o 900 con 1, 2 o 3 puntos) |
| Racha | ×1 · ×1,2 · ×1,5 · ×2 en dobleces buenos seguidos |
| Perfecto | +50 por punto que cae a menos del 35 % del radio |
| Doblez en blanco | 0 puntos y la racha vuelve a ×1 |
| Mancha | La racha vuelve a ×1; los puntos encajados sí cuentan |
| Medallas | Bronce 1.500, plata 3.000, oro 5.000 |
| Fases | 0–10 s un punto · 10–20 s dos · 20–32 s dos o tres y manchas · 32–45 s tres, huecos que derivan |
| Inactividad | A los 8 s sin encajar nada, la hoja se renueva |

- Las hojas se generan con un **doblez semilla**: se elige un doblez al azar y los huecos se ponen en los reflejos de los puntos, así que siempre existe una solución que los mete todos.
- El **Reto diario** (`engine/Daily.kt`) usa la fecha (AAAAMMDD) como semilla y una proporción de hoja fija (1,6). Así es la misma partida en todos los teléfonos y funciona sin conexión. Durante el día se repite la misma partida, a propósito, para poder mejorar la marca.
- Cada día cambia la **regla del día**, en un ciclo de siete:

| Regla | Qué cambia |
| --- | --- |
| Deriva | Los huecos se mueven desde el principio |
| Manchas | Una mancha más en cada hoja |
| Precisión | Huecos un 20 % más pequeños |
| Tríos | Tres puntos en cada hoja |
| Sprint | 30 s, con las fases reescaladas |
| Tinta fresca | Huecos un 15 % más grandes y dos o tres puntos desde el inicio |
| Maratón | 60 s, con las fases reescaladas |
- La primera partida hace de tutorial: dedo fantasma y tres frases.

## Modo Puzle

- Sin reloj. Hay que meter todos los puntos con el menor número de dobleces.
- **Estrellas:** tres con el mínimo (`par`), dos con uno más y una en cualquier otro caso.
- **No hay límite de dobleces**, para que nunca haya que perder. Los dobleces que no encajan nada no cuentan.
- Un doblez que lleva un punto a una mancha se **rechaza entero** y no cuenta. La mancha se marca en rojo durante el arrastre.
- Deshacer y Reiniciar siempre disponibles. Cada hoja se desbloquea al resolver la anterior.
- **Capítulo 1 · Papel:** 12 hojas en `app/src/main/java/com/pliegue/game/puzzle/Chapter1.kt`, todas con proporción 1,5 y huecos de radio 0,085.
- Los niveles se generaron con `tools/niveles/generar.py` y se verificaron con un resolvedor. Un doblez útil siempre lleva un punto exactamente a un hueco, así que basta probar el pliegue de cada pareja (punto, hueco).
- `PuzzleLevelsTest` repite esa comprobación con el motor real.

## Estilo

| Uso | Claro | Oscuro |
| --- | --- | --- |
| Fondo | #DCD4C5 | #121110 |
| Papel | #F4F0E7 | #1B1A18 |
| Reverso de la solapa | #E8E0D0 | #262421 |
| Tinta | #1E1D1B | #EDE8DE |
| Marcas de pliegue | #CBC3B4 | #3A3732 |
| Acento | #D4532F | #E26B47 |
| Mancha (con rayado) | #6B665E | #8C857A |

- Tipografía Inter, incluida con su licencia SIL OFL 1.1 en `licenses/`.
- Sonidos sintéticos propios: papel, nota de encaje (do, mi y sol variando la velocidad), mancha y cierre.

## Decisiones técnicas

- **Versiones:** AGP 8.13.2, Gradle 8.14.3, Kotlin 2.2.20, Compose BOM 2025.08.00, minSdk 26, compileSdk y targetSdk 36. Es una combinación estable conocida, no la más nueva; Android Studio puede ofrecer actualizarla.
- **Arquitectura:** motor en Kotlin puro (`engine/`, `model/`, `puzzle/`) → `GameViewModel` con `StateFlow` → interfaz en Compose con un único `Canvas` para la hoja.
- **Sin Navigation Compose:** un selector de pantallas simple en `PliegueApp.kt`.
- **Sin Material:** solo `foundation`, con botones e interruptores propios.
- **Persistencia:** DataStore Preferences con récord, Reto diario, medallas, ajustes, tutorial y estrellas del Puzle.
- **Bucle de juego:** `withFrameNanos`, acumulando los nanosegundos sobrantes para que el reloj no se retrase.

## Qué está verificado

- El motor (geometría, reglas, generador, puzles) se compiló con Kotlin y sus **31 pruebas pasan**. El generador consigue siempre los puntos y manchas que pide cada fase, en menos de 0,1 ms por hoja.
- **La interfaz no se compiló** en el entorno donde se escribió, porque no había SDK de Android: está revisada a mano. El primer paso al abrir el proyecto es compilar y corregir lo que marque Android Studio.

## Pendiente

1. Compilar y probar en un teléfono real; ajustar la sensación del doblez (precisión, radios y animaciones).
2. Comprobar si las hojas 9 a 12 del Puzle son justas o demasiado difíciles.
3. Capítulo 2 del Puzle, con las mismas herramientas.
4. Ideas aprobadas para después: dificultades desbloqueables (Papel, Cartón y Seda), modo Zen, colores de papel desbloqueables y compartir la hoja recuerdo como imagen.
5. Antes de Google Play: cambiar `applicationId`, firmar un AAB, preparar la ficha y la política de privacidad, y completar la prueba cerrada que exige la consola.

## Otros archivos útiles

- `tools/reel/render.py`: genera el Reel de Instagram de 15 s.
- `tools/niveles/`: geometría en Python, resolvedor, generador de hojas y vista previa.

## Para retomar con Claude

Empieza una conversación nueva con: «Estoy desarrollando Pliegue; lee `docs/CONTEXTO.md` del repo github.com/olvera93/Pliegue y seguimos con…».
