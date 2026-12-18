# MesaLista Android

Aplicación móvil Android de MesaLista para consultar disponibilidad, realizar y gestionar reservas, vincular reservas presenciales y administrar la cuenta del cliente.

## Funcionalidades

- Registro, inicio de sesión y recuperación de contraseña.
- Consulta de disponibilidad por fecha y número de comensales.
- Creación de reservas y selección de opciones de menú.
- Solicitudes de reserva para grupos grandes.
- Consulta, modificación y cancelación de reservas.
- Vinculación de una reserva realizada presencialmente.
- Actualización del perfil y eliminación de la cuenta.
- Inicio de pagos de señal con PayPal.
- Generación de códigos QR.
- Notificaciones push mediante Firebase Cloud Messaging.
- Sesión persistida mediante un token almacenado de forma cifrada.

## Tecnologías

- Kotlin
- Jetpack Compose y Material 3
- Navigation Compose
- Retrofit y Gson
- Firebase Cloud Messaging
- AndroidX Security Crypto
- ZXing
- Gradle Kotlin DSL

## Requisitos

- Android Studio con soporte para Gradle y Android SDK.
- JDK 17 o superior.
- Android SDK 37.
- Dispositivo o emulador con Android 6.0 (API 23) o superior.
- Cuenta y proyecto de Firebase para habilitar las notificaciones push.

## Configuración

### API

La aplicación se conecta por defecto a la API alojada en Azure:

```text
https://mesalista.spaincentral.cloudapp.azure.com/api/v1/
```

La URL está configurada en `app/src/main/java/com/amari/mesalistapruebas/data/remote/RetrofitCliente.kt`. También se utiliza el dominio `mesalista.spaincentral.cloudapp.azure.com` para recibir la redirección de pago HTTPS.

### Firebase

El proyecto incluye `app/google-services.json`. Si trabajas con tu propio proyecto de Firebase:

1. Crea o abre un proyecto en Firebase Console.
2. Añade una aplicación Android con el package name `com.mesalista.cliente`.
3. Descarga el nuevo `google-services.json`.
4. Sustituye `app/google-services.json`.
5. Activa Firebase Cloud Messaging si deseas probar las notificaciones.

## Ejecutar el proyecto

Desde la raíz del repositorio:

```bash
./gradlew assembleDebug
```

El APK se genera en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

También puedes abrir el proyecto en Android Studio y ejecutar la configuración `app` en un dispositivo o emulador.

En Windows, usa `gradlew.bat` en lugar de `./gradlew`.

## Ejecutar pruebas

```bash
./gradlew test
./gradlew connectedAndroidTest
```

`connectedAndroidTest` necesita un dispositivo físico o un emulador activo.

## Estructura principal

```text
app/src/main/
├── java/com/amari/mesalistapruebas/
│   ├── AppNavegacion.kt       # Navegación y barra inferior
│   ├── data/remote/           # Retrofit, autenticación y tokens
│   ├── data/repository/       # Modelos y repositorios
│   ├── pantallas/             # Pantallas de la aplicación
│   └── ui/theme/              # Tema Compose
├── res/                       # Recursos gráficos y cadenas
└── AndroidManifest.xml
```
