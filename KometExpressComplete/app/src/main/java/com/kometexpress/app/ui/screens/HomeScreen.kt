package com.kometexpress.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupervisedUserCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.R
import com.kometexpress.app.data.AuthManager
import com.kometexpress.app.data.UserRole
import com.kometexpress.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    onNavigateToMap: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onNavigateToDeliveries: () -> Unit
) {
    val user = AuthManager.currentUser

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Komet Express", color = Gold, fontWeight = FontWeight.Bold)
                        Text(text = user?.name ?: "", color = GrayText, fontSize = 12.sp)
                    }
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Salir", tint = Gold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBlueLight)
            )
        },
        containerColor = DarkBlue
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.logo_komet),
                contentDescription = "Komet Express",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (user?.role) {
                            UserRole.ADMIN -> Icons.Default.AdminPanelSettings
                            UserRole.MANAGER -> Icons.Default.SupervisedUserCircle
                            UserRole.DRIVER -> Icons.Default.DeliveryDining
                            else -> Icons.Default.Person
                        },
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = when (user?.role) {
                                UserRole.ADMIN -> "Administrador Principal"
                                UserRole.MANAGER -> "Manager"
                                UserRole.DRIVER -> "Repartidor"
                                else -> "Cliente"
                            },
                            color = White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = user?.email ?: "", color = GrayText, fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("Menú principal", color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(12.dp))

            if (AuthManager.canSeeDrivers()) {
                MenuButton(
                    title = "Mapa en vivo",
                    subtitle = "Ver ubicación de los repartidores",
                    icon = Icons.Default.Map,
                    onClick = onNavigateToMap
                )
            }

            MenuButton(
                title = "Servicios / Paquetes",
                subtitle = when (user?.role) {
                    UserRole.CLIENT -> "Pedir un envío y ver su estado"
                    UserRole.DRIVER -> "Aceptar, iniciar y entregar paquetes"
                    else -> "Ver y asignar entregas"
                },
                icon = Icons.Default.Inventory2,
                onClick = onNavigateToDeliveries
            )

            if (AuthManager.isAdmin()) {
                MenuButton(
                    title = "Panel de Administración",
                    subtitle = "Gestionar usuarios, roles y contraseñas",
                    icon = Icons.Default.Settings,
                    onClick = onNavigateToAdmin
                )
            }

            if (user?.role == UserRole.DRIVER) {
                Spacer(modifier = Modifier.height(16.dp))
                InfoCard("Tu ubicación se comparte con Komet Express mientras la app está abierta.")
            }

            if (user?.role == UserRole.CLIENT) {
                Spacer(modifier = Modifier.height(16.dp))
                InfoCard("Como cliente solo puedes ver el estado de tus propios envíos.")
            }
        }
    }
}

@Composable
private fun InfoCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            color = GrayText,
            modifier = Modifier.padding(16.dp),
            fontSize = 14.sp
        )
    }
}

@Composable
fun MenuButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(text = title, color = White, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, color = GrayText, fontSize = 13.sp)
            }
        }
    }
}
