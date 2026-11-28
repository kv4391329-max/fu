package com.example.core.auth

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Не найдена конфигурация Google Sign-In (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activityContext = context as? Activity ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Неподдерживаемый тип учётных данных.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Не удалось выполнить вход через Google.")
        }
    }
}

fun signOutBetaSession(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun BetaAuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            elevated = true,
            contentPadding = PaddingValues(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Beta Access Control",
                                tint = tokens.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "MAIN CHARACTER",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoTabularFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.accent
                        )
                        Text(
                            text = "BETA ACCESS CONTROL",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                    }
                }

                Text(
                    text = "Войдите через Google в одно нажатие — если ваша почта уже добавлена администратором, доступ откроется сразу.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.danger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.danger,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GlassButton(
                    text = if (isLoading) "Выполняется вход..." else "Войти через Google",
                    icon = Icons.AutoMirrored.Rounded.Login,
                    onClick = {
                        if (!isLoading) {
                            isLoading = true
                            errorMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        }
                    },
                    primary = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("beta_google_signin_button")
                )

                Text(
                    text = "Ваши локальные данные, проекты и настройки на устройстве полностью сохраняются.",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
fun BetaAccessStatusScreen(
    status: BetaAccessStatus,
    onRetryCheck: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val uid = when (status) {
        is BetaAccessStatus.Checking -> status.uid
        is BetaAccessStatus.NoAccess -> status.uid
        is BetaAccessStatus.Blocked -> status.uid
        is BetaAccessStatus.Expired -> status.uid
        is BetaAccessStatus.Error -> status.uid
        is BetaAccessStatus.Granted -> status.uid
        BetaAccessStatus.Unauthenticated -> ""
    }
    val email = when (status) {
        is BetaAccessStatus.Checking -> status.email
        is BetaAccessStatus.NoAccess -> status.email
        is BetaAccessStatus.Blocked -> status.email
        is BetaAccessStatus.Expired -> status.email
        is BetaAccessStatus.Error -> status.email
        is BetaAccessStatus.Granted -> status.email
        BetaAccessStatus.Unauthenticated -> null
    }

    fun copyToClipboard(label: String, value: String, tag: String) {
        if (value.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        copiedNotice = tag
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            elevated = true,
            contentPadding = PaddingValues(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when (status) {
                    is BetaAccessStatus.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = tokens.accent,
                                strokeWidth = 3.dp
                            )
                            Column {
                                Text(
                                    text = "Проверка бета-доступа...",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Сверяем UID, статус active и срок действия expiresAt",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    is BetaAccessStatus.Blocked -> {
                        AccessHeader(
                            icon = Icons.Rounded.Block,
                            tint = tokens.danger,
                            kicker = "BETA ACCESS REVOKED",
                            title = "Доступ заблокирован"
                        )
                        Text(
                            text = status.reason?.takeIf { it.isNotBlank() }
                                ?: "Доступ для данного аккаунта отключён администратором (active = false). Локальные данные на устройстве сохранены.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }

                    is BetaAccessStatus.Expired -> {
                        val expiredLabel = status.expiredAtMillis?.let { ms ->
                            SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(ms))
                        }
                        AccessHeader(
                            icon = Icons.Rounded.Schedule,
                            tint = tokens.warning,
                            kicker = "BETA ACCESS EXPIRED",
                            title = "Срок действия доступа истёк"
                        )
                        Text(
                            text = if (expiredLabel != null) {
                                "Срок действия вашего бета-доступа завершился $expiredLabel. Обратитесь к администратору для продления."
                            } else {
                                "Срок действия разрешения (expiresAt) не задан или уже истёк."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }

                    is BetaAccessStatus.NoAccess -> {
                        AccessHeader(
                            icon = Icons.Rounded.Lock,
                            tint = tokens.accent,
                            kicker = "BETA ACCESS REQUIRED",
                            title = "Бета-доступ не активирован"
                        )
                        Text(
                            text = "Для этой почты и UID ещё не создано разрешение. Администратор может добавить ваш Email в коллекцию beta_invites или UID в beta_access.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }

                    is BetaAccessStatus.Error -> {
                        AccessHeader(
                            icon = Icons.Rounded.WifiOff,
                            tint = tokens.warning,
                            kicker = "VERIFICATION ERROR",
                            title = "Не удалось проверить доступ"
                        )
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }

                    else -> Unit
                }

                if (uid.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardSurfaceElevated,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            if (!email.isNullOrBlank()) {
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "UID: $uid",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoTabularFontFamily
                                ),
                                color = tokens.textSecondary
                            )
                            if (status !is BetaAccessStatus.Checking) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    if (!email.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = { copyToClipboard("Email", email.lowercase(), "email") },
                                            modifier = Modifier.testTag("beta_copy_email_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Копировать Email",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.size(6.dp))
                                            Text(if (copiedNotice == "email") "Email скопирован" else "Email")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { copyToClipboard("Firebase UID", uid, "uid") },
                                        modifier = Modifier.testTag("beta_copy_uid_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Копировать UID",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text(if (copiedNotice == "uid") "UID скопирован" else "UID")
                                    }
                                }
                            }
                        }
                    }
                }

                if (status !is BetaAccessStatus.Checking) {
                    GlassButton(
                        text = "Проверить снова",
                        icon = Icons.Rounded.Refresh,
                        onClick = onRetryCheck,
                        primary = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("beta_recheck_button")
                    )

                    GlassButton(
                        text = "Сменить аккаунт / Выйти",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = onSignOut,
                        primary = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("beta_signout_button")
                    )
                } else {
                    GlassButton(
                        text = "Отменить и сменить аккаунт",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = onSignOut,
                        primary = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    kicker: String,
    title: String
) {
    val tokens = LocalMcTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tint.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column {
            Text(
                text = kicker,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoTabularFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = tint
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
        }
    }
}
