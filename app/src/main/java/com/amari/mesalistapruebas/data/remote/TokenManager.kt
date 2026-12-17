package com.amari.mesalistapruebas.data.remote

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

// Clase que gestiona el almacenamiento seguro del token de autenticación de MesaLista
// mediante preferencias cifradas y Android Keystore, permitiendo guardarlo tras el
// inicio de sesión, recuperarlo para las peticiones a la API y eliminarlo al cerrar sesión.

object TokenManager {

    private const val PREFS_NAME = "datos_seguros"
    private const val TOKEN_KEY = "token"

    // Crea las preferencias cifradas y obtiene la clave de Android Keystore
    private fun obtenerPreferencias(context: Context): SharedPreferences {

        // Genera
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        // AES es el algoritmo de cifrado (Advanced Encryption Standard)
        // clave de 256 bits
        // GCM es el modo de cifrado (Galois/Counter Mode)

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
    //Guarda el token cifrado (después del inicio de sesión).
    fun guardarToken(context: Context, token: String) {
        obtenerPreferencias(context)
            .edit()
            .putString(TOKEN_KEY, token)
            .apply()
    }
    //Recupera el token para realizar peticiones a la API.
    fun obtenerToken(context: Context): String? {
        return obtenerPreferencias(context)
            .getString(TOKEN_KEY, null)
    }
    //Elimina el token cuando el usuario cierra sesión.
    fun borrarToken(context: Context) {
        obtenerPreferencias(context)
            .edit()
            .remove(TOKEN_KEY)
            .apply()
    }
}