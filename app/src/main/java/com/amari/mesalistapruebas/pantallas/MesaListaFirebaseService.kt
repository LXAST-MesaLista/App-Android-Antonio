package com.amari.mesalistapruebas

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.amari.mesalistapruebas.data.remote.TokenManager
import com.amari.mesalistapruebas.data.repository.DeviceRequest
import com.amari.mesalistapruebas.pantallas.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Clase que gestiona las notificaciones push de MesaLista mediante Firebase Cloud Messaging,
// registra los tokens de los dispositivos en el servidor y muestra avisos al usuario cuando
// recibe notificaciones.
class MesaListaFirebaseService : FirebaseMessagingService() {

    // Se ejecuta si Firebase renueva el token del dispositivo
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (TokenManager.obtenerToken(applicationContext) != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    RetrofitClient.api.registrarDispositivo(
                        DeviceRequest(token = token, platform = "android")
                    )
                } catch (_: Exception) { }
            }
        }
    }

    // Se ejecuta cuando llega una notificación push con la app abierta
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val titulo = message.notification?.title ?: message.data["title"] ?: "MesaLista"
        val cuerpo = message.notification?.body ?: message.data["body"] ?: return
        mostrarNotificacion(titulo, cuerpo)
    }

    private fun mostrarNotificacion(titulo: String, cuerpo: String) {
        val channelId = "mesalista_avisos"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                channelId,
                "Avisos de reservas",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(canal)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificacion = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notificacion)
    }
}