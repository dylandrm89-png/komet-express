package com.kometexpress.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.data.AppData
import com.kometexpress.app.data.User
import com.kometexpress.app.data.UserRole
import com.kometexpress.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val users = AppData.users
    var roleTarget by remember { mutableStateOf<User?>(null) }
    var resetTarget by remember { mutableStateOf<User?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Administración de Usuarios", color = Gold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Gold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBlueLight)
            )
        },
        containerColor = DarkBlue
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Usuarios registrados (${users.size})",
                    color = White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            items(users, key = { it.id }) { user ->
                val isMainAdmin = user.email.equals(AppData.ADMIN_EMAIL, ignoreCase = true)
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = user.name, color = White, fontWeight = FontWeight.SemiBold)
                        Text(text = user.email, color = GrayText, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoleChip(role = user.role)
                            Spacer(modifier = Modifier.weight(1f))

                            if (!isMainAdmin) {
                                TextButton(onClick = { resetTarget = user }) {
                                    Text("Enviar nueva clave", fontSize = 12.sp, color = GrayText)
                                }
                                Button(
                                    onClick = { roleTarget = user },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Gold,
                                        contentColor = DarkBlue
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Cambiar rol", fontSize = 12.sp)
                                }
                            } else {
                                Text("Admin principal", color = Gold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    roleTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { roleTarget = null },
            title = { Text("Cambiar rol de ${target.name}", color = White) },
            text = {
                Column {
                    listOf(UserRole.MANAGER, UserRole.DRIVER, UserRole.CLIENT).forEach { role ->
                        TextButton(
                            onClick = {
                                if (!AppData.setRole(target.id, role)) {
                                    Toast.makeText(context, "No se pudo cambiar el rol", Toast.LENGTH_SHORT).show()
                                }
                                roleTarget = null
                            }
                        ) {
                            Text(
                                text = when (role) {
                                    UserRole.MANAGER -> "Manager"
                                    UserRole.DRIVER -> "Repartidor"
                                    UserRole.CLIENT -> "Cliente"
                                    else -> role.name
                                },
                                color = Gold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { roleTarget = null }) {
                    Text("Cancelar", color = GrayText)
                }
            },
            containerColor = DarkBlueLight
        )
    }

    resetTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("Nueva contraseña", color = White) },
            text = {
                Text(
                    "Se enviará un correo a ${target.email} con un enlace para que cree una contraseña nueva.",
                    color = GrayText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sent = AppData.sendPasswordReset(target.id)
                        Toast.makeText(
                            context,
                            if (sent) "Correo enviado a ${target.email}" else "No se pudo enviar el correo",
                            Toast.LENGTH_SHORT
                        ).show()
                        resetTarget = null
                    }
                ) { Text("Enviar correo", color = Gold) }
            },
            dismissButton = {
                TextButton(onClick = { resetTarget = null }) { Text("Cancelar", color = GrayText) }
            },
            containerColor = DarkBlueLight
        )
    }
}

@Composable
fun RoleChip(role: UserRole) {
    val (text, color) = when (role) {
        UserRole.ADMIN -> "ADMIN" to Gold
        UserRole.MANAGER -> "MANAGER" to GoldLight
        UserRole.DRIVER -> "REPARTIDOR" to SuccessGreen
        UserRole.CLIENT -> "CLIENTE" to GrayText
    }
    Surface(
        color = color.copy(alpha = 0.2f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
