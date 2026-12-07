package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DjProject
import com.example.model.SavedCrate
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudDjRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing cloud storage.")
        }
        return uid
    }

    suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "DJ User" }.take(80)
            val safeEmail = email?.trim()?.takeIf { it.isNotBlank() }?.take(160)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) {
                    createPayload["email"] = safeEmail
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) {
                    updatePayload["email"] = safeEmail
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<DjProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DjProject::class.java,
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

    suspend fun saveProject(project: DjProject): Result<String> {
        var docPath = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val cleanName = project.name.trim().ifBlank { "Untitled Mix" }.take(80)
            val collectionRef = db.collection("users").document(uid).collection("projects")
            val docRef = if (project.id.isNotBlank()) {
                collectionRef.document(project.id)
            } else {
                collectionRef.document()
            }
            docPath = docRef.path

            val cleanNotes = project.notes?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            if (project.id.isBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to cleanName,
                    "deckATitle" to project.deckATitle.take(160),
                    "deckAArtist" to project.deckAArtist.take(120),
                    "deckABpm" to project.deckABpm.coerceIn(0.0, 300.0),
                    "deckAKey" to project.deckAKey.take(24),
                    "deckAVolume" to project.deckAVolume.coerceIn(0.0, 1.5),
                    "deckAPitch" to project.deckAPitch.coerceIn(-50.0, 50.0),
                    "deckAElapsed" to project.deckAElapsed.coerceIn(0.0, 36000.0),
                    "deckBTitle" to project.deckBTitle.take(160),
                    "deckBArtist" to project.deckBArtist.take(120),
                    "deckBBpm" to project.deckBBpm.coerceIn(0.0, 300.0),
                    "deckBKey" to project.deckBKey.take(24),
                    "deckBVolume" to project.deckBVolume.coerceIn(0.0, 1.5),
                    "deckBPitch" to project.deckBPitch.coerceIn(-50.0, 50.0),
                    "deckBElapsed" to project.deckBElapsed.coerceIn(0.0, 36000.0),
                    "crossfader" to project.crossfader.coerceIn(0.0, 1.0),
                    "masterVolume" to project.masterVolume.coerceIn(0.0, 1.5),
                    "selectedFx" to project.selectedFx.ifBlank { "ECHO" }.take(32),
                    "setTimerSeconds" to project.setTimerSeconds.coerceIn(0L, 864000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes != null) {
                    payload["notes"] = cleanNotes
                }
                docRef.set(payload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "deckATitle" to project.deckATitle.take(160),
                    "deckAArtist" to project.deckAArtist.take(120),
                    "deckABpm" to project.deckABpm.coerceIn(0.0, 300.0),
                    "deckAKey" to project.deckAKey.take(24),
                    "deckAVolume" to project.deckAVolume.coerceIn(0.0, 1.5),
                    "deckAPitch" to project.deckAPitch.coerceIn(-50.0, 50.0),
                    "deckAElapsed" to project.deckAElapsed.coerceIn(0.0, 36000.0),
                    "deckBTitle" to project.deckBTitle.take(160),
                    "deckBArtist" to project.deckBArtist.take(120),
                    "deckBBpm" to project.deckBBpm.coerceIn(0.0, 300.0),
                    "deckBKey" to project.deckBKey.take(24),
                    "deckBVolume" to project.deckBVolume.coerceIn(0.0, 1.5),
                    "deckBPitch" to project.deckBPitch.coerceIn(-50.0, 50.0),
                    "deckBElapsed" to project.deckBElapsed.coerceIn(0.0, 36000.0),
                    "crossfader" to project.crossfader.coerceIn(0.0, 1.0),
                    "masterVolume" to project.masterVolume.coerceIn(0.0, 1.5),
                    "selectedFx" to project.selectedFx.ifBlank { "ECHO" }.take(32),
                    "setTimerSeconds" to project.setTimerSeconds.coerceIn(0L, 864000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes != null) {
                    updatePayload["notes"] = cleanNotes
                }
                docRef.update(updatePayload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameProject(projectId: String, newName: String): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID cannot be blank." }
            val cleanName = newName.trim().ifBlank { "Untitled Mix" }.take(80)
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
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

    fun observeCrates(userId: String): Flow<List<SavedCrate>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/crates"
        emitAll(
            db.collection("users").document(uid).collection("crates")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedCrate::class.java,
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

    suspend fun saveCrate(name: String, trackTitles: List<String>): Result<String> {
        var docPath = "users/unauthenticated/crates"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().ifBlank { "My DJ Crate" }.take(80)
            val safeList = trackTitles.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(100)
            val docRef = db.collection("users").document(uid).collection("crates").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "trackTitles" to safeList,
                "trackCount" to safeList.size.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCrate(crateId: String): Result<Unit> {
        var docPath = "users/unauthenticated/crates/$crateId"
        return try {
            val uid = requireUserId()
            require(crateId.isNotBlank()) { "Crate ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("crates").document(crateId)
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
}
