package com.kometexpress.app.data

import android.content.Context
import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.kometexpress.app.util.awaitResult

enum class AuthStatus {
    /** Firebase todavía no está configurado (falta google-services.json). */
    NOT_CONFIGURED,
    /** Hay sesión y se está cargando el perfil. */
    LOADING,
    SIGNED_OUT,
    /** El admin debe confirmar su correo antes de entrar. */
    NEEDS_VERIFICATION,
    SIGNED_IN
}

/**
 * Cuentas con Firebase Authentication: la contraseña es la misma en todos tus dispositivos
 * y se puede recuperar por correo.
 */
object AuthManager {
    var status by mutableStateOf(AuthStatus.LOADING)
        private set
    var profileError by mutableStateOf<String?>(null)
        private set
    var pendingEmail by mutableStateOf("")
        private set

    /** true mientras se crea una cuenta nueva (evita crear el perfil dos veces). */
    var registering = false
        private set

    private var uid by mutableStateOf<String?>(null)
    private var auth: FirebaseAuth? = null

    val currentUser: User?
        get() = if (status == AuthStatus.SIGNED_IN) uid?.let { AppData.findUser(it) } else null

    fun init(context: Context) {
        if (auth != null || status == AuthStatus.NOT_CONFIGURED) return
        if (FirebaseApp.getApps(context).isEmpty()) {
            status = AuthStatus.NOT_CONFIGURED
            return
        }
        val a = FirebaseAuth.getInstance()
        auth = a
        a.addAuthStateListener { onAuthChanged(it.currentUser) }
    }

    private fun onAuthChanged(fu: FirebaseUser?) {
        profileError = null
        if (fu == null) {
            AppData.stop()
            uid = null
            pendingEmail = ""
            status = AuthStatus.SIGNED_OUT
            return
        }
        pendingEmail = fu.email ?: ""
        uid = fu.uid
        if (AppData.isAdminEmail(fu.email) && !fu.isEmailVerified) {
            AppData.stop()
            status = AuthStatus.NEEDS_VERIFICATION
            return
        }
        status = AuthStatus.LOADING
        AppData.start(fu.uid, fu.email ?: "", fu.displayName)
    }

    // Llamados por AppData cuando carga (o falla) el perfil
    fun onProfileReady(userId: String) {
        if (uid == userId && status == AuthStatus.LOADING) {
            profileError = null
            status = AuthStatus.SIGNED_IN
        }
    }

    fun onProfileError(message: String) {
        if (status == AuthStatus.LOADING) profileError = message
    }

    // ───────────────────────── Acciones ─────────────────────────

    /** Devuelve un mensaje de error, o null si salió bien. */
    suspend fun login(email: String, password: String): String? {
        val a = auth ?: return "Firebase no está configurado"
        if (email.isBlank() || password.isEmpty()) return "Escribe tu correo y tu contraseña"
        return try {
            a.signInWithEmailAndPassword(email.trim(), password).awaitResult()
            null
        } catch (e: Exception) {
            friendlyError(e)
        }
    }

    /** Crea una cuenta de cliente. Devuelve un mensaje de error, o null si salió bien. */
    suspend fun register(name: String, email: String, password: String): String? {
        val a = auth ?: return "Firebase no está configurado"
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) return "Escribe tu nombre"
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) return "Correo no válido"
        if (password.length < 6) return "La contraseña debe tener al menos 6 caracteres"

        registering = true
        return try {
            val result = a.createUserWithEmailAndPassword(cleanEmail, password).awaitResult()
            val fu = result.user ?: return "No se pudo crear la cuenta"
            fu.updateProfile(
                UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
            ).awaitResult()
            if (AppData.isAdminEmail(cleanEmail)) {
                // El admin confirma su correo; su perfil se crea al verificarlo
                fu.sendEmailVerification().awaitResult()
            } else {
                AppData.createProfile(fu.uid, cleanName, cleanEmail, UserRole.CLIENT).awaitResult()
            }
            null
        } catch (e: Exception) {
            friendlyError(e)
        } finally {
            registering = false
        }
    }

    /** Envía un correo para crear una contraseña nueva. */
    suspend fun sendPasswordReset(email: String): String? {
        val a = auth ?: return "Firebase no está configurado"
        val clean = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(clean).matches()) return "Escribe tu correo"
        return try {
            a.sendPasswordResetEmail(clean).awaitResult()
            null
        } catch (e: Exception) {
            if (e is FirebaseAuthInvalidUserException) null else friendlyError(e)
        }
    }

    /** Pantalla de verificación del admin: revisa si ya confirmó el correo. */
    suspend fun refreshVerification(): String? {
        val fu = auth?.currentUser ?: return "No hay sesión iniciada"
        return try {
            fu.reload().awaitResult()
            if (!fu.isEmailVerified) {
                "Todavía no está verificado. Abre el enlace que te llegó al correo y vuelve a intentarlo."
            } else {
                fu.getIdToken(true).awaitResult() // actualiza el permiso de administrador
                onAuthChanged(fu)
                null
            }
        } catch (e: Exception) {
            friendlyError(e)
        }
    }

    suspend fun resendVerification(): String? {
        val fu = auth?.currentUser ?: return "No hay sesión iniciada"
        return try {
            fu.sendEmailVerification().awaitResult()
            null
        } catch (e: Exception) {
            friendlyError(e)
        }
    }

    fun logout() {
        auth?.signOut()
    }

    fun isAdmin(): Boolean = currentUser?.role == UserRole.ADMIN
    fun canSeeDrivers(): Boolean = currentUser?.let { it.role != UserRole.CLIENT } ?: false

    private fun friendlyError(e: Exception): String = when (e) {
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo"
        is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil (mínimo 6 caracteres)"
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> "Correo o contraseña incorrectos"
        is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera unos minutos e inténtalo de nuevo."
        is FirebaseNetworkException -> "Sin conexión a internet"
        else -> "No se pudo completar la acción (${e.javaClass.simpleName})"
    }
}
