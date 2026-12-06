
package com.amari.mesalistapruebas

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.amari.mesalistapruebas.ui.BottomNavigationBar
import com.amari.mesalistapruebas.pantallas.PantallaInicioNavegacion
import com.amari.mesalistapruebas.pantallas.ReservarNavegacion
import com.amari.mesalistapruebas.pantallas.BienvenidaNavegacion
import com.amari.mesalistapruebas.pantallas.EntrarNavegacion
import com.amari.mesalistapruebas.pantallas.RegistroNavegacion
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.amari.mesalistapruebas.data.repository.Client
import com.amari.mesalistapruebas.pantallas.CuentaNavegacion
import com.amari.mesalistapruebas.pantallas.DetallesReservaNavegacion
import com.amari.mesalistapruebas.pantallas.RecuperarNavegacion
import com.amari.mesalistapruebas.pantallas.VerReservasNavegacion
import com.amari.mesalistapruebas.pantallas.VincularReservaNavegacion
import com.amari.mesalistapruebas.data.remote.TokenManager
import android.Manifest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.amari.mesalistapruebas.data.remote.RetrofitClient
import com.amari.mesalistapruebas.data.repository.DeviceRequest
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AppNavigation() {

    val navController = rememberNavController()
    val context = LocalContext.current
    // Usuario que ha iniciado sesión, tenemos los datos del usuario,
    // para poder usarlo en las distintas pantallas si es necesario
    var usuarioActual by remember {
        mutableStateOf<Client?>(null)
    }
    val scope = rememberCoroutineScope()
    val permisoNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(usuarioActual) {
        if (usuarioActual != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permisoNotifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)            }
            FirebaseMessaging.getInstance().token.addOnSuccessListener { fcmToken ->
                scope.launch {
                    try {
                        RetrofitClient.api.registrarDispositivo(
                            DeviceRequest(token = fcmToken, platform = "android")
                        )
                    } catch (_: Exception) { }
                }
            }
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = navBackStackEntry?.destination?.route

    val rutasSinBarra = listOf(
        "bienvenida",
        "entrar",
        "recuperar",
        "registro"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {

        // CONTENIDO DE LAS PANTALLAS
        NavHost(
            navController = navController,
            startDestination = "bienvenida",
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(
                    bottom = if (rutaActual !in rutasSinBarra) 85.dp else 0.dp
                )
        ) {

            composable("bienvenida") {
                BienvenidaNavegacion(navController)
            }

            composable("entrar") {
                EntrarNavegacion(navController = navController,
                    onLoginSuccess = { usuario ->
                        usuarioActual = usuario
                    })
            }

            composable("registro") {
                RegistroNavegacion(
                    navController = navController,
                    onRegisterSuccess = { usuario ->
                        usuarioActual = usuario
                    }
                )
            }

            composable("recuperar") {
                RecuperarNavegacion(navController)
            }

            composable("inicio") {
                usuarioActual?.let { usuario ->
                    PantallaInicioNavegacion(
                        navController = navController,
                        usuario = usuario
                    )
                }
            }

            composable("reservar") {
                ReservarNavegacion(navController)
            }

            composable("VerReservas") {
                usuarioActual?.let { usuario ->
                    VerReservasNavegacion(
                        usuario = usuario
                    )
                }
            }

            composable("vincular") {
                VincularReservaNavegacion(
                    navController=navController,
                    telefonoUsuario = usuarioActual?.phone
                )
            }

            composable(
                route = "DetallesReserva/{fecha}/{hora}/{personas}",
                arguments = listOf(
                    navArgument("fecha") { type = NavType.StringType },
                    navArgument("hora") { type = NavType.StringType },
                    navArgument("personas") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val fecha = backStackEntry.arguments?.getString("fecha") ?: ""
                val hora = backStackEntry.arguments?.getString("hora") ?: ""
                val personas = backStackEntry.arguments?.getInt("personas") ?: 2

                DetallesReservaNavegacion(
                    navController = navController,
                    fechaIso = fecha,
                    hora = hora,
                    personas = personas
                )
            }

            composable("cuenta") {
                usuarioActual?.let { usuario ->
                    CuentaNavegacion(
                        navController = navController,
                        usuario = usuario,
                        onPerfilActualizado = { usuarioActualizado ->
                            usuarioActual = usuarioActualizado
                        },
                        onCerrarSesionClick = {
                            TokenManager.borrarToken(context)
                            usuarioActual = null

                            navController.navigate("bienvenida") {
                                popUpTo("bienvenida") {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

        }

        // BARRA DE NAVEGACIÓN PERSONALIZADA
        if (rutaActual !in rutasSinBarra) {

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 8.dp)
            ) {
                BottomNavigationBar(
                    selectedRoute = rutaActual ?: "inicio",
                    onItemSelected = { ruta ->

                        if (ruta == "inicio") {

                            // Volvemos a la pantalla de inicio que ya está
                            // en la pila de navegación
                            val haVuelto = navController.popBackStack(
                                "inicio",
                                inclusive = false
                            )

                            // Si no estaba en la pila, navegamos a inicio
                            if (!haVuelto) {
                                navController.navigate("inicio") {
                                    launchSingleTop = true
                                }
                            }

                        } else {

                            navController.navigate(ruta) {
                                popUpTo("inicio") {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        }
    }
}

