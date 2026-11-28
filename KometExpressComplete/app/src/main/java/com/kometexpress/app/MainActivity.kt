package com.kometexpress.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.kometexpress.app.data.AppData
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.kometexpress.app.data.AuthManager
import com.kometexpress.app.data.AuthStatus
import com.kometexpress.app.data.UserRole
import com.kometexpress.app.location.DriverLocationEffect
import com.kometexpress.app.ui.screens.*
import com.kometexpress.app.ui.theme.KometExpressTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Fondo siempre oscuro: íconos claros en las barras del sistema
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        AuthManager.init(applicationContext)

        setContent {
            KometExpressTheme {
                KometApp()
            }
        }
    }
}

enum class Screen { HOME, MAP, ADMIN, DELIVERIES, EVIDENCE, TAKE_PHOTO, NEW_DELIVERY, DELIVERY_MAP }

@Composable
fun KometApp() {
    // Según el estado de la sesión se muestra la pantalla que corresponde
    when (AuthManager.status) {
        AuthStatus.NOT_CONFIGURED -> { NotConfiguredScreen(); return }
        AuthStatus.LOADING -> { LoadingScreen(); return }
        AuthStatus.SIGNED_OUT -> { LoginScreen(); return }
        AuthStatus.NEEDS_VERIFICATION -> { VerifyEmailScreen(); return }
        AuthStatus.SIGNED_IN -> {}
    }
    val user = AuthManager.currentUser
    if (user == null) {
        LoadingScreen()
        return
    }

    // Errores de la nube (permisos, sin conexión…) se muestran como aviso
    val context = LocalContext.current
    val error = AppData.lastError
    LaunchedEffect(error) {
        if (error != null) {
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            AppData.lastError = null
        }
    }

    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var photoDeliveryId by rememberSaveable { mutableStateOf<String?>(null) }
    var mapDeliveryId by rememberSaveable { mutableStateOf<String?>(null) }

    // Los repartidores comparten su ubicación mientras la app está abierta
    if (user.role == UserRole.DRIVER) {
        DriverLocationEffect(userId = user.id)
    }

    // Cada pantalla se muestra solo si el rol tiene permiso
    val allowed = when (screen) {
        Screen.HOME, Screen.DELIVERIES -> true
        Screen.MAP -> user.role != UserRole.CLIENT
        Screen.ADMIN -> user.role == UserRole.ADMIN
        Screen.EVIDENCE -> user.role == UserRole.ADMIN || user.role == UserRole.MANAGER
        Screen.TAKE_PHOTO -> user.role == UserRole.DRIVER && photoDeliveryId != null
        Screen.NEW_DELIVERY -> user.role == UserRole.CLIENT
        Screen.DELIVERY_MAP -> mapDeliveryId?.let { id ->
            AppData.deliveriesFor(user).any { it.id == id }
        } == true
    }
    val current = if (allowed) screen else Screen.HOME

    val backTarget: Screen? = when (current) {
        Screen.HOME -> null
        Screen.EVIDENCE, Screen.TAKE_PHOTO, Screen.NEW_DELIVERY, Screen.DELIVERY_MAP -> Screen.DELIVERIES
        else -> Screen.HOME
    }
    BackHandler(enabled = backTarget != null) {
        screen = backTarget ?: Screen.HOME
    }

    when (current) {
        Screen.HOME -> HomeScreen(
            onLogout = {
                AuthManager.logout()
                screen = Screen.HOME
            },
            onNavigateToMap = { screen = Screen.MAP },
            onNavigateToAdmin = { screen = Screen.ADMIN },
            onNavigateToDeliveries = { screen = Screen.DELIVERIES }
        )
        Screen.MAP -> MapScreen(onBack = { screen = Screen.HOME })
        Screen.ADMIN -> AdminScreen(onBack = { screen = Screen.HOME })
        Screen.DELIVERIES -> DeliveriesScreen(
            onBack = { screen = Screen.HOME },
            onNavigateToEvidence = { screen = Screen.EVIDENCE },
            onNavigateToTakePhoto = { deliveryId ->
                photoDeliveryId = deliveryId
                screen = Screen.TAKE_PHOTO
            },
            onNewDelivery = { screen = Screen.NEW_DELIVERY },
            onOpenMap = { deliveryId ->
                mapDeliveryId = deliveryId
                screen = Screen.DELIVERY_MAP
            }
        )
        Screen.EVIDENCE -> EvidenceScreen(onBack = { screen = Screen.DELIVERIES })
        Screen.NEW_DELIVERY -> NewDeliveryScreen(
            onBack = { screen = Screen.DELIVERIES },
            onDone = { screen = Screen.DELIVERIES }
        )
        Screen.DELIVERY_MAP -> DeliveryMapScreen(
            deliveryId = mapDeliveryId ?: "",
            onBack = { screen = Screen.DELIVERIES }
        )
        Screen.TAKE_PHOTO -> TakePhotoScreen(
            deliveryId = photoDeliveryId ?: "",
            onBack = { screen = Screen.DELIVERIES },
            onDone = {
                photoDeliveryId = null
                screen = Screen.DELIVERIES
            }
        )
    }
}
