package com.amari.mesalistapruebas.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.amari.mesalistapruebas.R
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.amari.mesalistapruebas.data.repository.LinkReservationRequest
import kotlinx.coroutines.launch
import org.json.JSONObject

// Pantalla para vincular una reserva con un código
// de reserva
@Composable
fun VincularReservaScreen(
    telefonoInicial: String = "",
    onReservaVinculada: () -> Unit
) {
    val cafe = Color(0xFF795548)
    val blanco = Color.White
    val scope = rememberCoroutineScope()

    var codigo by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf(telefonoInicial) }
    var enviando by remember { mutableStateOf(false) }
    var errorMensaje by remember { mutableStateOf<String?>(null) }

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
                .padding(top = 30.dp, bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Vincular reserva",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = blanco,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Asocia a tu cuenta una reserva hecha por teléfono o en el local.",
                fontSize = 15.sp,
                color = Color.LightGray,
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = blanco),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Datos del ticket",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cafe
                    )

                    OutlinedTextField(
                        value = codigo,
                        onValueChange = { nuevo ->
                            codigo = nuevo.uppercase().filter { !it.isWhitespace() }
                        },
                        label = { Text("Código de reserva") },
                        placeholder = { Text("Ej. K7M9P2X4QW") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(
                            color = Color.Black
                        ),
                    )

                    OutlinedTextField(
                        value = telefono,
                        onValueChange = { telefono = it },
                        label = { Text("Teléfono asociado a la reserva") },
                        placeholder = { Text("Ej. 600123456") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(
                            color = Color.Black
                        ),
                    )

                    Text(
                        text = "Al vincularla, el código QR del ticket impreso dejará de ser válido y pasará a estar disponible en tu aplicación.",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                }
            }

            errorMensaje?.let { mensaje ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF5DADA),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = mensaje,
                        color = Color(0xFFAD4545),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val codigoLimpio = codigo.trim()
                    val telefonoLimpio = telefono.trim()

                    if (codigoLimpio.length < 10) {
                        errorMensaje = "El código de reserva debe tener al menos 10 caracteres."
                        return@Button
                    }
                    if (telefonoLimpio.isEmpty()) {
                        errorMensaje = "Introduce el teléfono con el que se registró la reserva."
                        return@Button
                    }

                    errorMensaje = null
                    enviando = true

                    scope.launch {
                        try {
                            val resp = RetrofitClient.api.vincularReserva(
                                LinkReservationRequest(
                                    code = codigoLimpio,
                                    phone = telefonoLimpio
                                )
                            )
                            if (resp.isSuccessful) {
                                onReservaVinculada()
                            } else {
                                val errBody = resp.errorBody()?.string()
                                errorMensaje = try {
                                    JSONObject(errBody ?: "")
                                        .getJSONObject("error")
                                        .optString("message", "No se pudo vincular la reserva (${resp.code()})")
                                } catch (_: Exception) {
                                    "No se pudo vincular la reserva (${resp.code()})"
                                }
                            }
                        } catch (e: Exception) {
                            errorMensaje = "Error de conexión: ${e.message}"
                        } finally {
                            enviando = false
                        }
                    }
                },
                enabled = !enviando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = blanco,
                    contentColor = Color(0xFF5D4037)
                )
            ) {
                if (enviando) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = cafe)
                } else {
                    Text(
                        text = "Vincular a mi cuenta",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun VincularReservaNavegacion(
    navController: NavController,
    telefonoUsuario: String? = null
) {
    VincularReservaScreen(
        telefonoInicial = telefonoUsuario ?: "",
        onReservaVinculada = {
            navController.navigate("VerReservas") {
                popUpTo("vincular") { inclusive = true }
                launchSingleTop = true
            }
        }
    )
}