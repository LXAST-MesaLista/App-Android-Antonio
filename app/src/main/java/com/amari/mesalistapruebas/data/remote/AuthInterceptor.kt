
package com.amari.mesalistapruebas.data.remote

import android.content.Context
import okhttp3.Interceptor
import okhttp3.Response

// Clase que obtiene el token cifrado
// y lo utiliza en las peticiones a la API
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
