package com.amari.mesalistapruebas.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.amari.mesalistapruebas.R
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.amari.mesalistapruebas.data.repository.Client
import com.amari.mesalistapruebas.data.repository.DeleteAccountRequest
import com.amari.mesalistapruebas.data.repository.UpdateProfileRequest
import com.amari.mesalistapruebas.ui.theme.MesaListaPruebasTheme
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.amari.mesalistapruebas.data.repository.DeleteDeviceRequest
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Pantalla para visualizar/modificar la información del usuario
private val MarronOscuro = Color(0xFF5D4037)
private val VerdeExito = Color(0xFF4D8060)
private val RojoError = Color(0xFFAD4545)

private fun extraerErrorCuenta(cuerpo: String?, codigo: Int): String {
    return try {
        JSONObject(cuerpo ?: "")
            .getJSONObject("error")
            .optString("message", "Error del servidor ($codigo)")
    } catch (_: Exception) {
        "Error del servidor ($codigo)"
    }
}

// Contenido de la pantalla de cuenta
@Composable
fun CuentaContenido(
    usuario: Client,
    onCerrarSesionClick: () -> Unit,
    onPerfilActualizado: (Client) -> Unit = {}
) {
    val scope = rememberCoroutineScope()

    var nombre by remember(usuario.name) { mutableStateOf(usuario.name) }
    var telefono by remember(usuario.phone) { mutableStateOf(usuario.phone ?: "") }

    var editando by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var mensajeExito by remember { mutableStateOf<String?>(null) }
    var mensajeError by remember { mutableStateOf<String?>(null) }

    // Estados para eliminar cuenta (RF-05 / RP-02)
    var mostrarDialogoEliminar by remember { mutableStateOf(false) }
    var passwordConfirmacion by remember { mutableStateOf("") }
    var eliminando by remember { mutableStateOf(false) }
    var errorEliminar by remember { mutableStateOf<String?>(null) }

    // Consultar perfil actualizado desde GET /me (RF-04)
    LaunchedEffect(Unit) {
        try {
            val resp = RetrofitClient.api.obtenerPerfil()
            if (resp.isSuccessful) {
                resp.body()?.user?.let { perfil ->
                    nombre = perfil.name
                    telefono = perfil.phone ?: ""
                    onPerfilActualizado(perfil)
                }
            }
        } catch (_: Exception) {
            // Mantiene los datos actuales si no hay conexión
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Imagen de fondo
        Image(
            painter = painterResource(R.drawable.fondo_marron),
            contentDescription = "Imagen de fondo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Contenido principal con scroll para que quepa bien al abrir el teclado
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 25.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Título
            Text(
                text = "Mi cuenta",
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            // Inicial del usuario
            Box(
                modifier = Modifier
                    .size(105.dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = nombre.firstOrNull()?.uppercase() ?: "?",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black,
                    color = MarronOscuro
                )
            }

            // Nombre del usuario
            Text(
                text = nombre,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Usuario de MesaLista",
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.85f)
            )

            // Tarjeta con información personal (RF-04)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 5.dp
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Información personal",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MarronOscuro
                        )

                        if (!editando) {
                            TextButton(
                                onClick = {
                                    editando = true
                                    mensajeExito = null
                                    mensajeError = null
                                }
                            ) {
                                Text(
                                    text = "Editar",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MarronOscuro
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE0E0E0))

                    // Correo electrónico (solo lectura)
                    Text(
                        text = "Correo electrónico",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray
                    )

                    Text(
                        text = usuario.email,
                        fontSize = 16.sp,
                        color = Color.DarkGray
                    )

                    HorizontalDivider(color = Color(0xFFE0E0E0))

                    if (!editando) {
                        // Nombre (modo lectura)
                        Text(
                            text = "Nombre",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )

                        Text(
                            text = nombre,
                            fontSize = 16.sp,
                            color = Color.DarkGray
                        )

                        HorizontalDivider(color = Color(0xFFE0E0E0))

                        // Teléfono (modo lectura)
                        Text(
                            text = "Teléfono",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )

                        Text(
                            text = telefono.ifBlank { "No indicado" },
                            fontSize = 16.sp,
                            color = Color.DarkGray
                        )
                    } else {
                        // Nombre (modo edición)
                        OutlinedTextField(
                            value = nombre,
                            onValueChange = { if (it.length <= 80) nombre = it },
                            label = { Text("Nombre") },
                            singleLine = true,
                            enabled = !guardando,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = Color.Black)
                        )

                        // Teléfono (modo edición)
                        OutlinedTextField(
                            value = telefono,
                            onValueChange = { telefono = it },
                            label = { Text("Teléfono") },
                            singleLine = true,
                            enabled = !guardando,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = Color.Black)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    nombre = usuario.name
                                    telefono = usuario.phone ?: ""
                                    editando = false
                                    mensajeError = null
                                },
                                enabled = !guardando,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancelar", color = Color.Gray)
                            }

                            Button(
                                onClick = {
                                    if (nombre.trim().isEmpty()) {
                                        mensajeError = "El nombre no puede estar vacío."
                                        return@Button
                                    }
                                    guardando = true
                                    mensajeError = null
                                    mensajeExito = null

                                    scope.launch {
                                        try {
                                            val resp = RetrofitClient.api.actualizarPerfil(
                                                UpdateProfileRequest(
                                                    name = nombre.trim(),
                                                    phone = telefono.trim()
                                                )
                                            )
                                            if (resp.isSuccessful) {
                                                val actualizado = resp.body()?.user
                                                    ?: usuario.copy(
                                                        name = nombre.trim(),
                                                        phone = telefono.trim()
                                                    )
                                                nombre = actualizado.name
                                                telefono = actualizado.phone ?: ""
                                                onPerfilActualizado(actualizado)
                                                editando = false
                                                mensajeExito = "Perfil actualizado correctamente."
                                            } else {
                                                mensajeError = extraerErrorCuenta(
                                                    resp.errorBody()?.string(),
                                                    resp.code()
                                                )
                                            }
                                        } catch (e: Exception) {
                                            mensajeError = "Error de conexión: ${e.message}"
                                        } finally {
                                            guardando = false
                                        }
                                    }
                                },
                                enabled = !guardando,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MarronOscuro,
                                    contentColor = Color.White
                                )
                            ) {
                                if (guardando) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White
                                    )
                                } else {
                                    Text("Guardar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    mensajeExito?.let {
                        Text(
                            text = it,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = VerdeExito
                        )
                    }

                    mensajeError?.let {
                        Text(
                            text = it,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RojoError
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Botón cerrar sesión
            FilledTonalButton(
                onClick = {
                    scope.launch {
                        try {
                            val fcmToken = withContext(Dispatchers.IO) {
                                Tasks.await(FirebaseMessaging.getInstance().token)
                            }
                            RetrofitClient.api.eliminarDispositivo(DeleteDeviceRequest(token = fcmToken))
                        } catch (_: Exception) { }

                        try {
                            RetrofitClient.api.cerrarSesion()
                        } catch (_: Exception) {
                        } finally {
                            onCerrarSesionClick()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = MarronOscuro
                )
            ) {
                Text(
                    text = "Cerrar sesión",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Botón eliminar cuenta (RF-05 / RP-02)
            TextButton(
                onClick = {
                    passwordConfirmacion = ""
                    errorEliminar = null
                    mostrarDialogoEliminar = true
                },
                modifier = Modifier.padding(bottom = 80.dp)
            ) {
                Text(
                    text = "Eliminar mi cuenta",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFFCDD2)
                )
            }
        }
    }

    // Diálogo de confirmación para borrar cuenta (RF-05 / RP-02)
    if (mostrarDialogoEliminar) {
        AlertDialog(
            onDismissRequest = { if (!eliminando) mostrarDialogoEliminar = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Eliminar cuenta",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = RojoError
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Se cancelarán tus reservas futuras y se borrarán tus datos personales de forma permanente.",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                    Text(
                        text = "Introduce tu contraseña para confirmar:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MarronOscuro
                    )
                    OutlinedTextField(
                        value = passwordConfirmacion,
                        onValueChange = { passwordConfirmacion = it },
                        label = { Text("Contraseña") },
                        singleLine = true,
                        enabled = !eliminando,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(color = Color.Black)
                    )
                    errorEliminar?.let { msg ->
                        Text(
                            text = msg,
                            fontSize = 13.sp,
                            color = RojoError
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { mostrarDialogoEliminar = false },
                    enabled = !eliminando
                ) {
                    Text("Cancelar", color = Color.Gray)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (passwordConfirmacion.isBlank()) {
                            errorEliminar = "Introduce tu contraseña."
                            return@Button
                        }
                        eliminando = true
                        errorEliminar = null

                        scope.launch {
                            try {
                                val resp = RetrofitClient.api.eliminarCuenta(
                                    DeleteAccountRequest(password = passwordConfirmacion)
                                )
                                if (resp.isSuccessful) {
                                    mostrarDialogoEliminar = false
                                    onCerrarSesionClick()
                                } else {
                                    errorEliminar = extraerErrorCuenta(
                                        resp.errorBody()?.string(),
                                        resp.code()
                                    )
                                }
                            } catch (e: Exception) {
                                errorEliminar = "Error de conexión: ${e.message}"
                            } finally {
                                eliminando = false
                            }
                        }
                    },
                    enabled = !eliminando,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RojoError,
                        contentColor = Color.White
                    )
                ) {
                    if (eliminando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White
                        )
                    } else {
                        Text("Eliminar cuenta", fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }
}

// Gestiona la navegación y las acciones de la pantalla
@Composable
fun CuentaNavegacion(
    usuario: Client,
    onCerrarSesionClick: () -> Unit,
    onPerfilActualizado: (Client) -> Unit = {},
    navController: NavHostController
) {
    CuentaContenido(
        usuario = usuario,
        onCerrarSesionClick = onCerrarSesionClick,
        onPerfilActualizado = onPerfilActualizado
    )
}

// Preview de la pantalla
@Preview(showBackground = true)
@Composable
fun CuentaPreview() {
    MesaListaPruebasTheme {
        CuentaContenido(
            usuario = Client(
                "Antonio Marín",
                "antonio@example.com",
                "600123456"
            ),
            onCerrarSesionClick = {}
        )
    }
}