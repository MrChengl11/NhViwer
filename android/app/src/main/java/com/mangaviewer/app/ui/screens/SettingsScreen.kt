package com.mangaviewer.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mangaviewer.app.BuildConfig
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.local.ReaderLayout
import com.mangaviewer.app.data.local.ReaderStartMode
import com.mangaviewer.app.data.local.Settings
import com.mangaviewer.app.i18n.AppLanguage
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.UiStrings
import com.mangaviewer.app.i18n.concurrentDownloads
import com.mangaviewer.app.i18n.customDir
import com.mangaviewer.app.i18n.directNote
import com.mangaviewer.app.i18n.loggedInAs
import com.mangaviewer.app.i18n.preloadPages
import com.mangaviewer.app.i18n.syncDone
import com.mangaviewer.app.i18n.syncPushFailed
import com.mangaviewer.app.i18n.version
import com.mangaviewer.app.ui.components.expressive.EnterFromBottom
import com.mangaviewer.app.ui.components.expressive.SettingsChoiceBlock
import com.mangaviewer.app.ui.components.expressive.SettingsGroup
import com.mangaviewer.app.ui.components.expressive.SettingsRow
import com.mangaviewer.app.ui.components.expressive.SettingsSliderRow
import com.mangaviewer.app.ui.components.expressive.SettingsSwitchRow
import com.mangaviewer.app.ui.components.expressive.ThemeColorPreviewer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(container: AppContainer, navController: NavController) {
    val settingsRepo = container.settings
    val settings by settingsRepo.settingsFlow.collectAsState(initial = null)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cfg = settings ?: return
    val s = LocalStrings.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val darkTheme = if (cfg.darkMode) true else isSystemInDarkTheme()
    var apiBaseDraft by remember(cfg.apiBase) { mutableStateOf(cfg.apiBase) }
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<Boolean?>(null) }
    var preloadDraft by remember(cfg.preloadCount) { mutableFloatStateOf(cfg.preloadCount.toFloat()) }
    var concurrencyDraft by remember(cfg.concurrentDownloads) {
        mutableFloatStateOf(cfg.concurrentDownloads.toFloat())
    }
    val auth by container.account.auth.collectAsState()
    var syncing by remember { mutableStateOf(false) }

    // 选择自定义下载目录（SAF 目录树），并申请持久化读写权限。
    val downloadDirLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val granted = runCatching {
            container.appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            true
        }.getOrDefault(false)
        scope.launch {
            if (granted) {
                settingsRepo.setDownloadTree(uri.toString())
                snackbar.showSnackbar(s.settings.dirUpdated)
            } else {
                snackbar.showSnackbar(s.settings.dirNoPermission)
            }
        }
    }

    val customDir = cfg.downloadTree.isNotBlank()

    Scaffold(
        topBar = { TopAppBar(title = { Text(s.settings.title) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 账户
            item(key = "account") {
                EnterFromBottom(index = 0) {
                    SettingsGroup(title = s.settings.sectionAccount) {
                        val accountName = auth.username?.takeIf { it.isNotBlank() } ?: s.account.noUsername
                        SettingsRow(
                            title = if (auth.isLoggedIn) accountName else s.settings.loggedOut,
                            supporting = if (auth.isLoggedIn) s.loggedInAs(accountName) else null,
                            leadingIcon = Icons.Filled.AccountCircle,
                            onClick = { navController.navigate("login") },
                            trailing = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                        if (auth.isLoggedIn) {
                            SettingsRow(
                                title = if (syncing) s.account.syncing else s.account.syncFavorites,
                                supporting = s.account.syncDesc,
                                leadingIcon = Icons.Filled.Sync,
                                onClick = {
                                    if (!syncing) {
                                        syncing = true
                                        scope.launch {
                                            runCatching { container.account.syncFavorites() }
                                                .onSuccess { r ->
                                                    snackbar.showSnackbar(
                                                        s.syncDone(r.pulled, r.pushed) +
                                                            if (r.failedPush > 0) s.syncPushFailed(r.failedPush) else "",
                                                    )
                                                }
                                                .onFailure { snackbar.showSnackbar(it.message ?: s.account.syncFailed) }
                                            syncing = false
                                        }
                                    }
                                },
                                trailing = {
                                    if (syncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 通用：语言
            item(key = "general") {
                EnterFromBottom(index = 1) {
                    SettingsGroup(title = s.settings.generalSection) {
                        SettingsChoiceBlock(
                            title = s.settings.languageSection,
                            supporting = s.settings.languageDesc,
                            leadingIcon = Icons.Filled.Language,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = cfg.language == AppLanguage.ENGLISH,
                                    onClick = { scope.launch { settingsRepo.setLanguage(AppLanguage.ENGLISH) } },
                                    label = { Text(s.settings.languageEnglish) },
                                )
                                FilterChip(
                                    selected = cfg.language == AppLanguage.CHINESE_SIMPLIFIED,
                                    onClick = {
                                        scope.launch { settingsRepo.setLanguage(AppLanguage.CHINESE_SIMPLIFIED) }
                                    },
                                    label = { Text(s.settings.languageChinese) },
                                )
                            }
                        }
                    }
                }
            }

            // 阅读
            item(key = "reading") {
                EnterFromBottom(index = 2) {
                    SettingsGroup(title = s.settings.sectionReading) {
                        SettingsChoiceBlock(
                            title = s.settings.readerBehavior,
                            supporting = s.settings.readerBehaviorDesc,
                            leadingIcon = Icons.Filled.PlayArrow,
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = cfg.readerStartMode == ReaderStartMode.RESUME,
                                    onClick = {
                                        scope.launch {
                                            container.settings.setReaderStartMode(ReaderStartMode.RESUME)
                                        }
                                    },
                                    label = { Text(s.settings.startResume) },
                                )
                                FilterChip(
                                    selected = cfg.readerStartMode == ReaderStartMode.BEGINNING,
                                    onClick = {
                                        scope.launch {
                                            container.settings.setReaderStartMode(ReaderStartMode.BEGINNING)
                                        }
                                    },
                                    label = { Text(s.settings.startBeginning) },
                                )
                            }
                        }
                        SettingsChoiceBlock(
                            title = s.settings.layout,
                            leadingIcon = Icons.Filled.AspectRatio,
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                ReaderLayout.entries.forEach { layout ->
                                    FilterChip(
                                        selected = cfg.readerLayout == layout,
                                        onClick = { scope.launch { container.settings.setLayout(layout) } },
                                        label = { Text(layoutLabel(layout, s)) },
                                    )
                                }
                            }
                        }
                        SettingsSwitchRow(
                            title = s.settings.direction,
                            supporting = if (cfg.readerRtl) s.settings.rtl else s.settings.ltr,
                            checked = cfg.readerRtl,
                            onCheckedChange = { scope.launch { container.settings.setRtl(it) } },
                            leadingIcon = Icons.Filled.Refresh,
                        )
                        SettingsSliderRow(
                            title = s.preloadPages(preloadDraft.toInt().coerceIn(1, 8)),
                            valueText = preloadDraft.toInt().coerceIn(1, 8).toString(),
                            value = preloadDraft,
                            onValueChange = { preloadDraft = it },
                            onValueChangeFinished = {
                                scope.launch { container.settings.setPreload(preloadDraft.toInt()) }
                            },
                            valueRange = 1f..8f,
                            steps = 6,
                        )
                        SettingsSwitchRow(
                            title = s.settings.showPageNumber,
                            supporting = s.settings.showPageNumberDesc,
                            checked = cfg.showPageNumber,
                            onCheckedChange = { scope.launch { settingsRepo.setShowPageNumber(it) } },
                            leadingIcon = Icons.Filled.Visibility,
                        )
                        SettingsSwitchRow(
                            title = s.settings.volumeKeys,
                            supporting = s.settings.volumeKeysDesc,
                            checked = cfg.volumeKeyPaging,
                            onCheckedChange = { scope.launch { settingsRepo.setVolumeKeyPaging(it) } },
                            leadingIcon = Icons.Filled.VolumeUp,
                        )
                        SettingsSwitchRow(
                            title = s.settings.preferJapaneseTitle,
                            supporting = s.settings.preferJapaneseTitleDesc,
                            checked = cfg.preferJapaneseTitle,
                            onCheckedChange = { scope.launch { settingsRepo.setPreferJapaneseTitle(it) } },
                            leadingIcon = Icons.Filled.Language,
                        )
                    }
                }
            }

            // 外观
            item(key = "appearance") {
                EnterFromBottom(index = 3) {
                    SettingsGroup(title = s.settings.sectionAppearance) {
                        SettingsSwitchRow(
                            title = s.settings.darkMode,
                            checked = cfg.darkMode,
                            onCheckedChange = { scope.launch { container.settings.setDarkMode(it) } },
                            leadingIcon = Icons.Filled.DarkMode,
                        )
                        SettingsSwitchRow(
                            title = s.settings.dynamicColor,
                            checked = cfg.dynamicColor,
                            onCheckedChange = { scope.launch { container.settings.setDynamicColor(it) } },
                            enabled = supportsDynamic,
                            leadingIcon = Icons.Filled.Palette,
                        )
                        ThemeColorPreviewer(
                            seedColor = cfg.seedColor,
                            dynamicColor = cfg.dynamicColor,
                            darkTheme = darkTheme,
                            onSelectSeed = { seed ->
                                scope.launch {
                                    if (cfg.dynamicColor) settingsRepo.setDynamicColor(false)
                                    settingsRepo.setSeedColor(seed)
                                    snackbar.showSnackbar(s.settings.themeColorApplied)
                                }
                            },
                        )
                    }
                }
            }

            // 下载
            item(key = "downloads") {
                EnterFromBottom(index = 4) {
                    SettingsGroup(
                        title = s.settings.sectionDownloads,
                        footer = s.settings.downloadDirHelp,
                    ) {
                        val locationText = buildString {
                            if (customDir) {
                                append(s.customDir(treeLabel(cfg.downloadTree, s)))
                            } else {
                                append(s.settings.privateDir)
                                append("\n")
                                append(container.downloads.internalDirText())
                            }
                        }
                        SettingsRow(
                            title = s.settings.saveLocation,
                            supporting = locationText,
                            leadingIcon = Icons.Filled.Folder,
                            onClick = { downloadDirLauncher.launch(null) },
                            trailing = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                        if (customDir) {
                            SettingsRow(
                                title = s.settings.restoreDefault,
                                leadingIcon = Icons.Filled.Refresh,
                                onClick = {
                                    scope.launch {
                                        settingsRepo.setDownloadTree("")
                                        snackbar.showSnackbar(s.settings.defaultRestored)
                                    }
                                },
                            )
                        }
                        SettingsSliderRow(
                            title = s.concurrentDownloads(concurrencyDraft.toInt().coerceIn(1, 6)),
                            valueText = concurrencyDraft.toInt().coerceIn(1, 6).toString(),
                            value = concurrencyDraft,
                            onValueChange = { concurrencyDraft = it },
                            onValueChangeFinished = {
                                scope.launch { container.settings.setConcurrency(concurrencyDraft.toInt()) }
                            },
                            valueRange = 1f..6f,
                            steps = 4,
                        )
                        SettingsSwitchRow(
                            title = s.settings.foregroundDownloads,
                            supporting = s.settings.foregroundDownloadsDesc,
                            checked = cfg.foregroundDownloads,
                            onCheckedChange = { scope.launch { settingsRepo.setForegroundDownloads(it) } },
                            leadingIcon = Icons.Filled.Download,
                        )
                    }
                }
            }

            // 网络
            item(key = "network") {
                EnterFromBottom(index = 5) {
                    SettingsGroup(
                        title = s.settings.sectionNetwork,
                        footer = if (cfg.directMode) {
                            s.directNote(Settings.DIRECT_API_BASE)
                        } else {
                            s.settings.proxyHelp
                        },
                    ) {
                        SettingsChoiceBlock(
                            title = if (cfg.directMode) s.settings.directProxy else s.settings.localProxy,
                            supporting = s.settings.networkHelp,
                            leadingIcon = Icons.Filled.Info,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !cfg.directMode,
                                    onClick = {
                                        scope.launch {
                                            container.settings.setDirectMode(false)
                                            checkResult = null
                                        }
                                    },
                                    label = { Text(s.settings.localProxy) },
                                )
                                FilterChip(
                                    selected = cfg.directMode,
                                    onClick = {
                                        scope.launch {
                                            container.settings.setDirectMode(true)
                                            checkResult = null
                                        }
                                    },
                                    label = { Text(s.settings.directProxy) },
                                )
                            }
                        }
                        if (!cfg.directMode) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = apiBaseDraft,
                                        onValueChange = { apiBaseDraft = it },
                                        label = { Text(s.settings.proxyAddress) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Settings.ALT_API_BASES.forEach { base ->
                                            FilterChip(
                                                selected = apiBaseDraft == base,
                                                onClick = { apiBaseDraft = base },
                                                label = { Text(base.removePrefix("http://")) },
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    container.settings.setApiBase(apiBaseDraft)
                                                    snackbar.showSnackbar(s.settings.saved)
                                                }
                                            },
                                            shape = CircleShape,
                                        ) { Text(s.settings.save) }
                                        FilledTonalButton(
                                            enabled = !checking,
                                            shape = CircleShape,
                                            onClick = {
                                                scope.launch {
                                                    checking = true
                                                    val direct = cfg.directMode
                                                    val result = withContext(Dispatchers.IO) {
                                                        runCatching {
                                                            val root = if (direct) {
                                                                Settings.DIRECT_API_BASE
                                                            } else {
                                                                apiBaseDraft.trimEnd('/')
                                                            }
                                                            val path = if (direct) {
                                                                "/api/v2/galleries?page=1"
                                                            } else {
                                                                "/health"
                                                            }
                                                            val request = Request.Builder().url(root + path).build()
                                                            container.client.newCall(request).execute().use { it.isSuccessful }
                                                        }.getOrDefault(false)
                                                    }
                                                    checkResult = result
                                                    snackbar.showSnackbar(
                                                        when {
                                                            !result -> s.settings.connectFailed
                                                            direct -> s.settings.directOk
                                                            else -> s.settings.proxyOk
                                                        },
                                                    )
                                                    checking = false
                                                }
                                            },
                                        ) {
                                            if (checking) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(s.settings.checking)
                                            } else {
                                                Text(s.settings.checkConnection)
                                            }
                                        }
                                    }
                                    checkResult?.let { ok ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (ok) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.errorContainer
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = if (ok) {
                                                        Icons.Filled.CheckCircle
                                                    } else {
                                                        Icons.Filled.ErrorOutline
                                                    },
                                                    contentDescription = null,
                                                    tint = if (ok) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    },
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = when {
                                                        !ok -> s.settings.connectFailed
                                                        cfg.directMode -> s.settings.directOk
                                                        else -> s.settings.proxyOk
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (ok) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 关于
            item(key = "about") {
                EnterFromBottom(index = 6) {
                    SettingsGroup(
                        title = s.settings.sectionAbout,
                        footer = s.settings.aboutText,
                    ) {
                        SettingsRow(
                            title = s.version(BuildConfig.VERSION_NAME),
                            leadingIcon = Icons.Filled.Info,
                        )
                        SettingsRow(
                            title = s.settings.showGate,
                            leadingIcon = Icons.Filled.Visibility,
                            onClick = {
                                scope.launch { container.settings.setAdultConfirmed(false) }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 把 SAF tree URI 转成用户能看懂的路径，如 primary:Download/NhViwer -> Download/NhViwer。 */
private fun treeLabel(raw: String, s: UiStrings): String {
    val id = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(raw)) }.getOrNull().orEmpty()
    val rel = id.substringAfter(':', id)
    return if (rel.isBlank() || rel == "/") s.settings.storageRoot else rel
}

private fun layoutLabel(layout: ReaderLayout, s: UiStrings): String = when (layout) {
    ReaderLayout.PAGED_HORIZONTAL -> s.settings.layoutH
    ReaderLayout.PAGED_DOUBLE -> s.settings.layoutDouble
    ReaderLayout.PAGED_VERTICAL -> s.settings.layoutV
    ReaderLayout.CONTINUOUS -> s.settings.layoutContinuous
}
