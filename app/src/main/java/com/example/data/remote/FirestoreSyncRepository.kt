package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.CustomUnitModel
import com.example.data.SavedMeasurementModel
import com.example.data.UserMapModel
import com.example.data.UserPreferencesModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val context: Context,
) {
    private val appContext = context.applicationContext

    private val db: FirebaseFirestore
        get() {
            check(FirebaseApp.getApps(appContext).isNotEmpty()) {
                "Firebase is not configured yet."
            }
            return FirebaseFirestore.getInstance(
                appContext.getString(R.string.firestore_database_id)
            )
        }

    private val auth: FirebaseAuth
        get() {
            check(FirebaseApp.getApps(appContext).isNotEmpty()) {
                "Firebase is not configured yet."
            }
            return Firebase.auth
        }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "doc" }

    fun observeMeasurements(userId: String): Flow<List<SavedMeasurementModel>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Authenticated user mismatch" }
        val path = "users/$uid/measurements"
        emitAll(
            db.collection("users").document(uid).collection("measurements")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreMeasurementDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomUnits(userId: String): Flow<List<CustomUnitModel>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Authenticated user mismatch" }
        val path = "users/$uid/custom_units"
        emitAll(
            db.collection("users").document(uid).collection("custom_units")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreCustomUnitDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserMaps(userId: String): Flow<List<FirestoreUserMapDoc>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Authenticated user mismatch" }
        val path = "users/$uid/user_maps"
        emitAll(
            db.collection("users").document(uid).collection("user_maps")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreUserMapDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(userId: String): Flow<UserPreferencesModel?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Authenticated user mismatch" }
        val path = "users/$uid/preferences/settings"
        emitAll(
            db.collection("users").document(uid).collection("preferences").document("settings")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            FirestorePreferencesDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toDomain()
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertMeasurement(model: SavedMeasurementModel): Result<Unit> {
        val docId = sanitizeDocId(model.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/measurements/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("measurements").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(FirestoreMeasurementDoc.toUpdateMap(model)).await()
            } else {
                docRef.set(FirestoreMeasurementDoc.toCreateMap(uid, model)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeasurement(measurementId: String): Result<Unit> {
        val docId = sanitizeDocId(measurementId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/measurements/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("measurements").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCustomUnit(unit: CustomUnitModel): Result<Unit> {
        val docId = sanitizeDocId(unit.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/custom_units/$docId"
        return try {
            val uid = requireUserId()
            require(unit.name.isNotBlank() && unit.symbol.isNotBlank() && unit.sqMetersFactor > 0.0)
            val docRef = db.collection("users").document(uid)
                .collection("custom_units").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(FirestoreCustomUnitDoc.toCreateMap(uid, unit)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomUnit(unitId: String): Result<Unit> {
        val docId = sanitizeDocId(unitId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/custom_units/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("custom_units").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertUserMap(map: UserMapModel, base64: String?): Result<Unit> {
        val docId = sanitizeDocId(map.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/user_maps/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("user_maps").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(FirestoreUserMapDoc.toUpdateMap(map, base64)).await()
            } else {
                docRef.set(FirestoreUserMapDoc.toCreateMap(uid, map, base64)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserMap(mapId: String): Result<Unit> {
        val docId = sanitizeDocId(mapId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/user_maps/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("user_maps").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(prefs: UserPreferencesModel): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/preferences/settings"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("preferences").document("settings")
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(FirestorePreferencesDoc.toUpdateMap(prefs)).await()
            } else {
                docRef.set(FirestorePreferencesDoc.toCreateMap(uid, prefs)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
