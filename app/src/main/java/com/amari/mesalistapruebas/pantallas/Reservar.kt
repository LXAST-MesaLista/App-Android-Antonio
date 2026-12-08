package com.amari.mesalistapruebas.pantallas


import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.amari.mesalistapruebas.R
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

import java.time.LocalDate
import java.time.ZoneId

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReservarScreen(
    onContinuarClick: (fechaIso: String, hora: String, personas: Int) -> Unit = { _, _, _ -> }
) {
    val cafe = Color(0xFF795548)
    val fondo = Color(0xFFF5F0EA)
    val blanco = Color.White

    var mostrarCalendario by remember { mutableStateOf(false) }
    var fechaSeleccionada by remember { mutableStateOf<Long?>(null) }
    var personas by remember { mutableIntStateOf(2) }
    var horaSeleccionada by remember { mutableStateOf<String?>(null) }

    // Estados de red para disponibilidad (RF-06)
    var horasDisponibles by remember { mutableStateOf<List<String>>(emptyList()) }
    var cargandoHoras by remember { mutableStateOf(false) }
    var errorHoras by remember { mutableStateOf<String?>(null) }
    var maxAdvanceDays by remember {
        mutableIntStateOf(0)
    }

    val hoy = LocalDate.now(ZoneId.of("Europe/Madrid"))

    val hoyUtcMillis = remember(hoy) {
        hoy.atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }

    val maxDateUtcMillis = remember(maxAdvanceDays) {
        LocalDate.now(ZoneId.of("Europe/Madrid"))
            .plusDays(maxAdvanceDays.toLong())
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }

    val calendario = rememberDatePickerState(
        selectableDates = object : SelectableDates {

            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis in hoyUtcMillis..maxDateUtcMillis
            }
        }
    )

    // Fecha visual para el usuario (dd/MM/yyyy)
    val fechaTexto = fechaSeleccionada?.let {
        Instant.ofEpochMilli(it)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    } ?: "Seleccionar día"

    // Fecha ISO para la API (YYYY-MM-DD)
    val fechaIso = fechaSeleccionada?.let {
        Instant.ofEpochMilli(it)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
    }
    var minComensales by remember { mutableIntStateOf(1) }
    var maxEstandar by remember { mutableIntStateOf(10) }
    var maxGrupo by remember { mutableIntStateOf(40) }
    var senalPorPersona by remember { mutableDoubleStateOf(2.0) }

    val esGrupoGrande = personas > maxEstandar

    var configuracionCargada by remember {
        mutableStateOf(false)
    }
    LaunchedEffect(Unit) {
        try {
            val respConfig = RetrofitClient.api.obtenerConfiguracion()
            if (respConfig.isSuccessful) {
                respConfig.body()?.let { cfg ->
                    minComensales = cfg.minParty ?: 1
                    maxEstandar = cfg.maxParty ?: 10
                    maxGrupo = cfg.maxGroupParty ?: 40
                    senalPorPersona = cfg.depositPerPerson ?: 2.0
                    maxAdvanceDays = cfg.maxAdvanceDays ?: 0
                    configuracionCargada = true
                    if (personas < minComensales) personas = minComensales
                }
            }
        } catch (_: Exception) {
            // Mantiene los valores por defecto si falla la carga inicial
        }
    }


    // Consultar horas libres automáticamente al cambiar fecha o comensales
    LaunchedEffect(fechaIso, personas, maxEstandar) {
        if (fechaIso != null) {
            cargandoHoras = true
            errorHoras = null
            horaSeleccionada = null
            try {
                val respuesta = if (personas > maxEstandar) {
                    RetrofitClient.api.consultarHorasGrupo(fechaIso)
                } else {
                    RetrofitClient.api.consultarDisponibilidad(fechaIso, personas)
                }

                if (respuesta.isSuccessful) {
                    horasDisponibles = respuesta.body()?.times ?: emptyList()
                } else {
                    horasDisponibles = emptyList()
                    errorHoras = "No se pudo consultar disponibilidad (${respuesta.code()})"
                }
            } catch (e: Exception) {
                horasDisponibles = emptyList()
                errorHoras = "Error de conexión"
            } finally {
                cargandoHoras = false
            }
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
                .padding(start = 20.dp, end = 20.dp, top = 25.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. SELECCIÓN DE FECHA
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.7f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = blanco),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "¿Qué día?",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = cafe
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    FilledTonalButton(
                        onClick = {
                            mostrarCalendario = true
                        },
                        enabled = configuracionCargada,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = fondo,
                            contentColor = cafe
                        )
                    ) {
                        Text(
                            text = if (configuracionCargada) fechaTexto else "Cargando...",
                            fontSize = 17.sp
                        )
                    }
                }
            }

            // 2. SELECCIÓN DE PERSONAS
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (esGrupoGrande) 0.85f else 0.7f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = blanco),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "¿Cuántos sois?",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = cafe
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        FilledTonalButton(
                            onClick = { if (personas > minComensales) personas-- },
                            enabled = personas > minComensales,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = fondo,
                                contentColor = cafe
                            )
                        ) {
                            Text(text = "−", fontSize = 25.sp)
                        }

                        Text(
                            text = personas.toString(),
                            modifier = Modifier.padding(horizontal = 28.dp),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = cafe
                        )

                        FilledTonalButton(
                            onClick = { if (personas < maxGrupo) personas++ },
                            enabled = personas < maxGrupo,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = fondo,
                                contentColor = cafe
                            )
                        ) {
                            Text(text = "+", fontSize = 25.sp)
                        }
                    }

                    if (esGrupoGrande) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFF0D9),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ℹ️ Grupo grande (> $maxEstandar pers.): solicitud sujeta a aprobación y señal de ${String.format("%.2f", senalPorPersona)} €/pers.",
                                fontSize = 12.sp,
                                color = Color(0xFF7A5218),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 3. SELECCIÓN DE HORAS
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.9f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = blanco),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Horas libres",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = cafe
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            fechaIso == null -> {
                                Text("Selecciona primero una fecha", color = Color.Gray)
                            }
                            cargandoHoras -> {
                                CircularProgressIndicator(color = cafe)
                            }
                            errorHoras != null -> {
                                Text(errorHoras!!, color = Color(0xFFAD4545))
                            }
                            horasDisponibles.isEmpty() -> {
                                Text("No hay horas disponibles ese día", color = Color.Gray)
                            }
                            else -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        horasDisponibles.forEach { hora ->
                                            val seleccionada = horaSeleccionada == hora
                                            Surface(
                                                modifier = Modifier.clickable {
                                                    horaSeleccionada = hora
                                                },
                                                shape = RoundedCornerShape(50),
                                                color = if (seleccionada) cafe else fondo
                                            ) {
                                                Text(
                                                    text = hora,
                                                    modifier = Modifier.padding(
                                                        horizontal = 18.dp,
                                                        vertical = 11.dp
                                                    ),
                                                    color = if (seleccionada) blanco else cafe,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Botón para pasar a la segunda pantalla (Opciones de menú + Nota)
            FilledTonalButton(
                onClick = {
                    if (fechaIso != null && horaSeleccionada != null) {
                        onContinuarClick(fechaIso, horaSeleccionada!!, personas)
                    }
                },
                enabled = fechaIso != null && horaSeleccionada != null,
                modifier = Modifier.height(60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF5D4037)
                )
            ) {
                Text(
                    text = "Continuar",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (mostrarCalendario) {
        DatePickerDialog(
            onDismissRequest = { mostrarCalendario = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        fechaSeleccionada = calendario.selectedDateMillis
                        mostrarCalendario = false
                    }
                ) {
                    Text("Aceptar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarCalendario = false }) {
                    Text("Cancelar", color = Color.White)
                }
            }
        ) {
            DatePicker(state = calendario)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ReservarNavegacion(navController: NavController) {
    ReservarScreen(
        onContinuarClick = { fechaIso, hora, personas ->
            navController.navigate("DetallesReserva/${fechaIso}/${hora}/${personas}")
        }
    )
}