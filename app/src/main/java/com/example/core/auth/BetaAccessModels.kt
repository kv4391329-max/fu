package com.example.core.auth

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class BetaAccessRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val active: Boolean = false,
    val expiresAt: Timestamp? = null,
    val email: String? = null,
    val note: String? = null,
    val reason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
data class BetaAccessParsedDoc(
    val docId: String,
    val exists: Boolean,
    val docUid: String? = null,
    val docEmail: String? = null,
    val active: Boolean? = null,
    val expiresAtMillis: Long? = null,
    val reason: String? = null,
    val isFromCache: Boolean = false
)

@Immutable
data class BetaAccessLookupResult(
    val uidDoc: BetaAccessParsedDoc,
    val inviteDoc: BetaAccessParsedDoc? = null
)

sealed interface BetaAccessStatus {
    data object Unauthenticated : BetaAccessStatus
    data class Checking(val uid: String, val email: String?) : BetaAccessStatus
    data class Granted(
        val uid: String,
        val email: String?,
        val expiresAtMillis: Long,
        val lastVerifiedAtMillis: Long
    ) : BetaAccessStatus
    data class NoAccess(val uid: String, val email: String?) : BetaAccessStatus
    data class Blocked(val uid: String, val email: String?, val reason: String?) : BetaAccessStatus
    data class Expired(val uid: String, val email: String?, val expiredAtMillis: Long?) : BetaAccessStatus
    data class Error(val uid: String, val email: String?, val message: String) : BetaAccessStatus
}

fun DocumentSnapshot.toBetaAccessParsedDoc(): BetaAccessParsedDoc {
    if (!exists()) {
        return BetaAccessParsedDoc(
            docId = id,
            exists = false,
            isFromCache = metadata.isFromCache
        )
    }

    val rawUid = getString("uid")?.trim()?.takeIf { it.isNotEmpty() }
    val rawEmail = getString("email")?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val rawActive = getBoolean("active")
    val rawExpires = get("expiresAt")
    val expiresAtMillis = when (rawExpires) {
        is Timestamp -> rawExpires.toDate().time
        is Number -> {
            val v = rawExpires.toLong()
            if (v in 1L until 10_000_000_000L) v * 1000L else v
        }
        else -> null
    }
    val rawReason = (getString("reason") ?: getString("note"))?.trim()?.takeIf { it.isNotEmpty() }

    return BetaAccessParsedDoc(
        docId = id,
        exists = true,
        docUid = rawUid,
        docEmail = rawEmail,
        active = rawActive,
        expiresAtMillis = expiresAtMillis,
        reason = rawReason,
        isFromCache = metadata.isFromCache
    )
}

fun evaluateBetaAccess(
    authUid: String,
    email: String?,
    parsed: BetaAccessParsedDoc,
    nowMillis: Long = System.currentTimeMillis(),
    inviteParsed: BetaAccessParsedDoc? = null
): BetaAccessStatus {
    if (authUid.isBlank()) return BetaAccessStatus.Unauthenticated
    if (parsed.exists) {
        if (parsed.docId != authUid) {
            return BetaAccessStatus.Blocked(
                uid = authUid,
                email = email,
                reason = "Идентификатор разрешения не совпадает с UID аккаунта."
            )
        }
        if (!parsed.docUid.isNullOrBlank() && parsed.docUid != authUid) {
            return BetaAccessStatus.Blocked(
                uid = authUid,
                email = email,
                reason = "Поле UID разрешения не совпадает с вашим аккаунтом."
            )
        }
        if (parsed.active != true) {
            return BetaAccessStatus.Blocked(
                uid = authUid,
                email = email,
                reason = parsed.reason
            )
        }
        val expiresAt = parsed.expiresAtMillis
        if (expiresAt == null || nowMillis >= expiresAt) {
            return BetaAccessStatus.Expired(
                uid = authUid,
                email = email,
                expiredAtMillis = expiresAt
            )
        }
        return BetaAccessStatus.Granted(
            uid = authUid,
            email = email,
            expiresAtMillis = expiresAt,
            lastVerifiedAtMillis = nowMillis
        )
    }

    if (inviteParsed != null && inviteParsed.exists) {
        val normalizedEmail = email?.trim()?.lowercase()?.takeIf { it.contains("@") }
        if (normalizedEmail == null || inviteParsed.docId != normalizedEmail) {
            return BetaAccessStatus.Blocked(
                uid = authUid,
                email = email,
                reason = "Приглашение не совпадает с почтой текущего аккаунта."
            )
        }
        if (!inviteParsed.docEmail.isNullOrBlank() && inviteParsed.docEmail != normalizedEmail) {
            return BetaAccessStatus.Blocked(
                uid = authUid,
                email = email,
                reason = "Email в приглашении не совпадает с вашим аккаунтом."
            )
        }
        if (inviteParsed.active != true) {
            return BetaAccessStatus.Blocked(
                uid = authUid,
                email = email,
                reason = inviteParsed.reason
            )
        }
        val expiresAt = inviteParsed.expiresAtMillis
        if (expiresAt == null || nowMillis >= expiresAt) {
            return BetaAccessStatus.Expired(
                uid = authUid,
                email = email,
                expiredAtMillis = expiresAt
            )
        }
        return BetaAccessStatus.Granted(
            uid = authUid,
            email = email,
            expiresAtMillis = expiresAt,
            lastVerifiedAtMillis = nowMillis
        )
    }

    return BetaAccessStatus.NoAccess(uid = authUid, email = email)
}
