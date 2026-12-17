package com.amari.mesalistapruebas.data.repository


import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.google.gson.annotations.SerializedName
import org.json.JSONObject

// Archivo que gestiona la comunicación con el servidor para la autenticación
// (inicio de sesión, registro y recuperación de contraseña) y define los modelos
// de datos utilizados para gestionar usuarios, reservas, disponibilidad, pagos y dispositivos
class AuthRepository {

    private val api = RetrofitClient.api

    // Iniciar sesión
    suspend fun iniciarSesion(
        email: String,
        password: String
    ): Result<AuthResponse> {

        return try {
            // Obtenemos la respuesta del servidor a partir del objeto LoginRequest
            val respuesta = api.iniciarSesion(
                LoginRequest(email, password)
            )

            if (respuesta.isSuccessful) {
                //0btenemos la respuesta
                val datos = respuesta.body()

                if (datos != null) {
                    Result.success(datos)
                } else {
                    Result.failure(
                        Exception("El servidor no ha devuelto datos")
                    )
                }
            } else {
                Result.failure(
                    Exception(
                        obtenerMensajeError(
                            respuesta.code(),
                            respuesta.errorBody()?.string()
                        )
                    )
                )
            }

        } catch (e: Exception) {
            Result.failure(
                Exception("No se pudo conectar con el servidor: ${e.message}")
            )
        }
    }

    // Registrar usuario
    suspend fun registrarUsuario(
        name: String,
        email: String,
        phone: String,
        password: String
    ): Result<AuthResponse> {

        return try {
            val respuesta = api.registrarUsuario(
                RegisterRequest(name, email, phone, password)
            )

            if (respuesta.isSuccessful) {
                val datos = respuesta.body()

                if (datos != null) {
                    Result.success(datos)
                } else {
                    Result.failure(
                        Exception("El servidor no ha devuelto datos")
                    )
                }
            } else {
                Result.failure(
                    Exception(
                        obtenerMensajeError(
                            respuesta.code(),
                            respuesta.errorBody()?.string()
                        )
                    )
                )
            }

        } catch (e: Exception) {
            Result.failure(
                Exception("No se pudo conectar con el servidor: ${e.message}")
            )
        }
    }


    suspend fun olvidoContrasena(email: String): Result<Unit> {

        return try {

            val respuesta = api.olvidoContrasena(
                mapOf("email" to email)
            )

            if (respuesta.isSuccessful) {

                val datos = respuesta.body()

                if (datos != null && datos.ok) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        Exception("No se pudo procesar la solicitud")
                    )
                }

            } else {

                Result.failure(
                    Exception(
                        obtenerMensajeError(
                            respuesta.code(),
                            respuesta.errorBody()?.string()
                        )
                    )
                )
            }

        } catch (e: Exception) {

            Result.failure(
                Exception(
                    "No se pudo conectar con el servidor: ${e.message}"
                )
            )
        }
    }




    // Traducir códigos HTTP a mensajes

    private fun obtenerMensajeError(
        codigo: Int,
        cuerpo: String?
    ): String {

        return try {

            val json = JSONObject(cuerpo ?: "")
            val error = json.getJSONObject("error")

            val mensaje = error.optString(
                "message",
                "Error desconocido"
            )

            val campo = error.optString("field", "")

            if (campo.isNotEmpty()) {
                "$mensaje (Campo: $campo)"
            } else {
                mensaje
            }

        } catch (e: Exception) {

            "Error del servidor (código $codigo)"
        }
    }



}


// Clases utilizadas para comunicarse con el servidor
data class AuthResponse(
    val user: Client,
    val session: Session
)

data class Client(
    val name: String,
    val email: String,
    val phone: String?
)

data class Session(
    val token: String,
    val kind: String,

    @SerializedName("expires_at")
    val expiresAt: String
)

data class ReservationClient(
    val id: Int,
    val status: String,
    val source: String?,
    val date: String,
    val time: String,
    val end_time: String?,
    val party: Int,
    val table: String?,
    val tables: List<String>?,
    val zone: String?,
    val menu_options: Any?,
    val note: String?,
    val deposit: DepositInfo?,
    val modifiable: Boolean?,
    val deadline: String?,
    val arrival_window: Any?,
    val qr: String?,
    val group: Any?,
    val payable: Boolean?,
    val code:String,
    val phone: String,
    @SerializedName("cancelled_by")
    val cancelledBy: String? = null,
    @SerializedName("cancel_reason")
    val cancelReason: String? = null
)

//Clase que se utiliza para ver la disponibilidad de horas
data class AvailabilityResponse(
    val times: List<String> = emptyList()
)

//Se utiliza para crear una reserva
data class CreateReservationRequest(
    // Identificador único para evitar duplicados de reserva
    @SerializedName("request_id")
    val requestId: String,
    val date: String,
    val time: String,
    val party: Int,
    val note: String? = null,
    @SerializedName("menu_options")
    val menuOptions: List<Int>? = null,
    val consent: Boolean? = null
)

//Es una respuesta del servidor que confirma la reserva
data class CreateReservationResponse(
    val reservation: ReservationClient
)

//Sacar la configuración del restaurante
data class ConfigResponse(
    @SerializedName("menu_options")
    val menuOptions: List<MenuOption>? = emptyList(),

    // Otros parámetros habituales de /config (opcionales por si los necesitas más adelante)
    @SerializedName("min_party")
    val minParty: Int? = null,

    @SerializedName("max_party")
    val maxParty: Int? = null,

    @SerializedName("max_group_party")
    val maxGroupParty: Int? = null,

    @SerializedName("deposit_min_party")
    val depositMinParty: Int? = null,

    @SerializedName("deposit_per_person")
    val depositPerPerson: Double?,

    @SerializedName("deposit_hold_min")
    val depositHoldMin: Int?,

    @SerializedName("deposit_amount")
    val depositAmount: Double? = null,

    @SerializedName("max_advance_days")
    val maxAdvanceDays: Int? = null,

    @SerializedName("today")
    val today: String? = null
)

data class MenuOption(
    val id: Int,
    val name: String
)

data class UpdateReservationRequest(
    val time:String,
    val party: Int
)

data class LinkReservationRequest(
    val code:String,
    val phone:String
)


data class GroupRequestBody(
    val date: String,
    val time: String,
    val party: Int,
    val note: String? = null,
    val consent: Boolean? = null
)

data class GroupRequestItem(
    val id: Int,
    val date: String,
    val time: String,
    val party: Int,
    val note: String? = null,
    val status: String, // pending, accepted, rejected, expired, cancelled
    val reply: String? = null,
    @SerializedName("reservation_id")
    val reservationId: Int? = null
)

data class GroupRequestsResponse(
    val requests: List<GroupRequestItem>
)

data class UpdateProfileRequest(
    val name: String,
    val phone: String
)

data class DeleteAccountRequest(
    val password: String
)

data class UserProfileResponse(
    val user: Client
)

data class OkResponse(
    val ok: Boolean
)

data class PayDepositRequest(
    val from: String = "app"
)

data class PayDepositResponse(
    @SerializedName("approve_url")
    val approveUrl: String
)

data class DepositInfo(
    val amount: String? = null,
    val cents: Int? = null,
    val due: String? = null,
    @SerializedName("seconds_left")
    val secondsLeft: Int? = null,
    val payment: String? = null
)

data class DeviceRequest(
    val token: String,
    val platform: String = "android"
)

data class DeleteDeviceRequest(
    val token: String
)

// Clase para solicitar al servidor si estos datos de inicio de sesion son correctos
data class LoginRequest(
    val email: String,
    val password: String
)

// Clase para enviar al servidor el alta de un usuario
data class RegisterRequest (
    val name: String,
    val email: String,
    val phone: String,
    val password: String
)

class ReservationsResponse(
    val reservations: List<ReservationClient>
)

data class RespuestaRecuperacion (
    val ok: Boolean
)