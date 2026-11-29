package com.example.core.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

private val Context.betaAccessDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "beta_access_session"
)

class BetaAccessRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.betaAccessDataStore

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun defaultManifestUrl(): String = BuildConfig.BETA_MANIFEST_URL.trim()

    fun isManifestUrlLocked(): Boolean = defaultManifestUrl().isNotEmpty()

    val savedManifestUrlFlow: Flow<String> = dataStore.data.map { prefs ->
        defaultManifestUrl().ifEmpty {
            prefs[KEY_MANIFEST_URL]?.trim().orEmpty()
        }
    }

    fun observeVerifiedSession(): Flow<BetaLocalSession?> = dataStore.data.map { prefs ->
        decodeAndVerifySession(prefs)
    }

    suspend fun getVerifiedSessionOnce(): BetaLocalSession? {
        return decodeAndVerifySession(dataStore.data.first())
    }

    suspend fun getEffectiveManifestUrl(): String {
        val locked = defaultManifestUrl()
        if (locked.isNotEmpty()) return locked
        val prefs = dataStore.data.first()
        return prefs[KEY_MANIFEST_URL]?.trim().orEmpty()
    }

    suspend fun saveManifestUrl(url: String) {
        val cleaned = url.trim()
        dataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(KEY_MANIFEST_URL)
            } else {
                prefs[KEY_MANIFEST_URL] = cleaned
            }
        }
    }

    suspend fun signInWithCredentials(
        email: String,
        password: String,
        customManifestUrl: String?
    ): Result<BetaAccessStatus> {
        val normalizedEmail = normalizeBetaId(email)
        if (normalizedEmail.isEmpty()) {
            return Result.failure(IllegalArgumentException("Введите Email или ID тестировщика."))
        }
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Введите пароль доступа."))
        }

        val lockedUrl = defaultManifestUrl()
        val effectiveUrl = lockedUrl.ifEmpty {
            customManifestUrl?.trim()?.takeIf { it.isNotEmpty() } ?: getEffectiveManifestUrl()
        }

        if (!isValidManifestUrl(effectiveUrl)) {
            return Result.failure(
                IllegalArgumentException(
                    "Не задан корректный HTTPS URL файла beta-access.json. Откройте «Источник списка доступа» и вставьте Raw-ссылку."
                )
            )
        }

        val passHash = sha256Hex(password)
        val manifestResult = fetchManifest(effectiveUrl)
        val manifest = manifestResult.getOrElse { err ->
            return Result.failure(err)
        }

        val now = System.currentTimeMillis()
        val evaluated = evaluateRemoteTesterAccess(
            email = normalizedEmail,
            passSha256 = passHash,
            manifest = manifest,
            nowMillis = now
        )

        if (evaluated is BetaAccessStatus.Granted) {
            saveSealedSession(
                BetaLocalSession(
                    email = normalizedEmail,
                    passSha256 = passHash,
                    manifestUrl = effectiveUrl,
                    expiresAtMillis = evaluated.expiresAtMillis,
                    lastVerifiedAtMillis = now
                )
            )
        } else {
            clearSession()
        }

        return Result.success(evaluated)
    }

    suspend fun verifySessionFromServer(session: BetaLocalSession): Result<BetaAccessStatus> {
        val lockedUrl = defaultManifestUrl()
        val url = lockedUrl.ifEmpty {
            session.manifestUrl.trim().ifEmpty { getEffectiveManifestUrl() }
        }
        if (!isValidManifestUrl(url)) {
            return Result.failure(IllegalStateException("URL списка доступа не настроен."))
        }
        val manifestResult = fetchManifest(url)
        val manifest = manifestResult.getOrElse { err ->
            return Result.failure(err)
        }

        val now = System.currentTimeMillis()
        val evaluated = evaluateRemoteTesterAccess(
            email = session.email,
            passSha256 = session.passSha256,
            manifest = manifest,
            nowMillis = now
        )

        if (evaluated is BetaAccessStatus.Granted) {
            saveSealedSession(
                session.copy(
                    manifestUrl = url,
                    expiresAtMillis = evaluated.expiresAtMillis,
                    lastVerifiedAtMillis = now
                )
            )
        } else {
            clearSession()
        }
        return Result.success(evaluated)
    }

    suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_EMAIL)
            prefs.remove(KEY_PASS_HASH)
            prefs.remove(KEY_EXPIRES_AT)
            prefs.remove(KEY_LAST_VERIFIED)
            prefs.remove(KEY_SEAL)
        }
    }

    private suspend fun saveSealedSession(session: BetaLocalSession) {
        val seal = computeSessionSeal(session)
        dataStore.edit { prefs ->
            prefs[KEY_EMAIL] = session.email
            prefs[KEY_PASS_HASH] = session.passSha256
            prefs[KEY_MANIFEST_URL] = session.manifestUrl
            prefs[KEY_EXPIRES_AT] = session.expiresAtMillis
            prefs[KEY_LAST_VERIFIED] = session.lastVerifiedAtMillis
            prefs[KEY_SEAL] = seal
        }
    }

    private fun decodeAndVerifySession(prefs: Preferences): BetaLocalSession? {
        val email = prefs[KEY_EMAIL]?.trim()?.lowercase().orEmpty()
        val passHash = prefs[KEY_PASS_HASH]?.trim()?.lowercase().orEmpty()
        val manifestUrl = prefs[KEY_MANIFEST_URL]?.trim().orEmpty()
        val expiresAt = prefs[KEY_EXPIRES_AT] ?: 0L
        val lastVerified = prefs[KEY_LAST_VERIFIED] ?: 0L
        val storedSeal = prefs[KEY_SEAL].orEmpty()

        if (email.isEmpty() || passHash.isEmpty() || expiresAt <= 0L || storedSeal.isEmpty()) {
            return null
        }

        val candidate = BetaLocalSession(
            email = email,
            passSha256 = passHash,
            manifestUrl = manifestUrl,
            expiresAtMillis = expiresAt,
            lastVerifiedAtMillis = lastVerified
        )
        val expectedSeal = computeSessionSeal(candidate)
        return if (constantTimeHexEquals(storedSeal, expectedSeal)) candidate else null
    }

    private fun computeSessionSeal(session: BetaLocalSession): String {
        val payload = "${session.email}|${session.passSha256}|${session.manifestUrl}|${session.expiresAtMillis}|${session.lastVerifiedAtMillis}"
        val hwHmac = runCatching {
            val key = getOrCreateKeystoreHmacKey() ?: return@runCatching null
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(key)
            val bytes = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            bytes.joinToString(separator = "") { b -> "%02x".format(b) }
        }.getOrNull()

        return hwHmac ?: sha256Hex("${appContext.packageName}|$payload")
    }

    private fun getOrCreateKeystoreHmacKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        ).build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private suspend fun fetchManifest(url: String): Result<BetaManifestSnapshot> = withContext(Dispatchers.IO) {
        try {
            val requestUrl = withCacheBuster(url)
            val request = Request.Builder()
                .url(requestUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val hint = if (response.code == 404) {
                        if (isManifestUrlLocked()) {
                            "Файл beta-access.json недоступен по ссылке (HTTP 404). Если репозиторий приватный, укажите публичный Gist в GitHub Secret BETA_ACCESS_URL."
                        } else {
                            "Файл beta-access.json не найден по ссылке (HTTP 404). Если репозиторий приватный, укажите Raw-ссылку на публичный GitHub Gist."
                        }
                    } else {
                        "Сервер проверки доступа вернул ошибку HTTP ${response.code}."
                    }
                    return@withContext Result.failure(IOException(hint))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IOException("Получен пустой ответ от списка доступа."))
                }
                val parsed = parseBetaManifestJson(body)
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch beta manifest", e)
            Result.failure(
                IOException(
                    e.localizedMessage ?: "Нет соединения с сервером проверки доступа.",
                    e
                )
            )
        }
    }

    companion object {
        private const val TAG = "BetaAccessRepo"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "mc_beta_session_hmac_v1"

        private val KEY_EMAIL = stringPreferencesKey("beta_email")
        private val KEY_PASS_HASH = stringPreferencesKey("beta_pass_hash")
        private val KEY_MANIFEST_URL = stringPreferencesKey("beta_manifest_url")
        private val KEY_EXPIRES_AT = longPreferencesKey("beta_expires_at")
        private val KEY_LAST_VERIFIED = longPreferencesKey("beta_last_verified")
        private val KEY_SEAL = stringPreferencesKey("beta_session_seal")

        fun isValidManifestUrl(url: String): Boolean {
            return url.startsWith("https://", ignoreCase = true) && url.length > 12 && !url.contains(' ')
        }

        internal fun withCacheBuster(url: String, timestampMillis: Long = System.currentTimeMillis()): String {
            val lower = url.lowercase()
            val isGitHubRaw = lower.contains("raw.githubusercontent.com") || lower.contains("gist.githubusercontent.com")
            if (!isGitHubRaw && url.contains('?')) return url
            val sep = if (url.contains('?')) '&' else '?'
            return "$url${sep}_ts=$timestampMillis"
        }
    }
}
