package com.pliegue.game.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pliegue.game.data.Prefs
import com.pliegue.game.ui.common.QuietButton
import com.pliegue.game.ui.common.ToggleRow
import com.pliegue.game.ui.common.Txt
import com.pliegue.game.ui.game.GameViewModel
import com.pliegue.game.ui.theme.Fonts
import com.pliegue.game.ui.theme.LocalPalette

@Composable
fun SettingsScreen(vm: GameViewModel, onBack: () -> Unit) {
    val p = LocalPalette.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val current = prefs ?: Prefs()
    var confirmReset by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Txt("Ajustes", 44.sp, p.ink, family = Fonts.display, align = TextAlign.Start)
        Spacer(Modifier.height(24.dp))
        ToggleRow("Sonido", current.soundOn, onToggle = { vm.setSound(it) })
        ToggleRow("Vibración", current.hapticsOn, onToggle = { vm.setHaptics(it) })
        Spacer(Modifier.height(24.dp))
        QuietButton(
            if (confirmReset) "Toca otra vez para borrar el récord y el progreso" else "Borrar récord y progreso",
            onClick = {
                if (confirmReset) {
                    vm.resetProgress()
                    confirmReset = false
                } else {
                    confirmReset = true
                }
            },
        )
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            QuietButton("Volver", onBack)
            Txt("Tipografía Inter · SIL Open Font License 1.1", 12.sp, p.quiet)
        }
    }
}
