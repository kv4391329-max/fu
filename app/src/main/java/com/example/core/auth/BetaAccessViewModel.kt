package com.example.core.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BetaAccessViewModel(
    private val repository: BetaAccessRepository,
    private val currentUserId: String,
    private val userEmail: String?
) : ViewModel() {

    private val _status = MutableStateFlow<BetaAccessStatus>(
        BetaAccessStatus.Checking(uid = currentUserId, email = userEmail)
    )
    val status: StateFlow<BetaAccessStatus> = _status.asStateFlow()

    @Volatile
    private var latestLookup: BetaAccessLookupResult? = null

    init {
        startRealtimeObservation()
        startPeriodicVerification()
        startExpiryWatcher()
    }

    private fun startRealtimeObservation() {
        viewModelScope.launch {
            repository.observeBetaAccess(currentUserId, userEmail).collect { result ->
                result.onSuccess { lookup ->
                    latestLookup = lookup
                    applyEvaluatedLookup(lookup)
                }.onFailure { err ->
                    val root = generateSequence(err) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull() ?: err
                    Log.w(TAG, "Realtime beta access listener error", root)
                    val current = _status.value
                    val isPermissionDenied = (root as? FirebaseFirestoreException)?.code ==
                        FirebaseFirestoreException.Code.PERMISSION_DENIED
                    if (isPermissionDenied) {
                        _status.value = BetaAccessStatus.Blocked(
                            uid = currentUserId,
                            email = userEmail,
                            reason = "Нет разрешения на чтение статуса доступа."
                        )
                    } else if (current !is BetaAccessStatus.Granted) {
                        _status.value = BetaAccessStatus.Error(
                            uid = currentUserId,
                            email = userEmail,
                            message = root.localizedMessage ?: "Не удалось проверить доступ к бета-версии."
                        )
                    }
                }
            }
        }
    }

    private fun startPeriodicVerification() {
        viewModelScope.launch {
            // Immediate server check on startup, then every 60s during active app usage
            recheckFromServer(showLoading = false)
            while (isActive) {
                delay(SERVER_RECHECK_INTERVAL_MS)
                recheckFromServer(showLoading = false)
            }
        }
    }

    private fun startExpiryWatcher() {
        viewModelScope.launch {
            while (isActive) {
                delay(EXPIRY_TICK_MS)
                val lookup = latestLookup
                if (lookup != null) {
                    applyEvaluatedLookup(lookup)
                } else {
                    val current = _status.value
                    if (current is BetaAccessStatus.Granted &&
                        System.currentTimeMillis() >= current.expiresAtMillis
                    ) {
                        _status.value = BetaAccessStatus.Expired(
                            uid = currentUserId,
                            email = userEmail,
                            expiredAtMillis = current.expiresAtMillis
                        )
                    }
                }
            }
        }
    }

    fun recheckNow(showLoading: Boolean = true) {
        viewModelScope.launch {
            recheckFromServer(showLoading = showLoading)
        }
    }

    private suspend fun recheckFromServer(showLoading: Boolean) {
        if (showLoading && _status.value !is BetaAccessStatus.Granted) {
            _status.value = BetaAccessStatus.Checking(uid = currentUserId, email = userEmail)
        }
        val result = repository.verifyAccessFromServer(currentUserId, userEmail)
        result.onSuccess { lookup ->
            latestLookup = lookup
            applyEvaluatedLookup(lookup)
        }.onFailure { err ->
            if (err is CancellationException) throw err
            val firestoreErr = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                _status.value = BetaAccessStatus.Blocked(
                    uid = currentUserId,
                    email = userEmail,
                    reason = "Доступ отклонён сервером."
                )
            } else if (_status.value !is BetaAccessStatus.Granted) {
                val lookup = latestLookup
                if (lookup != null && !lookup.uidDoc.isFromCache) {
                    applyEvaluatedLookup(lookup)
                } else {
                    _status.value = BetaAccessStatus.Error(
                        uid = currentUserId,
                        email = userEmail,
                        message = err.localizedMessage ?: "Проверьте подключение к интернету."
                    )
                }
            }
        }
    }

    private fun applyEvaluatedLookup(lookup: BetaAccessLookupResult) {
        val next = evaluateBetaAccess(
            authUid = currentUserId,
            email = userEmail,
            parsed = lookup.uidDoc,
            nowMillis = System.currentTimeMillis(),
            inviteParsed = lookup.inviteDoc
        )
        _status.value = next
    }

    private companion object {
        const val TAG = "BetaAccessVM"
        const val SERVER_RECHECK_INTERVAL_MS = 60_000L
        const val EXPIRY_TICK_MS = 10_000L
    }
}
