package com.example.core.auth

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class BetaAccessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun observeBetaAccess(uid: String, email: String? = null): Flow<Result<BetaAccessLookupResult>> = flow {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || currentUid != uid) {
            throw IllegalStateException("Требуется авторизация для проверки бета-доступа.")
        }
        val uidPath = "beta_access/$uid"
        val uidFlow: Flow<Result<BetaAccessParsedDoc>> = db.collection("beta_access")
            .document(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot -> Result.success(snapshot.toBetaAccessParsedDoc()) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, uidPath)
                }
                emit(Result.failure(firestoreError ?: error))
            }

        val normalizedEmail = email?.trim()?.lowercase()?.takeIf { it.contains("@") }
        val inviteFlow: Flow<BetaAccessParsedDoc?> = if (normalizedEmail != null) {
            val invitePath = "beta_invites/$normalizedEmail"
            db.collection("beta_invites")
                .document(normalizedEmail)
                .snapshots(MetadataChanges.INCLUDE)
                .map<com.google.firebase.firestore.DocumentSnapshot, BetaAccessParsedDoc?> {
                    it.toBetaAccessParsedDoc()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, invitePath)
                    }
                    emit(null)
                }
        } else {
            flowOf(null)
        }

        emitAll(
            combine(uidFlow, inviteFlow) { uidRes, inviteDoc ->
                uidRes.map { uidDoc ->
                    BetaAccessLookupResult(uidDoc = uidDoc, inviteDoc = inviteDoc)
                }
            }
        )
    }

    suspend fun verifyAccessFromServer(uid: String, email: String? = null): Result<BetaAccessLookupResult> {
        val uidPath = "beta_access/$uid"
        return try {
            val currentUid = auth.currentUser?.uid
                ?: throw IllegalStateException("Пользователь не авторизован.")
            check(currentUid == uid) { "UID текущего пользователя изменился." }

            val uidDoc = db.collection("beta_access")
                .document(uid)
                .get(Source.SERVER)
                .await()
                .toBetaAccessParsedDoc()

            val normalizedEmail = email?.trim()?.lowercase()?.takeIf { it.contains("@") }
            val inviteDoc = if (!uidDoc.exists && normalizedEmail != null) {
                val invitePath = "beta_invites/$normalizedEmail"
                try {
                    db.collection("beta_invites")
                        .document(normalizedEmail)
                        .get(Source.SERVER)
                        .await()
                        .toBetaAccessParsedDoc()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, invitePath)
                    null
                }
            } else {
                null
            }

            Result.success(BetaAccessLookupResult(uidDoc = uidDoc, inviteDoc = inviteDoc))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, uidPath)
            Result.failure(e)
        }
    }
}
