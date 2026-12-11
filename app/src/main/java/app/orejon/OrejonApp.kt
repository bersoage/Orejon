package app.orejon

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class OrejonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_LISTEN, getString(R.string.channel_listen), NotificationManager.IMPORTANCE_LOW),
        )
        // Avisos importantes (auricular desconectado, micrófono ocupado): se ven arriba y vibran, sin sonido.
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(true)
            },
        )
        App.ctx = this
        Prefs.init(this)
    }

    companion object {
        const val CH_LISTEN = "listen"
        const val CH_ALERTS = "alerts"
    }
}
