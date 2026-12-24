package com.vexora.app.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.vexora.app.core.model.AuthMode
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.RegistrationDraft
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole
import com.vexora.app.data.local.VexoraDatabase
import com.vexora.app.data.local.restoreSession
import com.vexora.app.data.local.saveSession
import java.util.UUID
import kotlinx.coroutines.tasks.await

class SetupRequiredException(message: String) : Exception(message)
class AuthFailedException(message: String) : Exception(message)

/**
 * Single entry point for authentication and tenant provisioning (MVVM:
 * ViewModels talk only to this repository).
 *
 * Firestore layout - tenant isolation by construction:
 *   tenants/{tenantId}                     company document
 *   tenants/{tenantId}/users/{uid}         membership + role inside tenant
 *   users/{uid}                            pointer: tenantId + role
 *   tenants/{tenantId}/<module>/...        all future business data
 *
 * When google-services.json has not been added yet, Firebase is absent and
 * the app runs in a clearly-labelled local preview mode (Room only) so the
 * full onboarding flow can be tested. No credentials are hardcoded, and
 * preview mode never stores the typed password anywhere.
 */
class VexoraRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = VexoraDatabase.get(appContext).dao()

    val firebaseConfigured: Boolean
        get() = FirebaseApp.getApps(appContext).isNotEmpty()

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    /**
     * Google Sign-In server (web) client ID: local.properties/environment override first,
     * otherwise the default_web_client_id generated from google-services.json.
     */
    fun googleWebClientId(): String {
        val overrideId = appContext.resources.getIdentifier(
            "vexora_google_web_client_id", "string", appContext.packageName
        )
        if (overrideId != 0 && appContext.getString(overrideId).isNotBlank()) {
            return appContext.getString(overrideId)
        }
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id", "string", appContext.packageName
        )
        return if (resId != 0) appContext.getString(resId) else ""
    }

    suspend fun restoreSession(): Session? = dao.restoreSession()

    suspend fun registerCompany(draft: RegistrationDraft): Session {
        val tenantId = "tenant_" + UUID.randomUUID().toString().replace("-", "").take(20)
        val now = System.currentTimeMillis()

        if (!firebaseConfigured) {
            // Local preview: tenant + owner profile in Room only.
            val tenant = Tenant(
                id = tenantId, name = draft.companyName.trim(),
                businessType = draft.businessType, email = draft.businessEmail.trim(),
                phone = draft.phone.trim(), country = draft.country.trim(),
                city = draft.city.trim(), ownerUid = "local-owner", createdAtMillis = now
            )
            val profile = UserProfile(
                uid = "local-owner", tenantId = tenantId,
                name = draft.adminName.trim(), email = draft.adminEmail.trim(),
                role = UserRole.OWNER_ADMIN
            )
            val session = Session(tenant, profile, AuthMode.PREVIEW_LOCAL)
            dao.saveSession(session)
            return session
        }

        val credential = try {
            auth.createUserWithEmailAndPassword(draft.adminEmail.trim(), draft.adminPassword).await()
        } catch (e: FirebaseAuthException) {
            throw AuthFailedException(friendlyAuthError(e))
        }
        val uid = credential.user?.uid
            ?: throw AuthFailedException("Account creation failed. Please try again.")

        val tenant = Tenant(
            id = tenantId, name = draft.companyName.trim(),
            businessType = draft.businessType, email = draft.businessEmail.trim(),
            phone = draft.phone.trim(), country = draft.country.trim(),
            city = draft.city.trim(), ownerUid = uid, createdAtMillis = now
        )
        val profile = UserProfile(
            uid = uid, tenantId = tenantId, name = draft.adminName.trim(),
            email = draft.adminEmail.trim(), role = UserRole.OWNER_ADMIN
        )

        // Atomic provisioning: company + membership + user pointer together.
        val batch = firestore.batch()
        batch.set(firestore.collection("tenants").document(tenantId), tenant.toFirestoreMap())
        batch.set(
            firestore.collection("tenants").document(tenantId)
                .collection("users").document(uid),
            profile.toFirestoreMap()
        )
        batch.set(firestore.collection("users").document(uid), profile.toFirestoreMap())
        batch.commit().await()

        val session = Session(tenant, profile, AuthMode.FIREBASE)
        dao.saveSession(session)
        return session
    }

    suspend fun login(email: String, password: String): Session {
        requireFirebase()
        val credential = try {
            auth.signInWithEmailAndPassword(email.trim(), password).await()
        } catch (e: FirebaseAuthException) {
            throw AuthFailedException(friendlyAuthError(e))
        }
        val uid = credential.user?.uid
            ?: throw AuthFailedException("Login failed. Please try again.")
        return loadSessionFor(uid)
    }

    suspend fun loginWithGoogleIdToken(idToken: String): Session {
        requireFirebase()
        val credential = try {
            auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        } catch (e: FirebaseAuthException) {
            throw AuthFailedException(friendlyAuthError(e))
        }
        val uid = credential.user?.uid
            ?: throw AuthFailedException("Google Sign-In failed. Please try again.")
        return loadSessionFor(uid)
    }

    suspend fun sendPasswordReset(email: String) {
        requireFirebase()
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (e: FirebaseAuthException) {
            throw AuthFailedException(friendlyAuthError(e))
        }
    }

    suspend fun signOut() {
        if (firebaseConfigured) try { auth.signOut() } catch (e: Exception) { /* already signed out */ }
        dao.clearSession()
    }

    /** Loads the user's tenant + role, verifying membership before caching. */
    private suspend fun loadSessionFor(uid: String): Session {
        val userDoc = firestore.collection("users").document(uid).get().await()
        if (!userDoc.exists()) {
            throw AuthFailedException(
                "This account is not linked to a company yet. " +
                    "Create your company first, or ask your admin for an invite."
            )
        }
        val tenantId = userDoc.getString("tenantId").orEmpty()
        if (tenantId.isBlank()) throw AuthFailedException("Company link is missing for this account.")

        val tenantDoc = firestore.collection("tenants").document(tenantId).get().await()
        if (!tenantDoc.exists()) throw AuthFailedException("Company not found. Contact your admin.")

        val profile = UserProfile(
            uid = uid,
            tenantId = tenantId,
            name = userDoc.getString("name").orEmpty(),
            email = userDoc.getString("email").orEmpty(),
            role = UserRole.fromName(userDoc.getString("role")),
            active = userDoc.getBoolean("active") ?: true
        )
        if (!profile.active) throw AuthFailedException("This account has been deactivated by your admin.")

        val tenant = Tenant(
            id = tenantId,
            name = tenantDoc.getString("name").orEmpty(),
            businessType = BusinessType.fromName(tenantDoc.getString("businessType")),
            email = tenantDoc.getString("email").orEmpty(),
            phone = tenantDoc.getString("phone").orEmpty(),
            country = tenantDoc.getString("country").orEmpty(),
            city = tenantDoc.getString("city").orEmpty(),
            ownerUid = tenantDoc.getString("ownerUid").orEmpty(),
            createdAtMillis = tenantDoc.getLong("createdAtMillis") ?: 0L
        )
        val session = Session(tenant, profile, AuthMode.FIREBASE)
        dao.saveSession(session)
        return session
    }

    private fun requireFirebase() {
        if (!firebaseConfigured) {
            throw SetupRequiredException(
                "Firebase is not configured yet. Add app/google-services.json " +
                    "(see README > Firebase setup), then rebuild. " +
                    "Until then, use Create Company to explore VEXORA in local preview mode."
            )
        }
    }

    private fun friendlyAuthError(e: FirebaseAuthException): String = when (e.errorCode) {
        "ERROR_EMAIL_ALREADY_IN_USE" -> "This email is already registered. Please log in."
        "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
        "ERROR_WEAK_PASSWORD" -> "Password is too weak. Use at least 8 characters with letters and numbers."
        "ERROR_USER_NOT_FOUND", "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
            "Email or password is incorrect."
        "ERROR_USER_DISABLED" -> "This account has been disabled."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a few minutes and try again."
        "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Check your connection and try again."
        else -> e.localizedMessage ?: "Authentication failed. Please try again."
    }

    private fun Tenant.toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "businessType" to businessType.name,
        "email" to email,
        "phone" to phone,
        "country" to country,
        "city" to city,
        "ownerUid" to ownerUid,
        "createdAtMillis" to createdAtMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "plan" to "free",
        "active" to true
    )

    private fun UserProfile.toFirestoreMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "tenantId" to tenantId,
        "name" to name,
        "email" to email,
        "role" to role.name,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp()
    )
}
