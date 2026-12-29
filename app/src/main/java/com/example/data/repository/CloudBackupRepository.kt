package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

@Keep
@IgnoreExtraProperties
data class CloudBackupItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val category: String = "OTHER",
    val sizeBytes: Long = 0L,
    val localPath: String = "",
    val mimeType: String = "application/octet-stream",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface BackupUiState {
    data object SignedOut : BackupUiState
    data object Loading : BackupUiState
    data class Ready(val items: List<CloudBackupItem>) : BackupUiState
    data class Error(val message: String) : BackupUiState
}

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

class CloudBackupRepository(private val context: Context) {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val credentialManager: CredentialManager = CredentialManager.create(context)

    private val db: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    val currentUser: FirebaseUser? get() = auth.currentUser

    fun observeAuthUser(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUser> {
        return try {
            val webClientId = context.getString(R.string.default_web_client_id)
            val option = GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCred.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user ?: error("Gagal memperoleh akun Google")
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Tipe kredensial tidak didukung"))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Login dibatalkan"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FirestoreError", "Google Sign-In failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(): Result<Unit> {
        return try {
            withContext(NonCancellable) {
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
                auth.signOut()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeBackups(uid: String): Flow<BackupUiState> {
        val path = "users/$uid/backups"
        return callbackFlow {
            val reg = db.collection("users").document(uid).collection("backups")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        trySend(BackupUiState.Error(error.localizedMessage ?: "Gagal memuat cadangan"))
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                        doc.toObject(
                            CloudBackupItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    trySend(BackupUiState.Ready(list))
                }
            awaitClose { reg.remove() }
        }.catch { error ->
            if (error is CancellationException) throw error
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            handleFirestoreError(fsError ?: error, OperationType.LIST, path)
            emit(BackupUiState.Error(fsError?.localizedMessage ?: "Gagal memuat cadangan"))
        }
    }

    suspend fun recordBackup(entry: FileEntry, category: FileCategory? = null): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Silakan masuk dengan Google terlebih dahulu"))
        val path = "users/$uid/backups"
        val mappedCategory = when (category) {
            FileCategory.IMAGES -> "IMAGE"
            FileCategory.VIDEOS -> "VIDEO"
            FileCategory.AUDIO -> "AUDIO"
            FileCategory.DOCUMENTS -> "DOCUMENT"
            FileCategory.ARCHIVES -> "ARCHIVE"
            FileCategory.APPS -> "APP"
            null -> when {
                entry.isImage -> "IMAGE"
                entry.isVideo -> "VIDEO"
                entry.isAudio -> "AUDIO"
                entry.isArchive -> "ARCHIVE"
                entry.isApk -> "APP"
                entry.mimeType.startsWith("text/") || entry.extension in FileCategory.DOCUMENTS.extensions -> "DOCUMENT"
                else -> "OTHER"
            }
        }
        val cleanName = entry.name.trim().take(255).ifEmpty { "file" }
        val cleanPath = entry.path.trim().take(1024).ifEmpty { "/" }
        val cleanMime = entry.mimeType.trim().take(128).ifEmpty { "application/octet-stream" }
        val cleanSize = entry.sizeBytes.coerceIn(0L, 1099511627776L)

        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "fileName" to cleanName,
            "category" to mappedCategory,
            "sizeBytes" to cleanSize,
            "localPath" to cleanPath,
            "mimeType" to cleanMime,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection("users").document(uid).collection("backups")
                .add(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordBackupsBatch(
        items: List<Pair<FileEntry, FileCategory?>>,
        existingPaths: Set<String>
    ): Result<Int> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Silakan masuk dengan Google terlebih dahulu"))
        if (items.isEmpty()) return Result.success(0)

        val uniquePending = items
            .distinctBy { it.first.path.trim() }
            .filter { (entry, _) -> entry.path.trim() !in existingPaths }
        if (uniquePending.isEmpty()) return Result.success(0)

        val path = "users/$uid/backups"
        val collectionRef = db.collection("users").document(uid).collection("backups")
        return try {
            var written = 0
            for (chunk in uniquePending.chunked(400)) {
                val batch = db.batch()
                for ((entry, category) in chunk) {
                    val mappedCategory = when (category) {
                        FileCategory.IMAGES -> "IMAGE"
                        FileCategory.VIDEOS -> "VIDEO"
                        FileCategory.AUDIO -> "AUDIO"
                        FileCategory.DOCUMENTS -> "DOCUMENT"
                        FileCategory.ARCHIVES -> "ARCHIVE"
                        FileCategory.APPS -> "APP"
                        null -> when {
                            entry.isImage -> "IMAGE"
                            entry.isVideo -> "VIDEO"
                            entry.isAudio -> "AUDIO"
                            entry.isArchive -> "ARCHIVE"
                            entry.isApk -> "APP"
                            entry.mimeType.startsWith("text/") || entry.extension in FileCategory.DOCUMENTS.extensions -> "DOCUMENT"
                            else -> "OTHER"
                        }
                    }
                    val docRef = collectionRef.document()
                    val payload = hashMapOf<String, Any>(
                        "userId" to uid,
                        "fileName" to entry.name.trim().take(255).ifEmpty { "file" },
                        "category" to mappedCategory,
                        "sizeBytes" to entry.sizeBytes.coerceIn(0L, 1099511627776L),
                        "localPath" to entry.path.trim().take(1024).ifEmpty { "/" },
                        "mimeType" to entry.mimeType.trim().take(128).ifEmpty { "application/octet-stream" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(docRef, payload)
                }
                batch.commit().await()
                written += chunk.size
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBackup(backupId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Silakan masuk dengan Google terlebih dahulu"))
        val path = "users/$uid/backups/$backupId"
        return try {
            db.collection("users").document(uid).collection("backups")
                .document(backupId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun handleFirestoreError(error: Throwable, operation: OperationType, path: String) {
        val user = auth.currentUser
        Log.e(
            "FirestoreError",
            "op=${operation.name} path=$path uid=${user?.uid ?: "none"} message=${error.message}",
            error
        )
    }
}
