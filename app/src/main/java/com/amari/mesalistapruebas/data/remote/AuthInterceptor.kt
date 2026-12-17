
package com.amari.mesalistapruebas.data.remote

import android.content.Context
import okhttp3.Interceptor
import okhttp3.Response

// Añade automáticamente el token de autenticación cifrado en las peticiones
// HTTP a la API mediante una cabecera permitiendo identificar y autenticar al usuario.
class AuthInterceptor(context: Context) : Interceptor {

    private val appContext = context.applicationContext

    override fun intercept(chain: Interceptor.Chain): Response {

        // Obtener el token almacenado de forma cifrada
        val token = TokenManager.obtenerToken(appContext)

        val request = chain.request()
            .newBuilder()

        if (!token.isNullOrBlank()) {
            request.header(
                "Authorization",
                "Bearer $token"
            )
        }

        return chain.proceed(request.build())
    }
}
