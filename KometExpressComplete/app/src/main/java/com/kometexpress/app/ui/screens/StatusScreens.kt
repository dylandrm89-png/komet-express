package com.kometexpress.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.data.AuthManager
import com.kometexpress.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun CenteredColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBlue)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content
    )
}

/** Mientras se carga la sesión y el perfil. Si tarda demasiado, ofrece salir. */
@Composable
fun LoadingScreen() {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(12_000)
        slow = true
    }
    val error = AuthManager.profileError

    CenteredColumn {
        if (error == null) CircularProgressIndicator(color = Gold)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = error ?: if (slow) "Está tardando más de lo normal. Revisa tu conexión a internet." else "Cargando…",
            color = if (error != null) ErrorRed else GrayText,
            textAlign = TextAlign.Center
        )
        if (error != null || slow) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(onClick = { AuthManager.logout() }) {
                Text("Cerrar sesión", color = Gold)
            }
        }
    }
}

/** El admin debe confirmar su correo antes de tener permisos de administrador. */
@Composable
fun VerifyEmailScreen() {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    CenteredColumn {
        Text("Verifica tu correo", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Te enviamos un enlace a ${AuthManager.pendingEmail}.\n\n" +
                    "1. Abre ese correo (revisa también spam).\n" +
                    "2. Toca el enlace para confirmar.\n" +
                    "3. Vuelve aquí y toca “Ya verifiqué”.\n\n" +
                    "Este paso protege la cuenta de administrador.",
            color = White,
            fontSize = 15.sp
        )

        if (message.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = message, color = if (isError) ErrorRed else Gold, fontSize = 14.sp)
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                if (!busy) scope.launch {
                    busy = true
                    isError = true
                    AuthManager.refreshVerification()?.let { message = it }
                    busy = false
                }
            },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DarkBlue),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) { Text("YA VERIFIQUÉ", fontWeight = FontWeight.Bold) }

        TextButton(
            onClick = {
                scope.launch {
                    val error = AuthManager.resendVerification()
                    isError = error != null
                    message = error ?: "Correo reenviado."
                }
            }
        ) { Text("Reenviar correo", color = Gold) }

        TextButton(onClick = { AuthManager.logout() }) {
            Text("Cerrar sesión", color = GrayText)
        }
    }
}

/** Se muestra si falta el archivo google-services.json. */
@Composable
fun NotConfiguredScreen() {
    CenteredColumn {
        Text("Falta conectar Firebase", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Esta versión de la app se compiló sin el archivo google-services.json.\n\n" +
                    "Agrégalo dentro de la carpeta app/ del proyecto y vuelve a compilar. " +
                    "Los pasos están en el archivo LEEME.txt.",
            color = White,
            fontSize = 15.sp
        )
    }
}
