package com.amari.mesalistapruebas.pantallas

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amari.mesalistapruebas.R
import com.amari.mesalistapruebas.data.model.ReservationsResponse
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.amari.mesalistapruebas.data.repository.Client
import com.amari.mesalistapruebas.data.repository.ReservationClient
import com.amari.mesalistapruebas.data.repository.UpdateReservationRequest
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

private val Crema = Color(0xFFF5F0EA)
private val Cafe = Color(0xFF795548)
private val Verde = Color(0xFF4D8060)
private val Gris = Color(0xFF777777)
private val RojoError = Color(0xFFAD4545)

// Comprueba si la reserva es confirmada, modificable y no ha vencido su deadline (RF-15 / RF-16)
@RequiresApi(Build.VERSION_CODES.O)
private fun puedeModificarOCancelar(reserva: ReservationClient): Boolean {
    if (reserva.status != "confirmed") return false
    if (reserva.modifiable != true) return false
    val limiteTexto = reserva.deadline ?: return true

    return try {
        val limiteInstant = Instant.parse(limiteTexto)
        Instant.now().isBefore(limiteInstant)
    } catch (_: Exception) {
        try {
            val limiteOffset = OffsetDateTime.parse(limiteTexto).toInstant()
            Instant.now().isBefore(limiteOffset)
        } catch (_: Exception) {
            try {
                val limiteLocal = LocalDateTime.parse(limiteTexto.replace(" ", "T"))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                Instant.now().isBefore(limiteLocal)
            } catch (_: Exception) {
                true
            }
        }
    }
}

private fun extraerErrorApi(cuerpo: String?, codigo: Int): String {
    return try {
        JSONObject(cuerpo ?: "")
            .getJSONObject("error")
            .optString("message", "Error del servidor ($codigo)")
    } catch (_: Exception) {
        "Error del servidor ($codigo)"
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun VerReservasContenido(
    nombreUsuario: String,
    reservas: ReservationsResponse,
    onRecargarReservas: () -> Unit
) {
    var reservaSeleccionada by remember { mutableStateOf<ReservationClient?>(null) }
    var reservaAModificar by remember { mutableStateOf<ReservationClient?>(null) }

    val context = LocalContext.current
    val prefsAvisos = remember {
        context.getSharedPreferences("MesaListaAvisos", Context.MODE_PRIVATE)
    }
    var idsAvisosVistos by remember {
        mutableStateOf(prefsAvisos.getStringSet("cancelaciones_vistas", emptySet()) ?: emptySet())
    }

    // Reservas canceladas por el restaurante (o canceladas pendientes de avisar)
    val canceladasSinVer = remember(reservas, idsAvisosVistos) {
        reservas.reservations.filter { reserva ->
            val canceladaPorRestaurante = reserva.status == "cancelled" &&
                    (reserva.cancelledBy == null || reserva.cancelledBy == "staff" || reserva.cancelledBy == "restaurant")
            canceladaPorRestaurante && !idsAvisosVistos.contains(reserva.id.toString())
        }
    }


    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.fondo_marron),
            contentDescription = "Imagen de fondo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp)
                .padding(top = 30.dp)
        ) {
            Text(
                text = "Mis reservas",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Hola, $nombreUsuario.\nPulsa sobre una reserva para ver su QR o gestionarla.",
                fontSize = 15.sp,
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(25.dp))

            if (canceladasSinVer.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF5DADA)),
                    elevation = CardDefaults.cardElevation(4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "⚠️ Aviso del restaurante",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = RojoError
                        )

                        canceladasSinVer.forEach { res ->
                            val motivo = res.cancelReason?.takeIf { it.isNotBlank() }
                                ?.let { " Motivo: $it" } ?: ""
                            Text(
                                text = "• Tu reserva del ${res.date} a las ${res.time} (${res.party} pers.) ha sido cancelada.$motivo",
                                fontSize = 13.sp,
                                color = Color(0xFF5D2020)
                            )
                        }

                        TextButton(
                            onClick = {
                                val nuevosVistos = idsAvisosVistos + canceladasSinVer.map { it.id.toString() }
                                idsAvisosVistos = nuevosVistos
                                prefsAvisos.edit()
                                    .putStringSet("cancelaciones_vistas", nuevosVistos)
                                    .apply()
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(
                                text = "Entendido",
                                color = RojoError,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Text(
                text = "${reservas.reservations.size} reservas",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (reservas.reservations.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Todavía no tienes reservas.",
                        color = Gris,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(reservas.reservations) { reserva ->
                        TarjetaReserva(
                            reserva = reserva,
                            onClick = { reservaSeleccionada = reserva }
                        )
                    }
                }
            }
        }
    }

    // 1. Diálogo principal con QR + botones de Modificar / Cancelar
    reservaSeleccionada?.let { reserva ->
        DialogoDetalleReserva(
            reserva = reserva,
            onDismiss = { reservaSeleccionada = null },
            onAbrirModificar = {
                reservaSeleccionada = null
                reservaAModificar = reserva
            },
            onCanceladaConExito = {
                reservaSeleccionada = null
                onRecargarReservas()
            }
        )
    }

    // 2. Diálogo para cambiar hora o comensales (RF-15)
    reservaAModificar?.let { reserva ->
        DialogoModificarReserva(
            reserva = reserva,
            onDismiss = { reservaAModificar = null },
            onModificadaConExito = {
                reservaAModificar = null
                onRecargarReservas()
            }
        )
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun VerReservasNavegacion(usuario: Client) {
    var reservas by remember { mutableStateOf<ReservationsResponse?>(null) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var triggerRecarga by remember { mutableIntStateOf(0) }

    LaunchedEffect(triggerRecarga) {
        cargando = true
        error = null
        try {
            val respuesta = RetrofitClient.api.obtenerReservas()
            if (respuesta.isSuccessful) {
                reservas = respuesta.body() ?: ReservationsResponse(emptyList())
            } else {
                error = "Error al obtener las reservas: ${respuesta.code()}"
            }
        } catch (e: Exception) {
            error = "Error de conexión: ${e.message}"
        } finally {
            cargando = false
        }
    }

    when {
        cargando -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        }
        error != null -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = error!!, color = Color.White)
            }
        }
        else -> {
            VerReservasContenido(
                nombreUsuario = usuario.name,
                reservas = reservas ?: ReservationsResponse(emptyList()),
                onRecargarReservas = { triggerRecarga++ }
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun DialogoDetalleReserva(
    reserva: ReservationClient,
    onDismiss: () -> Unit,
    onAbrirModificar: () -> Unit,
    onCanceladaConExito: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val qrBitmap = remember(reserva.qr) {
        reserva.qr?.takeIf { it.isNotBlank() }?.let { generarQrBitmap(it) }
    }

    val gestionable = remember(reserva) { puedeModificarOCancelar(reserva) }
    var confirmarCancelacion by remember { mutableStateOf(false) }
    var cancelando by remember { mutableStateOf(false) }
    var errorCancelacion by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!cancelando) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Detalle de reserva",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Cafe,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Crema,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "📅  ${reserva.date}   •   🕒  ${reserva.time}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Cafe
                        )
                        Text(
                            text = "👥  ${reserva.party} personas" +
                                    (reserva.table?.let { "   •   Mesa $it" } ?: ""),
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                    }
                }

                // Código QR (RF-18 / RP-07)
                if (reserva.status == "confirmed" && qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "Código QR de la reserva",
                        modifier = Modifier
                            .size(200.dp)
                            .padding(4.dp)
                    )
                    Text(
                        text = "Código: ${reserva.qr}",
                        fontSize = 12.sp,
                        color = Gris,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = when (reserva.status) {
                            "pending_payment" -> "El código QR se activará al completar el pago de la señal."
                            "cancelled" -> "Esta reserva está cancelada."
                            "completed", "seated" -> "Esta reserva ya ha sido validada en el restaurante."
                            else -> "Esta reserva no dispone de código QR activo."
                        },
                        fontSize = 14.sp,
                        color = RojoError,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                // Botones de Modificar (RF-15) y Cancelar (RF-16) dentro de plazo
                if (gestionable) {
                    HorizontalDivider(color = Crema)

                    if (!confirmarCancelacion) {
                        Button(
                            onClick = onAbrirModificar,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Crema,
                                contentColor = Cafe
                            )
                        ) {
                            Text("Modificar hora o comensales", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { confirmarCancelacion = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RojoError)
                        ) {
                            Text("Cancelar reserva", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Text(
                            text = "¿Seguro que quieres cancelar esta reserva? La mesa quedará libre.",
                            fontSize = 13.sp,
                            color = RojoError,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { confirmarCancelacion = false },
                                enabled = !cancelando,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("No", color = Cafe)
                            }
                            Button(
                                onClick = {
                                    cancelando = true
                                    errorCancelacion = null
                                    scope.launch {
                                        try {
                                            val resp = RetrofitClient.api.cancelarReserva(reserva.id)
                                            if (resp.isSuccessful) {
                                                onCanceladaConExito()
                                            } else {
                                                errorCancelacion = extraerErrorApi(
                                                    resp.errorBody()?.string(),
                                                    resp.code()
                                                )
                                            }
                                        } catch (e: Exception) {
                                            errorCancelacion = "Error de conexión: ${e.message}"
                                        } finally {
                                            cancelando = false
                                        }
                                    }
                                },
                                enabled = !cancelando,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RojoError,
                                    contentColor = Color.White
                                )
                            ) {
                                if (cancelando) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White
                                    )
                                } else {
                                    Text("Sí, cancelar")
                                }
                            }
                        }
                    }
                } else if (reserva.status == "confirmed") {
                    Text(
                        text = "El plazo para modificar o cancelar esta reserva ya ha vencido.",
                        fontSize = 12.sp,
                        color = Gris,
                        textAlign = TextAlign.Center
                    )
                }

                errorCancelacion?.let { msg ->
                    Text(text = msg, color = RojoError, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !cancelando) {
                Text("Cerrar", color = Cafe, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoModificarReserva(
    reserva: ReservationClient,
    onDismiss: () -> Unit,
    onModificadaConExito: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var nuevosComensales by remember { mutableIntStateOf(reserva.party) }
    var nuevaHora by remember { mutableStateOf(reserva.time.take(5)) }

    var horasDisponibles by remember { mutableStateOf<List<String>>(emptyList()) }
    var cargandoHoras by remember { mutableStateOf(true) }
    var guardando by remember { mutableStateOf(false) }
    var errorMensaje by remember { mutableStateOf<String?>(null) }

    // Consultar disponibilidad al abrir o al cambiar el número de comensales (RF-15)
    LaunchedEffect(nuevosComensales) {
        cargandoHoras = true
        errorMensaje = null
        try {
            val resp = RetrofitClient.api.consultarDisponibilidad(reserva.date, nuevosComensales)
            if (resp.isSuccessful) {
                val libres = resp.body()?.times ?: emptyList()
                // Mantenemos la hora actual de la reserva como opción válida si mantiene comensales
                val horaActual = reserva.time.take(5)
                horasDisponibles = if (nuevosComensales == reserva.party && !libres.contains(horaActual)) {
                    (listOf(horaActual) + libres).sorted()
                } else {
                    libres
                }
                if (!horasDisponibles.contains(nuevaHora)) {
                    nuevaHora = horasDisponibles.firstOrNull() ?: ""
                }
            } else {
                horasDisponibles = emptyList()
                errorMensaje = "No se pudo consultar disponibilidad (${resp.code()})"
            }
        } catch (e: Exception) {
            errorMensaje = "Error de conexión: ${e.message}"
        } finally {
            cargandoHoras = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!guardando) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Modificar reserva",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Cafe
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Fecha: ${reserva.date}",
                    fontSize = 14.sp,
                    color = Gris
                )

                // Selector de comensales
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Comensales:", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Cafe)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = { if (nuevosComensales > 1) nuevosComensales-- },
                            enabled = nuevosComensales > 1 && !guardando,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Crema,
                                contentColor = Cafe
                            )
                        ) {
                            Text("−", fontSize = 18.sp)
                        }
                        Text(
                            text = nuevosComensales.toString(),
                            modifier = Modifier.padding(horizontal = 16.dp),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Cafe
                        )
                        FilledTonalButton(
                            onClick = { nuevosComensales++ },
                            enabled = !guardando,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Crema,
                                contentColor = Cafe
                            )
                        ) {
                            Text("+", fontSize = 18.sp)
                        }
                    }
                }

                // Selector de horas disponibles
                Text("Nueva hora:", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Cafe)

                if (cargandoHoras) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Cafe)
                    }
                } else if (horasDisponibles.isEmpty()) {
                    Text(
                        text = "No hay mesas disponibles para $nuevosComensales personas ese día.",
                        fontSize = 13.sp,
                        color = RojoError
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        horasDisponibles.forEach { hora ->
                            val seleccionada = nuevaHora == hora
                            Surface(
                                modifier = Modifier.clickable(enabled = !guardando) {
                                    nuevaHora = hora
                                },
                                shape = RoundedCornerShape(50),
                                color = if (seleccionada) Cafe else Crema
                            ) {
                                Text(
                                    text = hora,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    color = if (seleccionada) Color.White else Cafe,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                errorMensaje?.let { msg ->
                    Text(text = msg, color = RojoError, fontSize = 13.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !guardando) {
                Text("Cancelar", color = Gris)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    guardando = true
                    errorMensaje = null
                    scope.launch {
                        try {
                            val resp = RetrofitClient.api.modificarReserva(
                                id = reserva.id,
                                datos = UpdateReservationRequest(
                                    time = nuevaHora,
                                    party = nuevosComensales
                                )
                            )
                            if (resp.isSuccessful) {
                                onModificadaConExito()
                            } else {
                                errorMensaje = extraerErrorApi(
                                    resp.errorBody()?.string(),
                                    resp.code()
                                )
                            }
                        } catch (e: Exception) {
                            errorMensaje = "Error de conexión: ${e.message}"
                        } finally {
                            guardando = false
                        }
                    }
                },
                enabled = !guardando && !cargandoHoras && nuevaHora.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Cafe,
                    contentColor = Color.White
                )
            ) {
                if (guardando) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
                } else {
                    Text("Guardar cambios")
                }
            }
        }
    )
}

@Composable
fun TarjetaReserva(
    reserva: ReservationClient,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Restaurante",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Cafe,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = when (reserva.status) {
                        "confirmed" -> Color(0xFFE3F0E6)
                        "seated" -> Color(0xFFE3E8F5)
                        "completed" -> Color(0xFFE3F0E6)
                        "cancelled" -> Color(0xFFF5DADA)
                        "no_show" -> Color(0xFFF5DADA)
                        "pending_payment" -> Color(0xFFFFF0D9)
                        else -> Color.LightGray
                    }
                ) {
                    Text(
                        text = when (reserva.status) {
                            "confirmed" -> "Confirmada"
                            "seated" -> "Sentado"
                            "completed" -> "Completada"
                            "cancelled" -> "Cancelada"
                            "no_show" -> "No presentado"
                            "pending_payment" -> "Pago pendiente"
                            else -> reserva.status
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (reserva.status) {
                            "confirmed" -> Verde
                            "seated" -> Color(0xFF456A91)
                            "completed" -> Verde
                            "cancelled", "no_show" -> RojoError
                            "pending_payment" -> Color(0xFFAD782A)
                            else -> Color.DarkGray
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(text = "📅  ${reserva.date}", fontSize = 15.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "🕒  ${reserva.time}", fontSize = 15.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "👥  ${reserva.party} personas", fontSize = 15.sp, color = Color.DarkGray)

            if (reserva.status == "confirmed") {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Pulsa para ver QR o gestionar ➔",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Cafe
                )
            }
        }
    }
}