package com.example.core.auth

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BetaAuthScreen(
    initialManifestUrl: String,
    isManifestUrlLocked: Boolean = false,
    onSignIn: (email: String, password: String, manifestUrl: String, onError: (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var manifestUrl by rememberSaveable(initialManifestUrl) { mutableStateOf(initialManifestUrl) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var showUrlSettings by rememberSaveable { mutableStateOf(!isManifestUrlLocked && initialManifestUrl.isBlank()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        onSignIn(email, password, manifestUrl) { err ->
            isLoading = false
            errorMessage = err
        }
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
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    text = "Введите адрес почты и пароль доступа из файла beta-access.json, чтобы открыть бета-версию.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Email или ID тестировщика") },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("beta_email_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Пароль доступа") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Скрыть пароль" else "Показать пароль"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("beta_password_input")
                )

                if (!isManifestUrlLocked) {
                    TextButton(
                        onClick = { showUrlSettings = !showUrlSettings },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Источник списка доступа (URL)")
                        Spacer(Modifier.size(4.dp))
                        Icon(
                            imageVector = if (showUrlSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showUrlSettings) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = manifestUrl,
                                onValueChange = {
                                    manifestUrl = it
                                    errorMessage = null
                                },
                                label = { Text("HTTPS URL beta-access.json или Gist Raw") },
                                placeholder = { Text("https://raw.githubusercontent.com/.../beta-access.json") },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("beta_url_input")
                            )
                            Text(
                                text = "При сборке через публичный GitHub Actions URL подставляется автоматически. Для приватного репозитория используйте Raw-ссылку на публичный GitHub Gist.",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textMuted
                            )
                        }
                    }
                }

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
                    text = if (isLoading) "Проверка доступа..." else "Войти",
                    icon = Icons.AutoMirrored.Rounded.Login,
                    onClick = ::submit,
                    primary = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("beta_signin_button")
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
    var copiedNotice by remember { mutableStateOf(false) }

    val email = when (status) {
        is BetaAccessStatus.Checking -> status.email ?: status.uid
        is BetaAccessStatus.NoAccess -> status.email ?: status.uid
        is BetaAccessStatus.Blocked -> status.email ?: status.uid
        is BetaAccessStatus.Expired -> status.email ?: status.uid
        is BetaAccessStatus.Error -> status.email ?: status.uid
        is BetaAccessStatus.Granted -> status.email ?: status.uid
        BetaAccessStatus.Unauthenticated -> ""
    }.trim()

    fun copyEmail() {
        if (email.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Tester Email", email))
        copiedNotice = true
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
                                    text = "Сверяем аккаунт, статус active и срок действия expiresAt",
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
                            title = "Аккаунт не найден или удалён"
                        )
                        Text(
                            text = "Этот Email отсутствует в актуальном списке доступа beta-access.json (возможно, доступ ещё не выдан или уже удалён администратором).",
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

                if (email.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardSurfaceElevated,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = MonoTabularFontFamily
                                ),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (status !is BetaAccessStatus.Checking) {
                                OutlinedButton(
                                    onClick = ::copyEmail,
                                    modifier = Modifier.testTag("beta_copy_email_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Копировать Email",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (copiedNotice) "Email скопирован" else "Копировать Email")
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
    icon: ImageVector,
    tint: Color,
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
