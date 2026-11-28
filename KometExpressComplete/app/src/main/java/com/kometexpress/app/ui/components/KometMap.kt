package com.kometexpress.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

/** Colores de los pines. */
const val PIN_PICKUP = 0xFF2ECC71.toInt()   // verde  → recogida
const val PIN_DROPOFF = 0xFFE74C3C.toInt()  // rojo   → entrega
const val PIN_DRIVER = 0xFF2E86DE.toInt()   // azul   → repartidor

/** Centro del mapa cuando todavía no hay ningún punto (Bogotá, Colombia). Cámbialo si operas en otra ciudad. */
private const val DEFAULT_LAT = 4.7110
private const val DEFAULT_LNG = -74.0721

data class MapPin(
    val lat: Double,
    val lng: Double,
    val title: String,
    val label: String,
    val color: Int
)

private var osmReady = false

private fun initOsmdroid(context: Context) {
    if (osmReady) return
    val cfg = Configuration.getInstance()
    cfg.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    cfg.userAgentValue = context.packageName // obligatorio para descargar el mapa
    val base = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    cfg.osmdroidBasePath = base
    cfg.osmdroidTileCache = File(base, "tiles").apply { mkdirs() }
    osmReady = true
}

private fun pinIcon(context: Context, color: Int, letter: String): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val size = (38 * d).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = Color.WHITE
    c.drawCircle(size / 2f, size / 2f, size / 2f, p)
    p.color = color
    c.drawCircle(size / 2f, size / 2f, size / 2f - 3 * d, p)
    p.color = Color.WHITE
    p.textAlign = Paint.Align.CENTER
    p.textSize = 17 * d
    p.typeface = Typeface.DEFAULT_BOLD
    c.drawText(letter, size / 2f, size / 2f - (p.descent() + p.ascent()) / 2f, p)
    return BitmapDrawable(context.resources, bmp)
}

/**
 * Mapa de OpenStreetMap (gratis, sin API key).
 *
 * @param pins puntos a mostrar.
 * @param onMapTap si no es null, se llama con la latitud/longitud donde el usuario toca el mapa.
 * @param fitKey el mapa se reencuadra sobre los pines cada vez que este valor cambia.
 */
@Composable
fun KometMap(
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    onMapTap: ((lat: Double, lng: Double) -> Unit)? = null,
    fitKey: Any? = null
) {
    val tapHandler = rememberUpdatedState(onMapTap)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            initOsmdroid(ctx)
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(12.0)
                controller.setCenter(GeoPoint(DEFAULT_LAT, DEFAULT_LNG))
            }
        },
        update = { map ->
            map.overlays.clear()

            // Capa de toques (siempre primero, queda debajo de los pines)
            map.overlays.add(
                MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                        val cb = tapHandler.value ?: return false
                        cb(p.latitude, p.longitude)
                        return true
                    }

                    override fun longPressHelper(p: GeoPoint): Boolean = false
                })
            )

            pins.forEach { pin ->
                val marker = Marker(map)
                marker.position = GeoPoint(pin.lat, pin.lng)
                marker.title = pin.title
                marker.icon = pinIcon(map.context, pin.color, pin.label)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                map.overlays.add(marker)
            }

            // Reencuadrar solo cuando cambia fitKey (no en cada actualización)
            if (map.tag != fitKey) {
                map.tag = fitKey
                if (pins.size == 1) {
                    map.controller.setZoom(16.0)
                    map.controller.setCenter(GeoPoint(pins[0].lat, pins[0].lng))
                } else if (pins.size > 1) {
                    val box = BoundingBox.fromGeoPoints(pins.map { GeoPoint(it.lat, it.lng) })
                        .increaseByScale(1.5f)
                    map.post { map.zoomToBoundingBox(box, false) }
                }
            }
            map.invalidate()
        },
        onRelease = { it.onDetach() }
    )
}
