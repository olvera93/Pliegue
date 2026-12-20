package com.pliegue.game.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.pliegue.game.R

/** Tres sonidos cortos de papel y tinta. Las notas de los encajes son el mismo sonido a distinta velocidad. */
class SoundPlayer(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val fold = pool.load(context, R.raw.fold, 1)
    private val match = pool.load(context, R.raw.match, 1)
    private val stain = pool.load(context, R.raw.stain, 1)
    private val finish = pool.load(context, R.raw.finish, 1)

    fun fold() = play(fold, 0.7f)

    /** rate 1 = do, 1,26 = mi, 1,5 = sol, 2 = do agudo. */
    fun note(rate: Float, volume: Float = 0.6f) = play(match, volume, rate)

    fun stain() = play(stain, 0.8f)

    fun finish() = play(finish, 0.6f)

    fun release() = pool.release()

    private fun play(id: Int, volume: Float, rate: Float = 1f) {
        pool.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
    }
}
