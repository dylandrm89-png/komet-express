package com.kometexpress.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.data.AppData
import com.kometexpress.app.data.AuthManager
import com.kometexpress.app.data.UserRole
import com.kometexpress.app.ui.components.KometMap
import com.kometexpress.app.ui.components.MapPin
import com.kometexpress.app.ui.components.PIN_DRIVER
import com.kometexpress.app.ui.components.PIN_DROPOFF
import com.kometexpress.app.ui.components.PIN_PICKUP
import com.kometexpress.app.ui.theme.*

/** Muestra un envío en el mapa: dónde se recoge (R), dónde se entrega (E) y el repartidor (M). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryMapScreen(deliveryId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val user = AuthManager.currentUser ?: return
    val delivery = AppData.deliveries.find { it.id == deliveryId } ?: return

    val driver = delivery.assignedDriverId?.let { AppData.findUser(it) }

    val pins = buildList {
        if (delivery.hasPickupPoint) {
            add(MapPin(delivery.pickupLat, delivery.pickupLng, "Recogida: ${delivery.pickupAddress}", "R", PIN_PICKUP))
        }
        if (delivery.hasDropoffPoint) {
            add(MapPin(delivery.dropoffLat, delivery.dropoffLng, "Entrega: ${delivery.dropoffAddress}", "E", PIN_DROPOFF))
        }
        // El repartidor solo se muestra a quienes pueden ver repartidores
        if (user.role != UserRole.CLIENT && driver != null && driver.isOnline && driver.hasLocation) {
            add(MapPin(driver.latitude, driver.longitude, "Repartidor: ${driver.name}", "M", PIN_DRIVER))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Envío en el mapa", color = Gold) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(delivery.clientName, color = White, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("R  Recoger: ${delivery.pickupAddress}", color = GrayText, fontSize = 13.sp)
                    Text("E  Entregar: ${delivery.dropoffAddress}", color = GrayText, fontSize = 13.sp)
                    if (user.role != UserRole.CLIENT) {
                        Text("M  Repartidor (si está en línea)", color = GrayText, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            KometMap(
                pins = pins,
                fitKey = deliveryId,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
            )

            // Navegación con la app de mapas que tenga el teléfono (sin API key)
            if (user.role != UserRole.CLIENT) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (delivery.hasPickupPoint) {
                        Button(
                            onClick = {
                                openNavigation(context, delivery.pickupLat, delivery.pickupLng, "Recogida")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DarkBlue),
                            modifier = Modifier.weight(1f)
                        ) { Text("Ir a recogida", fontSize = 13.sp) }
                    }
                    if (delivery.hasDropoffPoint) {
                        Button(
                            onClick = {
                                openNavigation(context, delivery.dropoffLat, delivery.dropoffLng, "Entrega")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DarkBlue),
                            modifier = Modifier.weight(1f)
                        ) { Text("Ir a entrega", fontSize = 13.sp) }
                    }
                }
            }
        }
    }
}

private fun openNavigation(context: Context, lat: Double, lng: Double, label: String) {
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No hay una app de mapas instalada", Toast.LENGTH_SHORT).show()
    }
}
