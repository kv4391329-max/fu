package com.example.core.auth

import androidx.compose.runtime.Immutable
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant

@Immutable
data class BetaTesterEntry(
    val email: String,
    val passSha256: String,
    val active: Boolean,
    val expiresAtMillis: Long?,
    val reason: String? = null
)

@Immutable
data class BetaManifestSnapshot(
    val testers: Map<String, BetaTesterEntry>,
    val revokedEmails: Set<String> = emptySet(),
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class BetaLocalSession(
    val email: String,
    val passSha256: String,
    val manifestUrl: String,
    val expiresAtMillis: Long,
    val lastVerifiedAtMillis: Long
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

fun normalizeBetaId(raw: String?): String = raw?.trim()?.lowercase().orEmpty()

fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { b -> "%02x".format(b) }
}

fun constantTimeHexEquals(a: String, b: String): Boolean {
    val left = a.trim().lowercase().toByteArray(Charsets.UTF_8)
    val right = b.trim().lowercase().toByteArray(Charsets.UTF_8)
    if (left.isEmpty() || right.isEmpty()) return false
    return MessageDigest.isEqual(left, right)
}

fun parseExpiresAtMillis(raw: Any?): Long? {
    return when (raw) {
        is Number -> {
            val v = raw.toLong()
            if (v <= 0L) null else if (v < 10_000_000_000L) v * 1000L else v
        }
        is String -> {
            val s = raw.trim()
            if (s.isEmpty()) return null
            s.toLongOrNull()?.let { n ->
                return if (n <= 0L) null else if (n < 10_000_000_000L) n * 1000L else n
            }
            runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
        }
        else -> null
    }
}

fun parseBetaManifestJson(jsonText: String, fetchedAtMillis: Long = System.currentTimeMillis()): BetaManifestSnapshot {
    val root = JSONObject(jsonText)
    val testersObj = root.optJSONObject("testers") ?: JSONObject()
    val parsedTesters = LinkedHashMap<String, BetaTesterEntry>()

    val keys = testersObj.keys()
    while (keys.hasNext()) {
        val rawKey = keys.next()
        val normalizedKey = normalizeBetaId(rawKey)
        if (normalizedKey.isEmpty()) continue
        val obj = testersObj.optJSONObject(rawKey) ?: continue
        val passHash = obj.optString("passSha256", "").trim().lowercase()
        val active = obj.optBoolean("active", false)
        val expiresRaw: Any? = if (obj.isNull("expiresAt")) null else obj.opt("expiresAt")
        val expiresAtMillis = parseExpiresAtMillis(expiresRaw)
        val reason = obj.optString("reason", "")
            .ifBlank { obj.optString("note", "") }
            .trim()
            .takeIf { it.isNotEmpty() }

        parsedTesters[normalizedKey] = BetaTesterEntry(
            email = normalizedKey,
            passSha256 = passHash,
            active = active,
            expiresAtMillis = expiresAtMillis,
            reason = reason
        )
    }

    val revokedSet = HashSet<String>()
    val revokedArr = root.optJSONArray("revokedEmails") ?: root.optJSONArray("revoked")
    if (revokedArr != null) {
        for (i in 0 until revokedArr.length()) {
            val item = normalizeBetaId(revokedArr.optString(i))
            if (item.isNotEmpty()) revokedSet += item
        }
    }

    return BetaManifestSnapshot(
        testers = parsedTesters,
        revokedEmails = revokedSet,
        fetchedAtMillis = fetchedAtMillis
    )
}

fun evaluateRemoteTesterAccess(
    email: String,
    passSha256: String,
    manifest: BetaManifestSnapshot,
    nowMillis: Long = System.currentTimeMillis()
): BetaAccessStatus {
    val normalizedEmail = normalizeBetaId(email)
    if (normalizedEmail.isEmpty()) return BetaAccessStatus.Unauthenticated

    if (normalizedEmail in manifest.revokedEmails) {
        return BetaAccessStatus.Blocked(
            uid = normalizedEmail,
            email = normalizedEmail,
            reason = "Доступ для этого аккаунта отозван администратором."
        )
    }

    val entry = manifest.testers[normalizedEmail]
        ?: return BetaAccessStatus.NoAccess(uid = normalizedEmail, email = normalizedEmail)

    if (entry.passSha256.isBlank() || !constantTimeHexEquals(passSha256, entry.passSha256)) {
        return BetaAccessStatus.Blocked(
            uid = normalizedEmail,
            email = normalizedEmail,
            reason = "Неверный пароль или ключ доступа."
        )
    }

    if (!entry.active) {
        return BetaAccessStatus.Blocked(
            uid = normalizedEmail,
            email = normalizedEmail,
            reason = entry.reason ?: "Доступ отключён администратором (active = false)."
        )
    }

    val expiresAt = entry.expiresAtMillis
    if (expiresAt == null || nowMillis >= expiresAt) {
        return BetaAccessStatus.Expired(
            uid = normalizedEmail,
            email = normalizedEmail,
            expiredAtMillis = expiresAt
        )
    }

    return BetaAccessStatus.Granted(
        uid = normalizedEmail,
        email = normalizedEmail,
        expiresAtMillis = expiresAt,
        lastVerifiedAtMillis = nowMillis
    )
}
