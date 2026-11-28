package com.kometexpress.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.R
import com.kometexpress.app.data.AuthManager
import com.kometexpress.app.ui.theme.*
import kotlinx.coroutines.launch

private enum class AuthMode { LOGIN, REGISTER, RESET }

/** Inicio de sesión / registro / recuperar contraseña. Al entrar, KometApp cambia de pantalla solo. */
@Composable
fun LoginScreen() {
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(AuthMode.LOGIN) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    fun switchMode(newMode: AuthMode) {
        mode = newMode
        password = ""
        confirm = ""
        message = ""
    }

    fun submit() {
        if (busy) return
        isError = true
        message = ""
        when (mode) {
            AuthMode.LOGIN -> scope.launch {
                busy = true
                AuthManager.login(email, password)?.let { message = it }
                busy = false
            }
            AuthMode.REGISTER -> {
                if (password != confirm) {
                    message = "Las contraseñas no coinciden"
                } else {
                    scope.launch {
                        busy = true
                        AuthManager.register(name, email, password)?.let { message = it }
                        busy = false
                    }
                }
            }
            AuthMode.RESET -> scope.launch {
                busy = true
                val error = AuthManager.sendPasswordReset(email)
                if (error == null) {
                    isError = false
                    message = "Si ese correo tiene cuenta, te enviamos un enlace para crear una contraseña nueva. Revisa también la carpeta de spam."
                } else {
                    message = error
                }
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBlue)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.logo_komet),
            contentDescription = "Komet Express",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = "Entregas rápidas y seguras", color = GrayText, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = when (mode) {
                AuthMode.LOGIN -> "Iniciar sesión"
                AuthMode.REGISTER -> "Crear cuenta de cliente"
                AuthMode.RESET -> "Recuperar contraseña"
            },
            color = White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (mode == AuthMode.REGISTER) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre") },
                singleLine = true,
                colors = kometFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Correo electrónico") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = kometFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (mode != AuthMode.RESET) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(if (mode == AuthMode.LOGIN) "Contraseña" else "Nueva contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = kometFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (mode == AuthMode.REGISTER) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it },
                label = { Text("Repite la contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = kometFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (message.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                color = if (isError) ErrorRed else Gold,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = { submit() },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DarkBlue),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                text = if (busy) "ESPERA…" else when (mode) {
                    AuthMode.LOGIN -> "ENTRAR"
                    AuthMode.REGISTER -> "CREAR CUENTA"
                    AuthMode.RESET -> "ENVIAR ENLACE AL CORREO"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (mode) {
            AuthMode.LOGIN -> {
                TextButton(onClick = { switchMode(AuthMode.RESET) }) {
                    Text("¿Olvidaste tu contraseña?", color = GrayText)
                }
                TextButton(onClick = { switchMode(AuthMode.REGISTER) }) {
                    Text("¿Eres cliente nuevo? Crear cuenta", color = Gold)
                }
            }
            else -> TextButton(onClick = { switchMode(AuthMode.LOGIN) }) {
                Text("Volver a iniciar sesión", color = Gold)
            }
        }
    }
}
