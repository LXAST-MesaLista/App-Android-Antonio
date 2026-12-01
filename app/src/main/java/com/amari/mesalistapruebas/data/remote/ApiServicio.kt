
package com.amari.mesalistapruebas.data.remote



import com.amari.mesalistapruebas.data.model.LoginRequest
import com.amari.mesalistapruebas.data.model.RegisterRequest
import com.amari.mesalistapruebas.data.model.ReservationsResponse
import com.amari.mesalistapruebas.data.model.RespuestaRecuperacion
import com.amari.mesalistapruebas.data.repository.AuthResponse
import com.amari.mesalistapruebas.data.repository.AvailabilityResponse
import com.amari.mesalistapruebas.data.repository.ConfigResponse
import com.amari.mesalistapruebas.data.repository.CreateReservationRequest
import com.amari.mesalistapruebas.data.repository.CreateReservationResponse
import com.amari.mesalistapruebas.data.repository.UpdateReservationRequest
import com.amari.mesalistapruebas.data.repository.LinkReservationRequest
import retrofit2.http.PATCH
import retrofit2.http.Path


import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.GET
import okhttp3.ResponseBody
import retrofit2.http.Query

// Definimos las operaciones que podemos realizar contra el servidor

// @POST indica una petición HTTP del tipo POST
// 'suspend' permite ejecutar mediante corrutinas sin bloquear el hilo principal
// @BODY indica qué se enviará en el cuerpo de la petición (LoginRequest, RegisterRequest,...)
// ': Response<XXXXXX>' indica la respuesta del servidor y XXXXXX será el objeto que representa la respuesta del servidor (Clase Kotlin)

interface ApiService {

    @GET("config")
    suspend fun obtenerConfiguracion(): Response<ConfigResponse>
    // Inicio de sesión
    @POST("auth/login")
    suspend fun iniciarSesion(
        @Body datos: LoginRequest
    ): Response<AuthResponse>

    // Crear cuenta
    @POST("auth/register")
    suspend fun registrarUsuario(
        @Body datos: RegisterRequest
    ): Response<AuthResponse>

    @POST("auth/forgot")
    suspend fun olvidoContrasena(
        @Body body: Map<String, String>
    ): Response<RespuestaRecuperacion>

    @GET("reservations")
    suspend fun obtenerReservas(): Response<ReservationsResponse>

    //Consultar disponibilidad de las mesas
    @GET("availability")
    suspend fun consultarDisponibilidad(
        @Query("date") fecha: String,
        @Query("party") comensales: Int
    ): Response<AvailabilityResponse>

    //Crear reserva
    @POST("reservations")
    suspend fun crearReserva(
        @Body datos: CreateReservationRequest
    ): Response<CreateReservationResponse>//Esto se utiliza para que en caso de que se envíen peticiones
    // duplicadas al servidor, este actúe únicamente una vez.

    // Modificar hora o comensales de una reserva (RF-15)
    @PATCH("reservations/{id}")
    suspend fun modificarReserva(
        @Path("id") id: Int,
        @Body datos: UpdateReservationRequest
    ): Response<CreateReservationResponse>

    // Cancelar una reserva confirmada (RF-16)
    @POST("reservations/{id}/cancel")
    suspend fun cancelarReserva(
        @Path("id") id: Int
    ): Response<ResponseBody>


    // Vincular reserva presencial mediante código y teléfono (RF-30)
    @POST("reservations/claim")
    suspend fun vincularReserva(
        @Body datos: LinkReservationRequest
    ): Response<CreateReservationResponse>
}

