package com.kometexpress.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.data.*
import com.kometexpress.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveriesScreen(
    onBack: () -> Unit,
    onNavigateToEvidence: () -> Unit,
    onNavigateToTakePhoto: (deliveryId: String) -> Unit,
    onNewDelivery: () -> Unit,
    onOpenMap: (deliveryId: String) -> Unit
) {
    val context = LocalContext.current
    val user = AuthManager.currentUser ?: return
    // Cada rol solo ve lo que le corresponde (se recalcula cuando cambian los datos)
    val deliveries = AppData.deliveriesFor(user)

    var assignTarget by remember { mutableStateOf<Delivery?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Servicios / Paquetes", color = Gold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Gold)
                    }
                },
                actions = {
                    if (user.role == UserRole.ADMIN || user.role == UserRole.MANAGER) {
                        IconButton(onClick = onNavigateToEvidence) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Ver evidencias", tint = Gold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBlueLight)
            )
        },
        floatingActionButton = {
            if (user.role == UserRole.CLIENT) {
                ExtendedFloatingActionButton(
                    onClick = onNewDelivery,
                    containerColor = Gold,
                    contentColor = DarkBlue,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nuevo envío", fontWeight = FontWeight.Bold) }
                )
            }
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
                    text = when (user.role) {
                        UserRole.ADMIN, UserRole.MANAGER -> "Todos los servicios"
                        UserRole.DRIVER -> "Servicios disponibles / asignados"
                        UserRole.CLIENT -> "Mis envíos"
                    },
                    color = White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (deliveries.isEmpty()) {
                    Text(
                        text = if (user.role == UserRole.CLIENT)
                            "Aún no tienes envíos. Toca “Nuevo envío” para pedir uno."
                        else "No hay servicios por ahora.",
                        color = GrayText
                    )
                }
            }

            items(deliveries, key = { it.id }) { delivery ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = delivery.clientName, color = White, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = "Recoger: ${delivery.pickupAddress}", color = GrayText, fontSize = 13.sp)
                        Text(text = "Entregar: ${delivery.dropoffAddress}", color = GrayText, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusChip(status = delivery.status)
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = { onOpenMap(delivery.id) }) {
                                Text("Ver en mapa", color = Gold, fontSize = 13.sp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            when (user.role) {
                                UserRole.ADMIN, UserRole.MANAGER -> {
                                    if (delivery.status == DeliveryStatus.AVAILABLE ||
                                        delivery.status == DeliveryStatus.ASSIGNED
                                    ) {
                                        ActionButton(
                                            text = if (delivery.status == DeliveryStatus.AVAILABLE) "Asignar" else "Reasignar",
                                            onClick = { assignTarget = delivery }
                                        )
                                    }
                                }
                                UserRole.DRIVER -> {
                                    val mine = delivery.assignedDriverId == user.id
                                    when {
                                        delivery.status == DeliveryStatus.AVAILABLE ->
                                            ActionButton("Aceptar") {
                                                if (!AppData.acceptDelivery(delivery.id)) toast("No se pudo aceptar")
                                            }
                                        delivery.status == DeliveryStatus.ASSIGNED && mine ->
                                            ActionButton("Iniciar ruta") {
                                                if (!AppData.startDelivery(delivery.id)) toast("No se pudo iniciar")
                                            }
                                        delivery.status == DeliveryStatus.ON_THE_WAY && mine ->
                                            ActionButton("Entregar (foto)") {
                                                onNavigateToTakePhoto(delivery.id)
                                            }
                                    }
                                }
                                UserRole.CLIENT -> {}
                            }
                        }

                        if (delivery.assignedDriverName != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Repartidor: ${delivery.assignedDriverName}",
                                color = GrayText,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(88.dp)) }
        }
    }

    // Elegir repartidor
    assignTarget?.let { target ->
        val drivers = AppData.users.filter { it.role == UserRole.DRIVER }
        AlertDialog(
            onDismissRequest = { assignTarget = null },
            title = { Text("Asignar repartidor", color = White) },
            text = {
                Column {
                    if (drivers.isEmpty()) {
                        Text("No hay repartidores registrados.", color = GrayText)
                    }
                    drivers.forEach { driver ->
                        TextButton(
                            onClick = {
                                if (!AppData.assignDelivery(target.id, driver.id)) toast("No se pudo asignar")
                                assignTarget = null
                            }
                        ) {
                            Text(
                                text = driver.name + if (driver.isOnline) "  (en línea)" else "",
                                color = Gold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignTarget = null }) { Text("Cancelar", color = GrayText) }
            },
            containerColor = DarkBlueLight
        )
    }
}

@Composable
private fun ActionButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DarkBlue),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
fun StatusChip(status: DeliveryStatus) {
    val color = when (status) {
        DeliveryStatus.AVAILABLE -> Gold
        DeliveryStatus.ASSIGNED -> GoldLight
        DeliveryStatus.ON_THE_WAY -> SuccessGreen
        DeliveryStatus.DELIVERED -> GrayText
    }
    Surface(
        color = color.copy(alpha = 0.2f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.label.uppercase(),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
