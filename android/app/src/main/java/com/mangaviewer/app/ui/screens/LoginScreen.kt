package com.mangaviewer.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.loginSuccess
import com.mangaviewer.app.i18n.syncDone
import com.mangaviewer.app.ui.components.expressive.EnterFromBottom
import kotlinx.coroutines.launch

/**
 * 登录页：只提供 API Key 一条通道。
 *
 * 另外两条理论上存在的通道都不可用，因此没有保留：
 * - 访问令牌：需要网页登录才能拿到，而网页登录在本机网络下走不通；
 * - 账号密码：服务端强制 Turnstile，本应用不绕过验证码。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(container: AppContainer, navController: NavHostController) {
    val auth by container.account.auth.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    var keyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var weCreatedKey by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }

    fun submitLogin() {
        if (busy || keyDraft.isBlank()) return
        busy = true
        errorMessage = null
        scope.launch {
            runCatching { container.account.loginWithApiKey(keyDraft) }
                .onSuccess {
                    errorMessage = null
                    snackbar.showSnackbar(s.loginSuccess(it.username))
                }
                .onFailure {
                    val message = it.message ?: s.account.loginFailed
                    errorMessage = message
                    snackbar.showSnackbar(message)
                }
            busy = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (auth.isLoggedIn) s.account.title else s.account.login) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.common.back)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (auth.isLoggedIn) {
                    LoggedInContent(
                        username = auth.username?.takeIf { it.isNotBlank() } ?: s.account.noUsernameReturned,
                        userId = auth.userId,
                        busy = busy,
                        weCreatedKey = weCreatedKey,
                        errorMessage = errorMessage,
                        onSync = {
                            if (!busy) {
                                busy = true
                                errorMessage = null
                                scope.launch {
                                    runCatching { container.account.syncFavorites() }
                                        .onSuccess { snackbar.showSnackbar(s.syncDone(it.pulled, it.pushed)) }
                                        .onFailure {
                                            val message = it.message ?: s.account.syncFailed
                                            errorMessage = message
                                            snackbar.showSnackbar(message)
                                        }
                                    busy = false
                                }
                            }
                        },
                        onGenerateKey = {
                            if (!busy) {
                                busy = true
                                errorMessage = null
                                scope.launch {
                                    runCatching {
                                        container.api(container.settings.current().effectiveBase)
                                            .createApiKey("MangaViewer Android")
                                    }
                                        .onSuccess {
                                            weCreatedKey = it.key
                                            snackbar.showSnackbar(s.account.keyGenerated)
                                        }
                                        .onFailure {
                                            val message = s.account.generateFailed + (it.message ?: "")
                                            errorMessage = message
                                            snackbar.showSnackbar(message)
                                        }
                                    busy = false
                                }
                            }
                        },
                        onCopyKey = { created ->
                            clipboard.setText(AnnotatedString(created))
                            scope.launch { snackbar.showSnackbar(s.account.keyCopied) }
                        },
                        onLogout = { confirmLogout = true },
                    )
                } else {
                    LoggedOutContent(
                        keyDraft = keyDraft,
                        onKeyDraftChange = {
                            keyDraft = it
                            errorMessage = null
                        },
                        showKey = showKey,
                        onToggleShowKey = { showKey = !showKey },
                        busy = busy,
                        errorMessage = errorMessage,
                        onPaste = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotBlank()) {
                                keyDraft = pasted
                                errorMessage = null
                            }
                        },
                        onSubmit = { submitLogin() },
                    )
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(s.account.logoutConfirmTitle) },
            text = { Text(s.account.logoutConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        container.account.logout()
                        weCreatedKey = null
                        errorMessage = null
                        scope.launch { snackbar.showSnackbar(s.account.loggedOutMsg) }
                    },
                ) {
                    Text(s.account.logout, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text(s.common.cancel) }
            },
        )
    }
}

@Composable
private fun LoggedOutContent(
    keyDraft: String,
    onKeyDraftChange: (String) -> Unit,
    showKey: Boolean,
    onToggleShowKey: () -> Unit,
    busy: Boolean,
    errorMessage: String?,
    onPaste: () -> Unit,
    onSubmit: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    EnterFromBottom(index = 0) {
        Surface(
            shape = CircleShape,
            color = cs.primaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
    EnterFromBottom(index = 1) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = s.account.login,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = s.account.help1,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    EnterFromBottom(index = 2) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = onKeyDraftChange,
                    label = { Text("API Key") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = onToggleShowKey) {
                            Icon(
                                imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showKey) s.account.hideKey else s.account.showKey,
                            )
                        }
                    },
                    singleLine = true,
                    isError = errorMessage != null,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onPaste) { Text(s.account.pasteKey) }
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    text = s.account.help2,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
    ErrorBanner(errorMessage = errorMessage, modifier = Modifier.padding(top = 12.dp))
    EnterFromBottom(index = 3) {
        Column(Modifier.fillMaxWidth()) {
            Button(
                onClick = onSubmit,
                enabled = !busy && keyDraft.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(52.dp),
            ) {
                AnimatedContent(
                    targetState = busy,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "loginBusy",
                ) { submitting ->
                    if (submitting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(s.account.verifying)
                        }
                    } else {
                        Text(s.account.login)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LoggedInContent(
    username: String,
    userId: Long,
    busy: Boolean,
    weCreatedKey: String?,
    errorMessage: String?,
    onSync: () -> Unit,
    onGenerateKey: () -> Unit,
    onCopyKey: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    EnterFromBottom(index = 0) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = username.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onPrimaryContainer,
                        )
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(
                        text = username,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = s.account.authApiKey + if (userId > 0L) " · UID $userId" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                ) {
                    Text(
                        text = s.account.loggedIn,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    EnterFromBottom(index = 1) {
        Column(Modifier.fillMaxWidth()) {
            Button(
                onClick = onSync,
                enabled = !busy,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(52.dp),
            ) {
                AnimatedContent(
                    targetState = busy,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "syncBusy",
                ) { syncing ->
                    if (syncing) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(s.account.syncing)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.account.syncFavorites)
                        }
                    }
                }
            }
            Text(
                text = s.account.syncDesc,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            )
        }
    }

    AnimatedVisibility(
        visible = weCreatedKey != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        val created = weCreatedKey.orEmpty()
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.tertiaryContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = s.account.keyGeneratedOnce,
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onCopyKey(created) }) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = s.account.copyKey,
                            tint = cs.onTertiaryContainer,
                        )
                    }
                }
                SelectionContainer {
                    Text(
                        text = created,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = cs.onTertiaryContainer,
                    )
                }
            }
        }
    }

    ErrorBanner(errorMessage = errorMessage, modifier = Modifier.padding(top = 12.dp))

    EnterFromBottom(index = 2) {
        Column(Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = onGenerateKey,
                enabled = !busy,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(52.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(s.account.verifying)
                } else {
                    Text(s.account.generateKey)
                }
            }
            Text(
                text = s.account.keyNote,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            )
        }
    }

    EnterFromBottom(index = 3) {
        OutlinedButton(
            onClick = onLogout,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                contentColor = cs.error,
            ),
        ) {
            Text(s.account.logout)
        }
    }
}

@Composable
private fun ErrorBanner(
    errorMessage: String?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = errorMessage != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = cs.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onErrorContainer,
                )
            }
        }
    }
}
