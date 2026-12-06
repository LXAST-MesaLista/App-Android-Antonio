
package com.amari.mesalistapruebas.data.remote




import com.amari.mesalistapruebas.data.repository.AuthResponse
import com.amari.mesalistapruebas.data.repository.AvailabilityResponse
import com.amari.mesalistapruebas.data.repository.ConfigResponse
import com.amari.mesalistapruebas.data.repository.CreateReservationRequest
import com.amari.mesalistapruebas.data.repository.CreateReservationResponse
import com.amari.mesalistapruebas.data.repository.DeleteAccountRequest
import com.amari.mesalistapruebas.data.repository.DeleteDeviceRequest
import com.amari.mesalistapruebas.data.repository.DeviceRequest
import com.amari.mesalistapruebas.data.repository.GroupRequestBody
import com.amari.mesalistapruebas.data.repository.GroupRequestsResponse
import com.amari.mesalistapruebas.data.repository.UpdateReservationRequest
import com.amari.mesalistapruebas.data.repository.LinkReservationRequest
import com.amari.mesalistapruebas.data.repository.LoginRequest
import com.amari.mesalistapruebas.data.repository.OkResponse
import com.amari.mesalistapruebas.data.repository.PayDepositRequest
import com.amari.mesalistapruebas.data.repository.PayDepositResponse
import com.amari.mesalistapruebas.data.repository.RegisterRequest
import com.amari.mesalistapruebas.data.repository.ReservationsResponse
import com.amari.mesalistapruebas.data.repository.RespuestaRecuperacion
import com.amari.mesalistapruebas.data.repository.UpdateProfileRequest
import com.amari.mesalistapruebas.data.repository.UserProfileResponse
import retrofit2.http.PATCH
import retrofit2.http.Path


import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.GET
import okhttp3.ResponseBody
import retrofit2.http.HTTP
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

    @POST("reservations/group")
    suspend fun solicitarReservaGrupo(
        @Body datos: CreateReservationRequest
    ): Response<CreateReservationResponse>


    // Horas en las que se puede pedir un grupo ese día (RF-43)
    @GET("group-requests/times")
    suspend fun consultarHorasGrupo(
        @Query("date") fecha: String
    ): Response<AvailabilityResponse>

    // Enviar una solicitud de grupo (RF-43)
    @POST("group-requests")
    suspend fun solicitarReservaGrupo(
        @Body datos: GroupRequestBody
    ): Response<GroupRequestsResponse>

    // Obtener solicitudes de grupo del cliente
    @GET("group-requests")
    suspend fun obtenerSolicitudesGrupo(): Response<GroupRequestsResponse>

    // Vincular reserva presencial (RF-30)
    @POST("reservations/link")
    suspend fun vincularReserva(
        @Body datos: LinkReservationRequest
    ): Response<CreateReservationResponse>

    // Retirar una solicitud de grupo pendiente
    @POST("group-requests/{id}/cancel")
    suspend fun cancelarSolicitudGrupo(
        @Path("id") id: Int
    ): Response<GroupRequestsResponse>

    // Obtener perfil actual del cliente
    @GET("me")
    suspend fun obtenerPerfil(): Response<UserProfileResponse>

    // Editar nombre y teléfono del cliente (RF-04)
    @PATCH("me")
    suspend fun actualizarPerfil(
        @Body datos: UpdateProfileRequest
    ): Response<UserProfileResponse>

    // Eliminar cuenta del cliente tras confirmar contraseña (RF-05 / RP-02)
    @HTTP(method = "DELETE", path = "me", hasBody = true)
    suspend fun eliminarCuenta(
        @Body datos: DeleteAccountRequest
    ): Response<OkResponse>

    // Cerrar la sesión del cliente (RF-03)
    @POST("auth/logout")
    suspend fun cerrarSesion(): Response<OkResponse>

    // Iniciar pago de señal con PayPal (RF-44)
    @POST("reservations/{id}/pay")
    suspend fun iniciarPagoSenal(
        @Path("id") id: Int,
        @Body datos: PayDepositRequest = PayDepositRequest("app")
    ): Response<PayDepositResponse>

    // Registrar token push del dispositivo (RF-32)
    @POST("me/devices")
    suspend fun registrarDispositivo(
        @Body datos: DeviceRequest
    ): Response<OkResponse>

    // Eliminar token push al cerrar sesión
    @retrofit2.http.HTTP(method = "DELETE", path = "me/devices", hasBody = true)
    suspend fun eliminarDispositivo(
        @Body datos: DeleteDeviceRequest
    ): Response<OkResponse>


}

