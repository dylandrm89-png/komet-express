package com.kometexpress.app.util

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Convierte una dirección escrita en coordenadas. No necesita API key:
 * primero usa el buscador del teléfono y, si no encuentra, el de OpenStreetMap (Nominatim).
 * Las búsquedas están limitadas a Colombia para que las direcciones salgan más exactas.
 */
object Geocoding {
    data class Result(val lat: Double, val lng: Double, val label: String)

    // Caja que cubre Colombia (sur, oeste, norte, este)
    private const val CO_SOUTH = -4.3
    private const val CO_WEST = -79.1
    private const val CO_NORTH = 13.5
    private const val CO_EAST = -66.8

    suspend fun search(context: Context, query: String): Result? = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 3) return@withContext null
        searchWithAndroid(context, q) ?: searchWithNominatim(q)
    }

    @Suppress("DEPRECATION")
    private fun searchWithAndroid(context: Context, q: String): Result? = try {
        if (!Geocoder.isPresent()) {
            null
        } else {
            Geocoder(context, Locale("es", "CO"))
                .getFromLocationName(q, 1, CO_SOUTH, CO_WEST, CO_NORTH, CO_EAST)
                ?.firstOrNull()
                ?.let { Result(it.latitude, it.longitude, it.getAddressLine(0) ?: q) }
        }
    } catch (e: Exception) {
        null
    }

    private fun searchWithNominatim(q: String): Result? = try {
        val url = URL(
            "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=co&q=" +
                    URLEncoder.encode(q, "UTF-8")
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("User-Agent", "KometExpress/1.2 (app de entregas)")
        conn.setRequestProperty("Accept-Language", "es")
        try {
            if (conn.responseCode != 200) {
                null
            } else {
                val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                if (arr.length() == 0) {
                    null
                } else {
                    val o = arr.getJSONObject(0)
                    Result(o.getString("lat").toDouble(), o.getString("lon").toDouble(), o.optString("display_name", q))
                }
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        null
    }
}
