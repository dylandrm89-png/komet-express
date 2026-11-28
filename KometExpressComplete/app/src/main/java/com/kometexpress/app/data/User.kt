package com.kometexpress.app.data

enum class UserRole {
    ADMIN,
    MANAGER,
    DRIVER,
    CLIENT
}

/** Un repartidor se considera "en línea" si reportó ubicación en los últimos 2 minutos. */
const val ONLINE_WINDOW_MS = 2 * 60 * 1000L

/** Perfil de un usuario. La contraseña NO está aquí: la guarda Firebase Authentication. */
data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: UserRole,
    val phone: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val lastSeen: Long = 0L
) {
    val hasLocation: Boolean get() = lastSeen > 0L && (latitude != 0.0 || longitude != 0.0)
    val isOnline: Boolean
        get() = lastSeen > 0L && System.currentTimeMillis() - lastSeen < ONLINE_WINDOW_MS
}
