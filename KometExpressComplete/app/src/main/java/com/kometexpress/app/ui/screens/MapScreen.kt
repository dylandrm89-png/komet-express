package com.kometexpress.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.data.AppData
import com.kometexpress.app.data.UserRole
import com.kometexpress.app.ui.components.KometMap
import com.kometexpress.app.ui.components.MapPin
import com.kometexpress.app.ui.components.PIN_DRIVER
import com.kometexpress.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mapa real (OpenStreetMap) con la posición de los repartidores que están en línea. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(onBack: () -> Unit) {
    val drivers = AppData.users.filter { it.role == UserRole.DRIVER }
    val online = drivers.filter { it.isOnline && it.hasLocation }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mapa en vivo - Repartidores", color = Gold) },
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
            KometMap(
                pins = online.map {
                    MapPin(it.latitude, it.longitude, it.name, "M", PIN_DRIVER)
                },
                fitKey = online.map { it.id },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Repartidores en línea (${online.size} de ${drivers.size})",
                color = White,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn {
                items(drivers, key = { it.id }) { driver ->
                    Card(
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
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (driver.isOnline) SuccessGreen else GrayText,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(text = driver.name, color = White, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (driver.isOnline) "En línea" else "Desconectado",
                                    color = if (driver.isOnline) SuccessGreen else GrayText,
                                    fontSize = 13.sp
                                )
                                if (!driver.isOnline && driver.hasLocation) {
                                    val time = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                                        .format(Date(driver.lastSeen))
                                    Text(
                                        text = "Última ubicación: $time",
                                        color = GrayText,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
