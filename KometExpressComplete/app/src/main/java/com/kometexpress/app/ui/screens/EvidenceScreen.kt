package com.kometexpress.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kometexpress.app.data.AppData
import com.kometexpress.app.data.AuthManager
import com.kometexpress.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenceScreen(onBack: () -> Unit) {
    val user = AuthManager.currentUser ?: return
    // Solo Admin y Manager reciben evidencias (lo valida también AppData)
    val evidences = AppData.evidencesFor(user)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Evidencias de entrega", color = Gold) },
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
        if (evidences.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = GrayText, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Aún no hay evidencias de entrega", color = GrayText)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Fotos enviadas por repartidores (${evidences.size})",
                        color = White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Solo Admin y Managers pueden ver estas evidencias",
                        color = GrayText,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                items(evidences, key = { it.id }) { evidence ->
                    val delivery = AppData.deliveries.find { it.id == evidence.deliveryId }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkBlueLight),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Gold, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = evidence.driverName, color = White, fontWeight = FontWeight.SemiBold)
                            }

                            if (delivery != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${delivery.clientName} · ${delivery.dropoffAddress}",
                                    color = GrayText,
                                    fontSize = 13.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Surface(
                                color = DarkBlue,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                            ) {
                                EvidencePhoto(evidenceId = evidence.id)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (evidence.comment.isNotEmpty()) {
                                Text(text = "Comentario: ${evidence.comment}", color = SoftWhite, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            Text(
                                text = if (evidence.hasLocation)
                                    "Ubicación: ${"%.5f".format(evidence.latitude)}, ${"%.5f".format(evidence.longitude)}"
                                else "Ubicación: no disponible",
                                color = GrayText,
                                fontSize = 12.sp
                            )

                            val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                .format(Date(evidence.timestamp))
                            Text(text = "Fecha: $date", color = GrayText, fontSize = 12.sp)
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}


private sealed interface PhotoState {
    data object Loading : PhotoState
    data object Failed : PhotoState
    data class Ready(val image: ImageBitmap) : PhotoState
}

/** Descarga la foto de la nube la primera vez que se ve (así la lista carga rápido). */
@Composable
private fun EvidencePhoto(evidenceId: String) {
    val state by produceState<PhotoState>(initialValue = PhotoState.Loading, evidenceId) {
        value = withContext(Dispatchers.Default) {
            val bytes = AppData.loadPhoto(evidenceId)
            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (bmp != null) PhotoState.Ready(bmp.asImageBitmap()) else PhotoState.Failed
        }
    }
    when (val st = state) {
        is PhotoState.Ready -> Image(
            bitmap = st.image,
            contentDescription = "Evidencia",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        PhotoState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Gold)
        }
        PhotoState.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No se pudo cargar la foto", color = GrayText, fontSize = 13.sp)
        }
    }
}
