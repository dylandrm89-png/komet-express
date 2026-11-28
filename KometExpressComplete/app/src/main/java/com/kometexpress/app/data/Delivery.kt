package com.kometexpress.app.data

enum class DeliveryStatus(val label: String) {
    AVAILABLE("Disponible"),
    ASSIGNED("Asignado"),
    ON_THE_WAY("En camino"),
    DELIVERED("Entregado")
}

data class Delivery(
    val id: String,
    val clientId: String,
    val clientName: String,
    /** Dónde se recoge el paquete. */
    val pickupAddress: String,
    val pickupLat: Double,
    val pickupLng: Double,
    /** Dónde se entrega el paquete. */
    val dropoffAddress: String,
    val dropoffLat: Double,
    val dropoffLng: Double,
    val status: DeliveryStatus = DeliveryStatus.AVAILABLE,
    val assignedDriverId: String? = null,
    val assignedDriverName: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val hasPickupPoint: Boolean get() = pickupLat != 0.0 || pickupLng != 0.0
    val hasDropoffPoint: Boolean get() = dropoffLat != 0.0 || dropoffLng != 0.0
}

data class DeliveryEvidence(
    val id: String,
    val deliveryId: String,
    val driverId: String,
    val driverName: String,
    val comment: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
) {
    val hasLocation: Boolean get() = latitude != 0.0 || longitude != 0.0
}
