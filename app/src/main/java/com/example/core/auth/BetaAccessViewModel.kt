package com.example.core.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BetaAccessViewModel(
    private val repository: BetaAccessRepository
) : ViewModel() {

    private val _status = MutableStateFlow<BetaAccessStatus>(
        BetaAccessStatus.Checking(uid = "", email = null)
    )
    val status: StateFlow<BetaAccessStatus> = _status.asStateFlow()

    val isManifestUrlLocked: Boolean = repository.isManifestUrlLocked()

    val savedManifestUrl: StateFlow<String> = repository.savedManifestUrlFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = repository.defaultManifestUrl()
        )

    @Volatile
    private var activeSession: BetaLocalSession? = null

    init {
        restoreAndStartChecks()
        startPeriodicVerification()
        startExpiryWatcher()
    }

    private fun restoreAndStartChecks() {
        viewModelScope.launch {
            val session = repository.getVerifiedSessionOnce()
            if (session == null) {
                activeSession = null
                _status.value = BetaAccessStatus.Unauthenticated
                return@launch
            }

            val now = System.currentTimeMillis()
            if (now >= session.expiresAtMillis) {
                repository.clearSession()
                activeSession = null
                _status.value = BetaAccessStatus.Expired(
                    uid = session.email,
                    email = session.email,
                    expiredAtMillis = session.expiresAtMillis
                )
                return@launch
            }

            activeSession = session
            _status.value = BetaAccessStatus.Checking(uid = session.email, email = session.email)
            recheckFromServer(showLoading = true, allowOfflineGrace = false)
        }
    }

    private fun startPeriodicVerification() {
        viewModelScope.launch {
            while (isActive) {
                delay(SERVER_RECHECK_INTERVAL_MS)
                if (activeSession != null) {
                    recheckFromServer(showLoading = false, allowOfflineGrace = true)
                }
            }
        }
    }

    private fun startExpiryWatcher() {
        viewModelScope.launch {
            while (isActive) {
                delay(EXPIRY_TICK_MS)
                val current = _status.value
                if (current is BetaAccessStatus.Granted &&
                    System.currentTimeMillis() >= current.expiresAtMillis
                ) {
                    activeSession = null
                    repository.clearSession()
                    _status.value = BetaAccessStatus.Expired(
                        uid = current.uid,
                        email = current.email,
                        expiredAtMillis = current.expiresAtMillis
                    )
                }
            }
        }
    }

    fun signIn(
        email: String,
        password: String,
        customManifestUrl: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanedUrl = if (isManifestUrlLocked) "" else customManifestUrl.trim()
            if (!isManifestUrlLocked && cleanedUrl.isNotEmpty()) {
                repository.saveManifestUrl(cleanedUrl)
            }
            val result = repository.signInWithCredentials(email, password, cleanedUrl)
            result.onSuccess { evaluated ->
                when (evaluated) {
                    is BetaAccessStatus.Granted -> {
                        activeSession = repository.getVerifiedSessionOnce()
                        _status.value = evaluated
                    }
                    is BetaAccessStatus.Blocked,
                    is BetaAccessStatus.Expired,
                    is BetaAccessStatus.NoAccess -> {
                        activeSession = null
                        _status.value = evaluated
                    }
                    else -> {
                        onError("Доступ не подтверждён.")
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.localizedMessage ?: "Не удалось проверить доступ.")
            }
        }
    }

    fun recheckNow(showLoading: Boolean = true) {
        viewModelScope.launch {
            recheckFromServer(showLoading = showLoading, allowOfflineGrace = !showLoading)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            activeSession = null
            repository.clearSession()
            _status.value = BetaAccessStatus.Unauthenticated
        }
    }

    private suspend fun recheckFromServer(
        showLoading: Boolean,
        allowOfflineGrace: Boolean
    ) {
        val session = activeSession ?: repository.getVerifiedSessionOnce()
        if (session == null) {
            if (_status.value !is BetaAccessStatus.Blocked &&
                _status.value !is BetaAccessStatus.Expired &&
                _status.value !is BetaAccessStatus.NoAccess
            ) {
                _status.value = BetaAccessStatus.Unauthenticated
            }
            return
        }

        if (showLoading && _status.value !is BetaAccessStatus.Granted) {
            _status.value = BetaAccessStatus.Checking(uid = session.email, email = session.email)
        }

        val result = repository.verifySessionFromServer(session)
        result.onSuccess { evaluated ->
            if (evaluated is BetaAccessStatus.Granted) {
                activeSession = repository.getVerifiedSessionOnce()
                _status.value = evaluated
            } else {
                activeSession = null
                _status.value = evaluated
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
            val now = System.currentTimeMillis()
            val offlineGraceOk = allowOfflineGrace &&
                session.lastVerifiedAtMillis > 0L &&
                now < session.expiresAtMillis &&
                (now - session.lastVerifiedAtMillis) <= MAX_OFFLINE_GRACE_MS

            if (offlineGraceOk) {
                _status.value = BetaAccessStatus.Granted(
                    uid = session.email,
                    email = session.email,
                    expiresAtMillis = session.expiresAtMillis,
                    lastVerifiedAtMillis = session.lastVerifiedAtMillis
                )
            } else {
                _status.value = BetaAccessStatus.Error(
                    uid = session.email,
                    email = session.email,
                    message = err.localizedMessage ?: "Требуется подключение к интернету для подтверждения доступа."
                )
            }
        }
    }

    private companion object {
        const val SERVER_RECHECK_INTERVAL_MS = 30_000L
        const val EXPIRY_TICK_MS = 10_000L
        const val MAX_OFFLINE_GRACE_MS = 2 * 60 * 1000L
    }
}
