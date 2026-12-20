package com.pliegue.game.feedback

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.pliegue.game.model.GameEvent

object Haptics {
    fun perform(view: View, event: GameEvent) {
        val constant = when (event) {
            GameEvent.PreviewHit -> HapticFeedbackConstants.CLOCK_TICK
            is GameEvent.Matched ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.VIRTUAL_KEY
            GameEvent.Stained ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
                else HapticFeedbackConstants.LONG_PRESS
            GameEvent.Folded, GameEvent.Finished -> return
        }
        view.performHapticFeedback(constant)
    }
}
