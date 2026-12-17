package com.amari.mesalistapruebas.pantallas

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amari.mesalistapruebas.R
import com.amari.mesalistapruebas.data.repository.ReservationsResponse
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.amari.mesalistapruebas.data.repository.Client
import com.amari.mesalistapruebas.data.repository.GroupRequestItem
import com.amari.mesalistapruebas.data.repository.ReservationClient
import com.amari.mesalistapruebas.data.repository.UpdateReservationRequest
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.amari.mesalistapruebas.data.repository.ConfigResponse
import com.amari.mesalistapruebas.data.repository.PayDepositRequest
import java.time.LocalDate

// Pantalla para visualizar las reservas y sus estados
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
    solicitudesGrupo: List<GroupRequestItem> = emptyList(),
    maxParty: Int,
    onRecargarReservas: () -> Unit
) {
    var reservaSeleccionada by remember { mutableStateOf<ReservationClient?>(null) }
    var reservaAModificar by remember { mutableStateOf<ReservationClient?>(null) }

    // Estados de visibilidad (desplegado/oculto) para cada sección
    var verConfirmadas by remember { mutableStateOf(true) }
    var verPendientesPago by remember { mutableStateOf(true) }
    var verPendientesAceptar by remember { mutableStateOf(true) }
    var verHistorial by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val prefsAvisos = remember {
        context.getSharedPreferences("MesaListaAvisos", Context.MODE_PRIVATE)
    }
    var idsAvisosVistos by remember {
        mutableStateOf(prefsAvisos.getStringSet("cancelaciones_vistas", emptySet()) ?: emptySet())
    }

    val canceladasSinVer = remember(reservas, idsAvisosVistos) {
        reservas.reservations.filter { reserva ->
            val canceladaPorRestaurante = reserva.status == "cancelled" &&
                    (reserva.cancelledBy == null || reserva.cancelledBy == "staff" || reserva.cancelledBy == "restaurant")
            canceladaPorRestaurante && !idsAvisosVistos.contains(reserva.id.toString())
        }
    }

    // Evitar duplicados si una solicitud de grupo aceptada ya tiene su reserva en GET /reservations
    val solicitudesSinDuplicar = remember(solicitudesGrupo, reservas) {
        val idsReservasExistentes = reservas.reservations.map { it.id }.toSet()
        solicitudesGrupo.filter { sol ->
            sol.reservationId == null || !idsReservasExistentes.contains(sol.reservationId)
        }
    }

    // 1. Confirmadas (y en curso)
    val listaConfirmadas = remember(reservas) {
        reservas.reservations.filter { it.status == "confirmed" || it.status == "seated" }
    }

    // 2. Pendientes de pagar
    val listaPendientesPago = remember(reservas) {
        reservas.reservations.filter { it.status == "pending_payment" }
    }

    // 3. Pendientes de aceptar por el restaurante
    val listaPendientesAceptar = remember(solicitudesSinDuplicar) {
        solicitudesSinDuplicar.filter { it.status == "pending" }
    }

    // 4. Canceladas, completadas y solicitudes pasadas
    val listaReservasHistorial = remember(reservas) {
        reservas.reservations.filter {
            it.status == "cancelled" || it.status == "completed" || it.status == "no_show"
        }
    }
    val listaSolicitudesHistorial = remember(solicitudesSinDuplicar) {
        solicitudesSinDuplicar.filter { it.status != "pending" }
    }
    val totalHistorial = listaReservasHistorial.size + listaSolicitudesHistorial.size

    val hayContenido = listaConfirmadas.isNotEmpty() ||
            listaPendientesPago.isNotEmpty() ||
            listaPendientesAceptar.isNotEmpty() ||
            totalHistorial > 0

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
                text = "Hola, $nombreUsuario.\nToca una sección para mostrarla u ocultarla.",
                fontSize = 15.sp,
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(18.dp))
            val canceladasPendientes = canceladasSinVer.filter { res ->
                val fechaReserva = LocalDate.parse(res.date)
                !fechaReserva.isBefore(LocalDate.now())
            }

            if (canceladasPendientes.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFF5DADA)
                    ),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 9.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "⚠️ Aviso del restaurante",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RojoError
                        )

                        canceladasPendientes.forEach { res ->
                            val motivo = res.cancelReason
                                ?.takeIf { it.isNotBlank() }
                                ?.let { " Motivo: $it" } ?: ""

                            Text(
                                text = "• Tu reserva del ${res.date} a las ${res.time} (${res.party} pers.) ha sido cancelada.$motivo",
                                fontSize = 12.sp,
                                color = Color(0xFF5D2020)
                            )
                        }

                        TextButton(
                            onClick = {
                                val nuevosVistos = idsAvisosVistos +
                                        canceladasPendientes.map { it.id.toString() }

                                idsAvisosVistos = nuevosVistos

                                prefsAvisos.edit()
                                    .putStringSet(
                                        "cancelaciones_vistas",
                                        nuevosVistos
                                    )
                                    .apply()
                            },
                            modifier = Modifier.align(Alignment.End),
                            contentPadding = PaddingValues(
                                horizontal = 8.dp,
                                vertical = 0.dp
                            )
                        ) {
                            Text(
                                text = "Entendido",
                                fontSize = 12.sp,
                                color = RojoError,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }


            if (!hayContenido) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Todavía no tienes reservas.",
                        color = Color.LightGray,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // SECCIÓN 1: CONFIRMADAS
                    if (listaConfirmadas.isNotEmpty()) {
                        item(key = "header_confirmadas") {
                            CabeceraSeccionReservas(
                                titulo = "Confirmadas",
                                cantidad = listaConfirmadas.size,
                                expandida = verConfirmadas,
                                onToggle = { verConfirmadas = !verConfirmadas }
                            )
                        }
                        if (verConfirmadas) {
                            items(listaConfirmadas, key = { "conf_${it.id}" }) { reserva ->
                                TarjetaReserva(
                                    reserva = reserva,
                                    onClick = { reservaSeleccionada = reserva }
                                )
                            }
                        }
                    }

                    // SECCIÓN 2: PENDIENTES DE PAGAR
                    if (listaPendientesPago.isNotEmpty()) {
                        item(key = "header_pago") {
                            CabeceraSeccionReservas(
                                titulo = "Pendientes de pago",
                                cantidad = listaPendientesPago.size,
                                expandida = verPendientesPago,
                                onToggle = { verPendientesPago = !verPendientesPago }
                            )
                        }
                        if (verPendientesPago) {
                            items(listaPendientesPago, key = { "pago_${it.id}" }) { reserva ->
                                TarjetaReserva(
                                    reserva = reserva,
                                    onClick = { reservaSeleccionada = reserva }
                                )
                            }
                        }
                    }

                    // SECCIÓN 3: PENDIENTES DE ACEPTAR POR EL RESTAURANTE
                    if (listaPendientesAceptar.isNotEmpty()) {
                        item(key = "header_aceptar") {
                            CabeceraSeccionReservas(
                                titulo = "Pendientes de aprobación",
                                cantidad = listaPendientesAceptar.size,
                                expandida = verPendientesAceptar,
                                onToggle = { verPendientesAceptar = !verPendientesAceptar }
                            )
                        }
                        if (verPendientesAceptar) {
                            items(listaPendientesAceptar, key = { "pend_grupo_${it.id}" }) { solicitud ->
                                TarjetaSolicitudGrupo(
                                    solicitud = solicitud,
                                    onRetiradaConExito = onRecargarReservas
                                )
                            }
                        }
                    }

                    // SECCIÓN 4: CANCELADAS E HISTORIAL
                    if (totalHistorial > 0) {
                        item(key = "header_historial") {
                            CabeceraSeccionReservas(
                                titulo = "Canceladas e historial",
                                cantidad = totalHistorial,
                                expandida = verHistorial,
                                onToggle = { verHistorial = !verHistorial }
                            )
                        }
                        if (verHistorial) {
                            items(listaReservasHistorial, key = { "hist_res_${it.id}" }) { reserva ->
                                TarjetaReserva(
                                    reserva = reserva,
                                    onClick = { reservaSeleccionada = reserva }
                                )
                            }
                            items(listaSolicitudesHistorial, key = { "hist_grupo_${it.id}" }) { solicitud ->
                                TarjetaSolicitudGrupo(
                                    solicitud = solicitud,
                                    onRetiradaConExito = onRecargarReservas
                                )
                            }
                        }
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
            maxParty = maxParty,
            onModificadaConExito = {
                reservaAModificar = null
                onRecargarReservas()
            }
        )
    }
}

@Composable
fun CabeceraSeccionReservas(
    titulo: String,
    cantidad: Int,
    expandida: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clickable { onToggle() },
        shape = RoundedCornerShape(14.dp),
        color = Color(0x40000000)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = titulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Crema
                ) {
                    Text(
                        text = cantidad.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Cafe,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = if (expandida) "Ocultar ▲" else "Mostrar ▼",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Crema
            )
        }
    }
}

@Composable
fun TarjetaSolicitudGrupo(
    solicitud: GroupRequestItem,
    onRetiradaConExito: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var retirando by remember { mutableStateOf(false) }
    var errorRetiro by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    text = "Solicitud de grupo",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Cafe,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = when (solicitud.status) {
                        "pending" -> Color(0xFFFFF0D9)
                        "accepted" -> Color(0xFFE3F0E6)
                        "rejected", "expired", "cancelled" -> Color(0xFFF5DADA)
                        else -> Color.LightGray
                    }
                ) {
                    Text(
                        text = when (solicitud.status) {
                            "pending" -> "Pendiente de aprobación"
                            "accepted" -> "Aceptada"
                            "rejected" -> "Rechazada"
                            "expired" -> "Caducada"
                            "cancelled" -> "Retirada"
                            else -> solicitud.status
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (solicitud.status) {
                            "pending" -> Color(0xFFAD782A)
                            "accepted" -> Verde
                            "rejected", "expired", "cancelled" -> RojoError
                            else -> Color.DarkGray
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(text = "📅  ${solicitud.date}", fontSize = 15.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "🕒  ${solicitud.time}", fontSize = 15.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "👥  ${solicitud.party} personas", fontSize = 15.sp, color = Color.DarkGray)

            solicitud.note?.takeIf { it.isNotBlank() }?.let { nota ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "📝  $nota", fontSize = 13.sp, color = Gris)
            }

            solicitud.reply?.takeIf { it.isNotBlank() }?.let { respuestaRestaurante ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Crema,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Respuesta del restaurante: $respuestaRestaurante",
                        fontSize = 13.sp,
                        color = Cafe,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (solicitud.status == "pending") {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        retirando = true
                        errorRetiro = null
                        scope.launch {
                            try {
                                val resp = RetrofitClient.api.cancelarSolicitudGrupo(solicitud.id)
                                if (resp.isSuccessful) {
                                    onRetiradaConExito()
                                } else {
                                    errorRetiro = extraerErrorApi(
                                        resp.errorBody()?.string(),
                                        resp.code()
                                    )
                                }
                            } catch (e: Exception) {
                                errorRetiro = "Error de conexión: ${e.message}"
                            } finally {
                                retirando = false
                            }
                        }
                    },
                    enabled = !retirando,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RojoError)
                ) {
                    if (retirando) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = RojoError)
                    } else {
                        Text("Retirar solicitud", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            errorRetiro?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = msg, color = RojoError, fontSize = 12.sp)
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun VerReservasNavegacion(usuario: Client) {
    var reservas by remember { mutableStateOf<ReservationsResponse?>(null) }
    var solicitudesGrupo by remember { mutableStateOf<List<GroupRequestItem>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var triggerRecarga by remember { mutableIntStateOf(0) }
    var config by remember {
        mutableStateOf<ConfigResponse?>(null)
    }
    // Cuando el usuario vuelva a la App después de pagar se actualiza el estado de la reserva
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                triggerRecarga++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(triggerRecarga) {
        cargando = true
        error = null
        try {
            val respConfig = RetrofitClient.api.obtenerConfiguracion()

            if (respConfig.isSuccessful) {
                config = respConfig.body()
            }
            val respReservas = RetrofitClient.api.obtenerReservas()
            if (respReservas.isSuccessful) {
                reservas = respReservas.body() ?: ReservationsResponse(emptyList())
            } else {
                error = "Error al obtener las reservas: ${respReservas.code()}"
            }

            try {
                val respGrupos = RetrofitClient.api.obtenerSolicitudesGrupo()
                if (respGrupos.isSuccessful) {
                    solicitudesGrupo = respGrupos.body()?.requests ?: emptyList()
                }
            } catch (_: Exception) {
                solicitudesGrupo = emptyList()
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
                solicitudesGrupo = solicitudesGrupo,
                maxParty = config?.maxParty ?: 10,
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
    val context = LocalContext.current
    var iniciandoPago by remember { mutableStateOf(false) }
    var errorPago by remember { mutableStateOf<String?>(null) }
    val sePuedePagar = reserva.status == "pending_payment" && (reserva.payable == true || reserva.payable != null)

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

                if (sePuedePagar) {
                    reserva.deposit?.amount?.let { importe ->
                        Text(
                            text = "Importe de la señal: $importe" +
                                    (reserva.deposit.due?.let { "\nPlazo límite: $it" } ?: ""),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Cafe,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            iniciandoPago = true
                            errorPago = null
                            scope.launch {
                                try {
                                    val resp = RetrofitClient.api.iniciarPagoSenal(
                                        id = reserva.id,
                                        datos = PayDepositRequest(from = "app")
                                    )
                                    if (resp.isSuccessful) {
                                        val url = resp.body()?.approveUrl
                                        if (!url.isNullOrBlank()) {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            context.startActivity(intent)
                                            onDismiss()
                                        } else {
                                            errorPago = "El servidor no devolvió el enlace de PayPal."
                                        }
                                    } else {
                                        errorPago = extraerErrorApi(
                                            resp.errorBody()?.string(),
                                            resp.code()
                                        )
                                    }
                                } catch (e: Exception) {
                                    errorPago = "Error al abrir PayPal: ${e.message}"
                                } finally {
                                    iniciandoPago = false
                                }
                            }
                        },
                        enabled = !iniciandoPago,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0070BA), // Azul oficial PayPal
                            contentColor = Color.White
                        )
                    ) {
                        if (iniciandoPago) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = "Pagar señal con PayPal",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    errorPago?.let { msg ->
                        Text(
                            text = msg,
                            color = RojoError,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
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

@Composable
fun DialogoModificarReserva(
    reserva: ReservationClient,
    maxParty: Int,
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


    LaunchedEffect(nuevosComensales) {
        errorMensaje = null

        // A partir de 11 personas se considera una solicitud de grupo
        if (nuevosComensales > maxParty) {
            horasDisponibles = emptyList()
            cargandoHoras = false
            return@LaunchedEffect
        }

        cargandoHoras = true

        try {
            val resp = RetrofitClient.api.consultarDisponibilidad(
                reserva.date,
                nuevosComensales
            )

            if (resp.isSuccessful) {
                val libres = resp.body()?.times ?: emptyList()
                val horaActual = reserva.time.take(5)

                horasDisponibles =
                    if (nuevosComensales == reserva.party &&
                        !libres.contains(horaActual)
                    ) {
                        (listOf(horaActual) + libres).sorted()
                    } else {
                        libres
                    }

                if (!horasDisponibles.contains(nuevaHora)) {
                    nuevaHora = horasDisponibles.firstOrNull() ?: ""
                }
            } else {
                horasDisponibles = emptyList()
                errorMensaje =
                    "No se pudo consultar disponibilidad (${resp.code()})"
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

                Text("Nueva hora:", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Cafe)


                if (nuevosComensales > 10) {
                    Text(
                        text = "Para reservas de más de 10 personas es necesario realizar una solicitud de grupo. Contacta con el restaurante para gestionar tu reserva.",
                        fontSize = 14.sp,
                        color = RojoError
                    )
                } else {

                    if (cargandoHoras) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = Cafe
                            )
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
                                    modifier = Modifier.clickable(
                                        enabled = !guardando
                                    ) {
                                        nuevaHora = hora
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (seleccionada) Cafe else Crema
                                ) {
                                    Text(
                                        text = hora,
                                        modifier = Modifier.padding(
                                            horizontal = 14.dp,
                                            vertical = 8.dp
                                        ),
                                        color = if (seleccionada) Color.White else Cafe,
                                        fontSize = 14.sp
                                    )
                                }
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
                enabled = !guardando &&
                        !cargandoHoras &&
                        nuevaHora.isNotEmpty() &&
                        nuevosComensales <= 10,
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
            } else if (reserva.status == "pending_payment") {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Pulsa para abonar la señal con PayPal ➔",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0070BA)
                )
            }
        }
    }
}