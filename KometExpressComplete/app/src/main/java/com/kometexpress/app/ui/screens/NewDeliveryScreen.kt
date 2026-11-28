package com.kometexpress.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kometexpress.app.data.AppData
import com.kometexpress.app.ui.components.KometMap
import com.kometexpress.app.ui.components.MapPin
import com.kometexpress.app.ui.components.PIN_DROPOFF
import com.kometexpress.app.ui.components.PIN_PICKUP
import com.kometexpress.app.ui.theme.*
import com.kometexpress.app.util.Geocoding
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDeliveryScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pickupText by rememberSaveable { mutableStateOf("") }
    var dropoffText by rememberSaveable { mutableStateOf("") }
    var pickupLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickupLng by rememberSaveable { mutableStateOf<Double?>(null) }
    var dropoffLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var dropoffLng by rememberSaveable { mutableStateOf<Double?>(null) }
    /** Qué punto se marca al tocar el mapa: 0 = recogida, 1 = entrega. */
    var target by rememberSaveable { mutableStateOf(0) }
    var message by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }

    fun search(forPickup: Boolean) {
        val text = if (forPickup) pickupText else dropoffText
        if (text.trim().length < 3) {
            message = "Escribe la dirección (con la ciudad) antes de buscar"
            return
        }
        searching = true
        message = "Buscando…"
        scope.launch {
            val result = Geocoding.search(context, text)
            if (result != null) {
                if (forPickup) {
                    pickupLat = result.lat; pickupLng = result.lng
                    target = 1
                } else {
                    dropoffLat = result.lat; dropoffLng = result.lng
                }
                message = (if (forPickup) "Recogida ubicada. " else "Entrega ubicada. ") +
                        "Si el pin no está bien, toca el mapa para moverlo."
            } else {
                message = "No se encontró esa dirección. Agrega la ciudad o toca el mapa para marcar el punto."
            }
            searching = false
        }
    }

    val pins = buildList {
        val pLat = pickupLat; val pLng = pickupLng
        if (pLat != null && pLng != null) add(MapPin(pLat, pLng, "Recogida", "R", PIN_PICKUP))
        val dLat = dropoffLat; val dLng = dropoffLng
        if (dLat != null && dLng != null) add(MapPin(dLat, dLng, "Entrega", "E", PIN_DROPOFF))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nuevo envío", color = Gold) },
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
                .padding(horizontal = 16.dp)
                .imePadding()
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            AddressField(
                label = "¿Dónde se recoge el paquete?",
                value = pickupText,
                onValueChange = { pickupText = it },
                located = pickupLat != null,
                enabled = !searching,
                onSearch = { search(true) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            AddressField(
                label = "¿Dónde se entrega?",
                value = dropoffText,
                onValueChange = { dropoffText = it },
                located = dropoffLat != null,
                enabled = !searching,
                onSearch = { search(false) }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Escribe la dirección con la ciudad y toca la lupa, o marca el punto tocando el mapa.",
                color = GrayText,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    labelColor = White,
                    selectedContainerColor = Gold,
                    selectedLabelColor = DarkBlue
                )
                FilterChip(
                    selected = target == 0,
                    onClick = { target = 0 },
                    label = { Text("Tocar mapa: Recogida") },
                    colors = chipColors
                )
                FilterChip(
                    selected = target == 1,
                    onClick = { target = 1 },
                    label = { Text("Tocar mapa: Entrega") },
                    colors = chipColors
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            KometMap(
                pins = pins,
                fitKey = pins.size,
                onMapTap = { lat, lng ->
                    if (target == 0) {
                        pickupLat = lat; pickupLng = lng
                        if (pickupText.isBlank()) pickupText = "Punto marcado en el mapa"
                        message = "Punto de recogida marcado"
                    } else {
                        dropoffLat = lat; dropoffLng = lng
                        if (dropoffText.isBlank()) dropoffText = "Punto marcado en el mapa"
                        message = "Punto de entrega marcado"
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
            )

            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = message, color = Gold, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val pLat = pickupLat; val pLng = pickupLng
                    val dLat = dropoffLat; val dLng = dropoffLng
                    if (pLat == null || pLng == null) {
                        message = "Falta ubicar la recogida en el mapa"
                    } else if (dLat == null || dLng == null) {
                        message = "Falta ubicar la entrega en el mapa"
                    } else if (AppData.createDelivery(pickupText, pLat, pLng, dropoffText, dLat, dLng)) {
                        Toast.makeText(context, "Envío solicitado", Toast.LENGTH_SHORT).show()
                        onDone()
                    } else {
                        message = "Revisa las direcciones e inténtalo de nuevo"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DarkBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("PEDIR ENVÍO", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AddressField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    located: Boolean,
    enabled: Boolean,
    onSearch: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(if (located) "$label ✓" else label) },
            singleLine = true,
            colors = kometFieldColors(),
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSearch, enabled = enabled) {
            Icon(Icons.Default.Search, contentDescription = "Buscar en el mapa", tint = Gold)
        }
    }
}
