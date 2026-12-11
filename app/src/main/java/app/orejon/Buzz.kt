package app.orejon

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Vibración para los avisos: Ber no oye los pitidos, pero la vibración sí la siente. */
object Buzz {
    private fun vibrator(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)

    /** Tres golpes: «pasó algo, mirá la pantalla». */
    fun alert(ctx: Context) {
        runCatching {
            vibrator(ctx)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 250), -1))
        }
    }
}
