package com.kometexpress.app.data

import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.kometexpress.app.util.PhotoCompressor
import com.kometexpress.app.util.awaitResult
import java.io.File

/**
 * Datos compartidos entre todos los dispositivos (Cloud Firestore).
 *
 * Las listas (users, deliveries, evidences) se mantienen al día solas con listeners en tiempo real
 * y cada rol solo se suscribe a lo que tiene permiso de ver. Las reglas de seguridad reales
 * están en el servidor (archivo firestore.rules).
 */
object AppData {
    /** Único administrador principal. */
    const val ADMIN_EMAIL = "dylandrm89@gmail.com"

    private const val TAG = "KometData"
    private const val MIN_LOCATION_WRITE_MS = 20_000L

    val users = mutableStateListOf<User>()
    val deliveries = mutableStateListOf<Delivery>()
    val evidences = mutableStateListOf<DeliveryEvidence>()

    /** Último error para mostrar al usuario (la pantalla principal lo muestra y lo limpia). */
    var lastError by mutableStateOf<String?>(null)

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    private var selfReg: ListenerRegistration? = null
    private val roleRegs = mutableListOf<ListenerRegistration>()
    private var listeningRole: UserRole? = null
    private val availableMap = LinkedHashMap<String, Delivery>()
    private val mineMap = LinkedHashMap<String, Delivery>()
    private var lastLocationWrite = 0L

    fun isAdminEmail(email: String?): Boolean = email?.trim().equals(ADMIN_EMAIL, ignoreCase = true)

    // ───────────────────────── Conexión con la nube ─────────────────────────

    /** Empieza a escuchar el perfil del usuario y, según su rol, los datos que le corresponden. */
    fun start(uid: String, email: String, displayName: String?) {
        stop()
        selfReg = db.collection("users").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "perfil: ${err.message}")
                AuthManager.onProfileError("No se pudo cargar tu perfil. Revisa tu conexión e inténtalo de nuevo.")
                return@addSnapshotListener
            }
            if (snap == null) return@addSnapshotListener

            if (!snap.exists()) {
                // Sin perfil en el servidor: se crea (salvo que se esté registrando ahora mismo)
                if (!snap.metadata.isFromCache && !AuthManager.registering) {
                    val role = if (isAdminEmail(email)) UserRole.ADMIN else UserRole.CLIENT
                    createProfile(uid, displayName ?: email.substringBefore('@'), email, role)
                        .addOnFailureListener {
                            Log.w(TAG, "crear perfil: ${it.message}")
                            AuthManager.onProfileError("No se pudo crear tu perfil.")
                        }
                }
                return@addSnapshotListener
            }

            val me = parseUser(snap) ?: return@addSnapshotListener
            upsertUser(me)
            if (me.role != listeningRole) startRoleListeners(me.role, uid)
            AuthManager.onProfileReady(uid)
        }
    }

    fun stop() {
        selfReg?.remove()
        selfReg = null
        stopRoleListeners()
        Snapshot.withMutableSnapshot {
            users.clear()
            deliveries.clear()
            evidences.clear()
        }
    }

    private fun stopRoleListeners() {
        roleRegs.forEach { it.remove() }
        roleRegs.clear()
        listeningRole = null
        availableMap.clear()
        mineMap.clear()
    }

    private fun startRoleListeners(role: UserRole, uid: String) {
        stopRoleListeners()
        Snapshot.withMutableSnapshot {
            deliveries.clear()
            evidences.clear()
        }
        listeningRole = role

        when (role) {
            UserRole.ADMIN, UserRole.MANAGER -> {
                roleRegs += db.collection("users").addSnapshotListener { s, e ->
                    if (e != null || s == null) return@addSnapshotListener logListenerError("users", e)
                    val list = s.documents.mapNotNull { parseUser(it) }
                    Snapshot.withMutableSnapshot {
                        users.clear()
                        users.addAll(list)
                    }
                }
                roleRegs += db.collection("deliveries")
                    .orderBy("createdAt", Query.Direction.DESCENDING).limit(200)
                    .addSnapshotListener { s, e ->
                        if (e != null || s == null) return@addSnapshotListener logListenerError("deliveries", e)
                        setDeliveries(s.documents.mapNotNull { parseDelivery(it) })
                    }
                roleRegs += db.collection("evidences")
                    .orderBy("timestamp", Query.Direction.DESCENDING).limit(100)
                    .addSnapshotListener { s, e ->
                        if (e != null || s == null) return@addSnapshotListener logListenerError("evidences", e)
                        val list = s.documents.mapNotNull { parseEvidence(it) }
                        Snapshot.withMutableSnapshot {
                            evidences.clear()
                            evidences.addAll(list)
                        }
                    }
            }

            UserRole.DRIVER -> {
                roleRegs += db.collection("deliveries")
                    .whereEqualTo("status", DeliveryStatus.AVAILABLE.name).limit(100)
                    .addSnapshotListener { s, e ->
                        if (e != null || s == null) return@addSnapshotListener logListenerError("disponibles", e)
                        availableMap.clear()
                        s.documents.mapNotNull { parseDelivery(it) }.forEach { availableMap[it.id] = it }
                        publishDriverDeliveries()
                    }
                roleRegs += db.collection("deliveries")
                    .whereEqualTo("assignedDriverId", uid).limit(100)
                    .addSnapshotListener { s, e ->
                        if (e != null || s == null) return@addSnapshotListener logListenerError("míos", e)
                        mineMap.clear()
                        s.documents.mapNotNull { parseDelivery(it) }.forEach { mineMap[it.id] = it }
                        publishDriverDeliveries()
                    }
            }

            UserRole.CLIENT -> {
                roleRegs += db.collection("deliveries")
                    .whereEqualTo("clientId", uid).limit(100)
                    .addSnapshotListener { s, e ->
                        if (e != null || s == null) return@addSnapshotListener logListenerError("envíos", e)
                        setDeliveries(s.documents.mapNotNull { parseDelivery(it) })
                    }
            }
        }
    }

    private fun logListenerError(what: String, e: Exception?) {
        Log.w(TAG, "listener $what: ${e?.message}")
    }

    private fun publishDriverDeliveries() {
        val merged = LinkedHashMap(availableMap)
        merged.putAll(mineMap)
        setDeliveries(merged.values.toList())
    }

    private fun setDeliveries(list: List<Delivery>) {
        val sorted = list.sortedByDescending { it.createdAt }
        Snapshot.withMutableSnapshot {
            deliveries.clear()
            deliveries.addAll(sorted)
        }
    }

    private fun upsertUser(u: User) {
        Snapshot.withMutableSnapshot {
            val i = users.indexOfFirst { it.id == u.id }
            if (i >= 0) users[i] = u else users.add(u)
        }
    }

    // ───────────────────────── Perfiles ─────────────────────────

    fun createProfile(uid: String, name: String, email: String, role: UserRole): Task<Void> =
        db.collection("users").document(uid).set(
            mapOf(
                "name" to name,
                "email" to email,
                "role" to role.name,
                "phone" to "",
                "latitude" to 0.0,
                "longitude" to 0.0
            )
        )

    fun findUser(id: String): User? = users.find { it.id == id }

    /** Solo el admin; el admin principal no se puede modificar y nadie más puede ser ADMIN. */
    fun setRole(userId: String, role: UserRole): Boolean {
        if (!AuthManager.isAdmin()) return false
        if (role == UserRole.ADMIN) return false
        val target = findUser(userId) ?: return false
        if (isAdminEmail(target.email)) return false
        db.collection("users").document(userId).update("role", role.name)
            .addOnFailureListener { onFail("cambiar rol", it) }
        return true
    }

    /** El admin envía a otro usuario un correo para que cree una contraseña nueva. */
    fun sendPasswordReset(userId: String): Boolean {
        if (!AuthManager.isAdmin()) return false
        val target = findUser(userId) ?: return false
        if (isAdminEmail(target.email)) return false
        FirebaseAuth.getInstance().sendPasswordResetEmail(target.email)
            .addOnFailureListener { onFail("restablecer contraseña", it) }
        return true
    }

    /** Guarda la ubicación del repartidor (máximo una vez cada ~20 segundos). */
    fun updateDriverLocation(userId: String, lat: Double, lng: Double) {
        val now = System.currentTimeMillis()
        if (now - lastLocationWrite < MIN_LOCATION_WRITE_MS) return
        lastLocationWrite = now
        db.collection("users").document(userId).update(
            mapOf(
                "latitude" to lat,
                "longitude" to lng,
                "lastSeen" to FieldValue.serverTimestamp()
            )
        ).addOnFailureListener { Log.w(TAG, "ubicación: ${it.message}") }
    }

    // ───────────────────────── Entregas ─────────────────────────

    /** Lo que cada rol tiene permitido ver (además del filtro del servidor). */
    fun deliveriesFor(user: User): List<Delivery> = when (user.role) {
        UserRole.ADMIN, UserRole.MANAGER -> deliveries.toList()
        UserRole.DRIVER -> deliveries.filter {
            it.status == DeliveryStatus.AVAILABLE || it.assignedDriverId == user.id
        }
        UserRole.CLIENT -> deliveries.filter { it.clientId == user.id }
    }

    fun evidencesFor(user: User): List<DeliveryEvidence> =
        if (user.role == UserRole.ADMIN || user.role == UserRole.MANAGER) evidences.toList()
        else emptyList()

    /** Un cliente pide un envío indicando dónde se recoge y dónde se entrega. */
    fun createDelivery(
        pickupAddress: String, pickupLat: Double, pickupLng: Double,
        dropoffAddress: String, dropoffLat: Double, dropoffLng: Double
    ): Boolean {
        val user = AuthManager.currentUser ?: return false
        if (user.role != UserRole.CLIENT) return false
        val pickup = pickupAddress.trim()
        val dropoff = dropoffAddress.trim()
        if (pickup.length < 3 || dropoff.length < 3) return false
        if (pickupLat == 0.0 && pickupLng == 0.0) return false
        if (dropoffLat == 0.0 && dropoffLng == 0.0) return false

        db.collection("deliveries").add(
            mapOf<String, Any?>(
                "clientId" to user.id,
                "clientName" to user.name,
                "pickupAddress" to pickup,
                "pickupLat" to pickupLat,
                "pickupLng" to pickupLng,
                "dropoffAddress" to dropoff,
                "dropoffLat" to dropoffLat,
                "dropoffLng" to dropoffLng,
                "status" to DeliveryStatus.AVAILABLE.name,
                "assignedDriverId" to null,
                "assignedDriverName" to null,
                "createdAt" to System.currentTimeMillis()
            )
        ).addOnFailureListener { onFail("crear envío", it) }
        return true
    }

    /** Admin o manager asigna (o reasigna) un repartidor. */
    fun assignDelivery(deliveryId: String, driverId: String): Boolean {
        val me = AuthManager.currentUser ?: return false
        if (me.role != UserRole.ADMIN && me.role != UserRole.MANAGER) return false
        val driver = findUser(driverId)?.takeIf { it.role == UserRole.DRIVER } ?: return false
        val d = deliveries.find { it.id == deliveryId } ?: return false
        if (d.status != DeliveryStatus.AVAILABLE && d.status != DeliveryStatus.ASSIGNED) return false
        updateDelivery(
            deliveryId,
            mapOf(
                "status" to DeliveryStatus.ASSIGNED.name,
                "assignedDriverId" to driver.id,
                "assignedDriverName" to driver.name
            ),
            "asignar"
        )
        return true
    }

    /** Un repartidor toma una entrega disponible (si otro la tomó antes, el servidor la rechaza). */
    fun acceptDelivery(deliveryId: String): Boolean {
        val me = AuthManager.currentUser ?: return false
        if (me.role != UserRole.DRIVER) return false
        val d = deliveries.find { it.id == deliveryId } ?: return false
        if (d.status != DeliveryStatus.AVAILABLE) return false
        updateDelivery(
            deliveryId,
            mapOf(
                "status" to DeliveryStatus.ASSIGNED.name,
                "assignedDriverId" to me.id,
                "assignedDriverName" to me.name
            ),
            "aceptar"
        )
        return true
    }

    fun startDelivery(deliveryId: String): Boolean {
        val me = AuthManager.currentUser ?: return false
        if (me.role != UserRole.DRIVER) return false
        val d = deliveries.find { it.id == deliveryId } ?: return false
        if (d.status != DeliveryStatus.ASSIGNED || d.assignedDriverId != me.id) return false
        updateDelivery(deliveryId, mapOf("status" to DeliveryStatus.ON_THE_WAY.name), "iniciar ruta")
        return true
    }

    /**
     * Cierra la entrega: sube la foto (comprimida) con la última ubicación del repartidor
     * y marca el envío como entregado, todo en una sola operación. Si no hay internet,
     * queda en cola y se envía cuando vuelva la conexión.
     */
    fun completeDelivery(deliveryId: String, tempPhoto: File, comment: String): Boolean {
        val me = AuthManager.currentUser ?: return false
        if (me.role != UserRole.DRIVER) return false
        val d = deliveries.find { it.id == deliveryId } ?: return false
        if (d.status != DeliveryStatus.ON_THE_WAY || d.assignedDriverId != me.id) return false

        val photo = PhotoCompressor.toBase64(tempPhoto) ?: return false
        val fresh = findUser(me.id) ?: me

        val evRef = db.collection("evidences").document()
        val photoRef = db.collection("evidencePhotos").document(evRef.id)
        val batch = db.batch()
        batch.set(
            evRef,
            mapOf<String, Any>(
                "deliveryId" to d.id,
                "driverId" to me.id,
                "driverName" to me.name,
                "comment" to comment.trim(),
                "timestamp" to System.currentTimeMillis(),
                "latitude" to (if (fresh.hasLocation) fresh.latitude else 0.0),
                "longitude" to (if (fresh.hasLocation) fresh.longitude else 0.0)
            )
        )
        batch.set(photoRef, mapOf<String, Any>("data" to photo))
        batch.update(
            db.collection("deliveries").document(d.id),
            mapOf<String, Any>("status" to DeliveryStatus.DELIVERED.name)
        )
        batch.commit().addOnFailureListener { onFail("registrar entrega", it) }
        tempPhoto.delete()
        return true
    }

    /** Descarga la foto de una evidencia (solo admin y managers). */
    suspend fun loadPhoto(evidenceId: String): ByteArray? = try {
        val snap = db.collection("evidencePhotos").document(evidenceId).get().awaitResult()
        snap.getString("data")?.let { Base64.decode(it, Base64.NO_WRAP) }
    } catch (e: Exception) {
        Log.w(TAG, "foto: ${e.message}")
        null
    }

    private fun updateDelivery(id: String, fields: Map<String, Any>, action: String) {
        db.collection("deliveries").document(id).update(fields)
            .addOnFailureListener { onFail(action, it) }
    }

    private fun onFail(action: String, e: Exception) {
        Log.w(TAG, "$action: ${e.message}")
        lastError = if (e is FirebaseFirestoreException &&
            e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        ) {
            "No se pudo ($action): no tienes permiso, o alguien más ya cambió este envío."
        } else {
            "No se pudo ($action). Revisa tu conexión."
        }
    }

    // ───────────────────────── Lectura de documentos ─────────────────────────

    private fun parseUser(d: DocumentSnapshot): User? {
        val role = runCatching { UserRole.valueOf(d.getString("role") ?: "CLIENT") }
            .getOrDefault(UserRole.CLIENT)
        return User(
            id = d.id,
            name = d.getString("name") ?: "",
            email = d.getString("email") ?: "",
            role = role,
            phone = d.getString("phone") ?: "",
            latitude = d.getDouble("latitude") ?: 0.0,
            longitude = d.getDouble("longitude") ?: 0.0,
            lastSeen = d.getTimestamp("lastSeen", ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
        )
    }

    private fun parseDelivery(d: DocumentSnapshot): Delivery? {
        val status = runCatching { DeliveryStatus.valueOf(d.getString("status") ?: "") }.getOrNull()
            ?: return null
        return Delivery(
            id = d.id,
            clientId = d.getString("clientId") ?: "",
            clientName = d.getString("clientName") ?: "",
            pickupAddress = d.getString("pickupAddress") ?: "",
            pickupLat = d.getDouble("pickupLat") ?: 0.0,
            pickupLng = d.getDouble("pickupLng") ?: 0.0,
            dropoffAddress = d.getString("dropoffAddress") ?: "",
            dropoffLat = d.getDouble("dropoffLat") ?: 0.0,
            dropoffLng = d.getDouble("dropoffLng") ?: 0.0,
            status = status,
            assignedDriverId = d.getString("assignedDriverId"),
            assignedDriverName = d.getString("assignedDriverName"),
            createdAt = d.getLong("createdAt") ?: 0L
        )
    }

    private fun parseEvidence(d: DocumentSnapshot): DeliveryEvidence = DeliveryEvidence(
        id = d.id,
        deliveryId = d.getString("deliveryId") ?: "",
        driverId = d.getString("driverId") ?: "",
        driverName = d.getString("driverName") ?: "",
        comment = d.getString("comment") ?: "",
        timestamp = d.getLong("timestamp") ?: 0L,
        latitude = d.getDouble("latitude") ?: 0.0,
        longitude = d.getDouble("longitude") ?: 0.0
    )
}
