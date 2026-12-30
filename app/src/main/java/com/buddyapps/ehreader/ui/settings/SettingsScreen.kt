package com.buddyapps.ehreader.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.BuildConfig
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import com.buddyapps.ehreader.ui.common.AccentSegmentedChoice
import com.buddyapps.ehreader.ui.common.AccentSlider
import com.buddyapps.ehreader.ui.common.displayLabel

private enum class SettingsSection { HOME, ACCOUNT, CATALOG, APPEARANCE, READER, DOWNLOADS, ABOUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    openAccount: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var section by rememberSaveable { mutableStateOf(if (openAccount) SettingsSection.ACCOUNT else SettingsSection.HOME) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customDownloadFolder by viewModel.customDownloadFolder.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setNotifyUpdates(true) else viewModel.showNotificationPermissionDenied()
    }
    val diagnosticsPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri -> uri?.let(viewModel::exportDiagnostics) }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(viewModel::exportBackup) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::importBackup) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            if (persisted.isSuccess) viewModel.setCustomDownloadFolder(uri.toString())
            else viewModel.showFolderPermissionError()
        }
    }
    val loginStatus by viewModel.loginStatus.collectAsStateWithLifecycle()
    val isWebLoginOpen by viewModel.isWebLoginOpen.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val isLoggingIn by viewModel.isLoggingIn.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
    val availableBytes by viewModel.availableBytes.collectAsStateWithLifecycle()
    val sessionExpiration by viewModel.sessionExpiration.collectAsStateWithLifecycle()
    var languageDialog by remember { mutableStateOf(false) }
    var confirmClearOld by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshStorage() }

    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        if (!messageText.isNullOrBlank()) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    val title = when (section) {
        SettingsSection.HOME -> stringResource(R.string.settings_title)
        SettingsSection.ACCOUNT -> stringResource(R.string.settings_login_title)
        SettingsSection.CATALOG -> stringResource(R.string.settings_catalog_title)
        SettingsSection.APPEARANCE -> stringResource(R.string.settings_mode_title)
        SettingsSection.READER -> stringResource(R.string.settings_reading_title)
        SettingsSection.DOWNLOADS -> stringResource(R.string.settings_category_downloads)
        SettingsSection.ABOUT -> stringResource(R.string.settings_about_title)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(
                        onClick = { if (section == SettingsSection.HOME) onBack() else section = SettingsSection.HOME },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                SettingsSection.HOME -> {
                    item {
                        SettingsGroup {
                            SettingsNavRow(Icons.Filled.Person, R.string.settings_login_title, if (loginStatus.isLoggedIn) R.string.settings_login_state_yes else R.string.settings_login_state_no) { section = SettingsSection.ACCOUNT }
                            SettingsDivider()
                            SettingsNavRow(Icons.Filled.Category, R.string.settings_catalog_title, R.string.settings_catalog_subtitle) { section = SettingsSection.CATALOG }
                            SettingsDivider()
                            SettingsNavRow(Icons.Filled.Palette, R.string.settings_mode_title, R.string.settings_appearance_subtitle) { section = SettingsSection.APPEARANCE }
                            SettingsDivider()
                            SettingsNavRow(Icons.AutoMirrored.Filled.MenuBook, R.string.settings_reading_title, R.string.settings_reader_subtitle) { section = SettingsSection.READER }
                            SettingsDivider()
                            SettingsNavRow(Icons.Filled.Storage, R.string.settings_category_downloads, R.string.settings_downloads_subtitle) { section = SettingsSection.DOWNLOADS }
                            SettingsDivider()
                            SettingsNavRow(Icons.Filled.Info, R.string.settings_about_title, R.string.settings_about_subtitle) { section = SettingsSection.ABOUT }
                        }
                    }
                }
                SettingsSection.ACCOUNT -> item {
                    SettingsGroup {
                        SessionStatusCard(
                            loggedIn = loginStatus.isLoggedIn,
                            username = loginStatus.username,
                            hasExAccess = loginStatus.hasExHentaiAccess
                        )
                        Text(stringResource(R.string.settings_login_web_instructions), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        if (loginStatus.isLoggedIn) {
                            val expiresAt = sessionExpiration ?: Long.MAX_VALUE
                            if (expiresAt - System.currentTimeMillis() < 7L * 24L * 60L * 60L * 1000L) {
                                Text(stringResource(R.string.settings_session_expiring), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                                OutlinedButton(onClick = viewModel::renewSession, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.settings_session_renew))
                                }
                            }
                        }
                        if (!loginError.isNullOrBlank()) {
                            Text(loginError.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        Button(
                            onClick = viewModel::startWebLogin,
                            enabled = !isLoggingIn,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)
                        ) {
                            if (isLoggingIn) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                            else Text(stringResource(R.string.settings_login))
                        }
                        var cookieDialog by rememberSaveable { mutableStateOf(false) }
                        OutlinedButton(
                            onClick = { cookieDialog = true },
                            enabled = !isLoggingIn,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)
                        ) { Text(stringResource(R.string.settings_login_cookies)) }
                        if (cookieDialog) {
                            var memberId by rememberSaveable { mutableStateOf("") }
                            var passHash by rememberSaveable { mutableStateOf("") }
                            var igneous by rememberSaveable { mutableStateOf("") }
                            AlertDialog(
                                onDismissRequest = { cookieDialog = false },
                                title = { Text(stringResource(R.string.settings_login_cookies)) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(stringResource(R.string.settings_login_cookies_desc))
                                        OutlinedTextField(memberId, { memberId = it }, label = { Text(stringResource(R.string.login_cookie_member)) }, singleLine = true)
                                        OutlinedTextField(passHash, { passHash = it }, label = { Text(stringResource(R.string.login_cookie_hash)) }, singleLine = true)
                                        OutlinedTextField(igneous, { igneous = it }, label = { Text(stringResource(R.string.login_cookie_igneous)) }, singleLine = true)
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        cookieDialog = false
                                        viewModel.loginWithCookies(memberId, passHash, igneous)
                                    }) { Text(stringResource(R.string.login_cookie_confirm)) }
                                },
                                dismissButton = { TextButton(onClick = { cookieDialog = false }) { Text(stringResource(R.string.cd_close)) } }
                            )
                        }
                        if (loginStatus.isLoggedIn) {
                            OutlinedButton(onClick = viewModel::logout, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_logout))
                            }
                        }
                        Text(
                            stringResource(R.string.settings_age_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
                SettingsSection.CATALOG -> item {
                    SettingsGroup {
                        SectionLabel(stringResource(R.string.settings_site_title))
                        AccentSegmentedChoice(
                            options = SourceSite.entries,
                            selected = settings.sourceSite,
                            onSelect = viewModel::setSourceSite,
                            label = { it.displayLabel() },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        )
                        Supporting(stringResource(R.string.settings_site_warning))
                        Spacer(Modifier.height(8.dp))
                        SectionLabel(stringResource(R.string.settings_gallery_layout_title))
                        RadioChoice(GalleryListLayout.entries, settings.galleryListLayout, viewModel::setGalleryListLayout) { it.displayLabel() }
                        Supporting(stringResource(R.string.settings_gallery_layout_desc))
                    }
                }
                SettingsSection.APPEARANCE -> item {
                    SettingsGroup {
                        SectionLabel(stringResource(R.string.settings_mode_title))
                        AccentSegmentedChoice(ThemeMode.entries, settings.themeMode, viewModel::setThemeMode, { it.displayLabel() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        SectionLabel(stringResource(R.string.settings_theme_title))
                        AccentSegmentedChoice(ThemeFlavor.entries, settings.themeFlavor, viewModel::setThemeFlavor, { it.displayLabel() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.settings_interface_language_title)) },
                            supportingContent = {
                                Text(
                                    stringResource(
                                        when (settings.interfaceLanguage) {
                                            "pt-BR" -> R.string.language_portuguese
                                            "en" -> R.string.settings_interface_english
                                            else -> R.string.settings_interface_system
                                        }
                                    )
                                )
                            },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                            modifier = Modifier.clickable { languageDialog = true },
                            colors = settingsRowColors()
                        )
                    }
                }
                SettingsSection.READER -> item {
                    SettingsGroup {
                        SectionLabel(stringResource(R.string.settings_quality_title))
                        AccentSegmentedChoice(
                            ImageQuality.entries,
                            settings.imageQuality,
                            viewModel::setImageQuality,
                            { quality ->
                                if (quality == ImageQuality.DATA_SAVER) stringResource(R.string.quality_data_saver_short) else quality.displayLabel()
                            },
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        )
                        SectionLabel(stringResource(R.string.settings_reading_mode_title))
                        RadioChoice(ReadingMode.entries, settings.readingMode, viewModel::setReadingMode) { it.displayLabel() }
                        SettingSwitch(
                            label = R.string.settings_gallery_previews,
                            subtitle = R.string.settings_gallery_previews_desc,
                            checked = settings.showGalleryPagePreviews,
                            onChecked = viewModel::setShowGalleryPagePreviews
                        )
                        SettingSwitch(R.string.settings_brightness_use_system, settings.readerBrightness < 0f) { useSystem ->
                            viewModel.setReaderBrightness(if (useSystem) -1f else 0.6f)
                        }
                        SliderBlock(
                            label = if (settings.readerBrightness < 0f) stringResource(R.string.settings_brightness_system) else stringResource(R.string.settings_brightness_value, (settings.readerBrightness * 100).toInt()),
                            value = if (settings.readerBrightness < 0f) 0.6f else settings.readerBrightness,
                            range = 0.05f..1f,
                            enabled = settings.readerBrightness >= 0f,
                            onChange = viewModel::setReaderBrightness
                        )
                        SliderBlock(stringResource(R.string.settings_saturation, settings.imageSaturation), settings.imageSaturation, 0f..2f, viewModel::setImageSaturation)
                        SliderBlock(stringResource(R.string.settings_contrast, settings.imageContrast), settings.imageContrast, 0.5f..1.5f, viewModel::setImageContrast)
                        SectionLabel(stringResource(R.string.settings_autoscroll_title))
                        val autoScrollChoices = listOf(0, 3, 5, 8, 12)
                        val selectedAutoScroll = autoScrollChoices.minBy { kotlin.math.abs(it - settings.autoScrollSeconds) }
                        RadioChoice(autoScrollChoices, selectedAutoScroll, viewModel::setAutoScrollSeconds) { seconds ->
                            if (seconds == 0) stringResource(R.string.settings_autoscroll_disabled) else stringResource(R.string.settings_autoscroll_seconds, seconds)
                        }
                        SettingSwitch(R.string.settings_volume_keys, settings.volumeKeysTurnPages, viewModel::setVolumeKeysTurnPages)
                        SettingSwitch(R.string.settings_page_indicator, settings.showReaderPageIndicator, viewModel::setShowReaderPageIndicator)
                        SettingSwitch(R.string.settings_rotation_lock, settings.lockRotation, viewModel::setRotationLock)
                        SectionLabel(stringResource(R.string.settings_disk_cache_title))
                        val cacheChoices = listOf(128, 256, 512, 1024)
                        val selectedCache = cacheChoices.minBy { kotlin.math.abs(it - settings.diskCacheSizeMb) }
                        AccentSegmentedChoice(
                            options = cacheChoices,
                            selected = selectedCache,
                            onSelect = viewModel::setDiskCacheSizeMb,
                            label = { mb -> if (mb >= 1024) stringResource(R.string.settings_cache_1gb) else stringResource(R.string.settings_cache_mb, mb) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        )
                    }
                }
                SettingsSection.DOWNLOADS -> {
                    item {
                        SettingsGroup {
                            ActionRow(
                                icon = Icons.Filled.FolderOpen,
                                title = stringResource(R.string.settings_download_folder_choose),
                                subtitle = stringResource(if (customDownloadFolder.isNullOrBlank()) R.string.settings_download_folder_default else R.string.settings_download_folder_custom),
                                onClick = { folderPicker.launch(null) }
                            )
                            if (!customDownloadFolder.isNullOrBlank()) {
                                SettingsDivider()
                                ActionRow(
                                    icon = Icons.Filled.FolderOpen,
                                    title = stringResource(R.string.settings_download_folder_reset),
                                    subtitle = stringResource(R.string.settings_download_folder_default),
                                    onClick = { viewModel.setCustomDownloadFolder(null) }
                                )
                            }
                        }
                    }
                    item {
                        SettingsGroup {
                            SectionLabel(stringResource(R.string.settings_storage_title))
                            Supporting(stringResource(R.string.settings_storage_size, com.buddyapps.ehreader.ui.common.formatStorageSize(storageBytes)))
                            Supporting(stringResource(R.string.settings_storage_available, com.buddyapps.ehreader.ui.common.formatStorageSize(availableBytes)))
                            if (availableBytes < 512L * 1024L * 1024L) {
                                Text(stringResource(R.string.settings_storage_low), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            SettingsDivider()
                            ActionRow(
                                icon = Icons.Filled.DeleteSweep,
                                title = stringResource(R.string.settings_storage_clear_old),
                                subtitle = stringResource(R.string.settings_storage_clear_old_desc),
                                onClick = { confirmClearOld = true }
                            )
                            SettingsDivider()
                            ActionRow(
                                icon = Icons.Filled.CleaningServices,
                                title = stringResource(R.string.settings_cache_clear),
                                subtitle = stringResource(R.string.settings_cache_clear_desc),
                                onClick = { confirmClearCache = true }
                            )
                        }
                    }
                    item {
                        SettingsGroup {
                            SectionLabel(stringResource(R.string.settings_notifications_title))
                            SettingSwitch(R.string.settings_notify_complete, settings.notifyDownloadComplete, viewModel::setNotifyComplete)
                            SettingSwitch(R.string.settings_notify_failure, settings.notifyDownloadFailure, viewModel::setNotifyFailure)
                            SettingSwitch(R.string.settings_notify_updates, settings.notifyUpdates) { enabled ->
                                if (!enabled) viewModel.setNotifyUpdates(false)
                                else if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    viewModel.setNotifyUpdates(true)
                                } else notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                    item {
                        SettingsGroup {
                            SectionLabel(stringResource(R.string.settings_backup_title))
                            Supporting(stringResource(R.string.settings_backup_desc))
                            ActionRow(
                                icon = Icons.Filled.Save,
                                title = stringResource(R.string.settings_backup_export),
                                subtitle = stringResource(R.string.settings_backup_export_desc),
                                onClick = { exportPicker.launch("exleitor-backup.json") }
                            )
                            SettingsDivider()
                            ActionRow(
                                icon = Icons.Filled.Restore,
                                title = stringResource(R.string.settings_backup_import),
                                subtitle = stringResource(R.string.settings_backup_import_desc),
                                onClick = { confirmRestore = true }
                            )
                        }
                    }
                    item {
                        val logSize by viewModel.logSizeBytes.collectAsStateWithLifecycle()
                        androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.refreshLogSize() }
                        SettingsGroup {
                            SectionLabel(stringResource(R.string.settings_diagnostics_title))
                            Supporting(stringResource(R.string.settings_diagnostics_desc))
                            SettingSwitch(R.string.settings_diagnostics_toggle, settings.diagnosticLogsEnabled, viewModel::setDiagnosticLogsEnabled)
                            Supporting(stringResource(R.string.settings_diagnostics_size, com.buddyapps.ehreader.ui.common.formatStorageSize(logSize)))
                            Button(onClick = { diagnosticsPicker.launch("exleitor-logs.txt") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_diagnostics_export))
                            }
                            OutlinedButton(onClick = viewModel::clearDiagnostics, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_diagnostics_clear))
                            }
                        }
                    }
                }
                SettingsSection.ABOUT -> item {
                    SettingsGroup {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_about_app),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Column {
                                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                                Text(stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Text(stringResource(R.string.settings_about_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        SettingsDivider()
                        AboutLinkCard(Icons.Filled.Code, stringResource(R.string.settings_about_code), stringResource(R.string.settings_about_code_desc)) { openExternalLink(context, PROJECT_GITHUB_URL) }
                        SettingsDivider()
                        ActionRow(
                            icon = Icons.Filled.SystemUpdate,
                            title = stringResource(R.string.settings_check_updates),
                            subtitle = stringResource(R.string.settings_check_updates_desc),
                            onClick = onCheckUpdates
                        )
                        SettingSwitch(R.string.settings_include_prereleases, settings.includePrereleaseUpdates, viewModel::setIncludePrereleaseUpdates)
                        SettingsDivider()
                        AboutLinkCard(Icons.Filled.Person, stringResource(R.string.settings_about_developer), stringResource(R.string.settings_about_developer_desc)) { openExternalLink(context, PROFILE_GITHUB_URL) }
                        SettingsDivider()
                        AboutLinkCard(Icons.Filled.Gavel, stringResource(R.string.settings_about_license), "Apache-2.0") { openExternalLink(context, LICENSE_URL) }
                        SettingsDivider()
                        AboutLinkCard(Icons.Filled.NewReleases, stringResource(R.string.settings_about_changelog), stringResource(R.string.settings_about_changelog_desc)) { openExternalLink(context, RELEASES_URL) }
                    }
                }
            }
        }
    }

    if (confirmClearOld) {
        ConfirmDialog(
            title = stringResource(R.string.settings_storage_clear_old),
            message = stringResource(R.string.settings_confirm_clear_old),
            onConfirm = { confirmClearOld = false; viewModel.clearOldDownloads() },
            onDismiss = { confirmClearOld = false }
        )
    }
    if (confirmClearCache) {
        ConfirmDialog(
            title = stringResource(R.string.settings_cache_clear),
            message = stringResource(R.string.settings_confirm_clear_cache),
            onConfirm = { confirmClearCache = false; viewModel.clearImageCache() },
            onDismiss = { confirmClearCache = false }
        )
    }
    if (confirmRestore) {
        ConfirmDialog(
            title = stringResource(R.string.settings_backup_import),
            message = stringResource(R.string.settings_confirm_restore),
            onConfirm = {
                confirmRestore = false
                importPicker.launch(arrayOf("application/json", "text/*"))
            },
            onDismiss = { confirmRestore = false }
        )
    }

    if (languageDialog) {
        AlertDialog(
            onDismissRequest = { languageDialog = false },
            title = { Text(stringResource(R.string.settings_interface_language_title)) },
            text = {
                Column {
                    listOf("system" to R.string.settings_interface_system, "pt-BR" to R.string.language_portuguese, "en" to R.string.settings_interface_english).forEach { (code, label) ->
                        Row(
                            Modifier.fillMaxWidth().selectable(
                                selected = settings.interfaceLanguage == code,
                                onClick = {
                                    languageDialog = false
                                    viewModel.setInterfaceLanguage(code)
                                    (context as? Activity)?.recreate()
                                },
                                role = Role.RadioButton
                            ).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.interfaceLanguage == code, onClick = null)
                            Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { languageDialog = false }) { Text(stringResource(R.string.cd_close)) } }
        )
    }

    if (isWebLoginOpen) {
        Dialog(onDismissRequest = viewModel::cancelWebLogin, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.fillMaxSize().padding(WindowInsets.systemBars.asPaddingValues())) {
                    TopAppBar(
                        title = { Text(stringResource(R.string.settings_login_title)) },
                        navigationIcon = {
                            IconButton(onClick = viewModel::cancelWebLogin) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                            }
                        }
                    )
                    LoginWebView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onEvent = viewModel::logLoginPage
                    )
                    Button(
                        onClick = { viewModel.completeWebLogin(readLoginCookiesFromWebView()) },
                        enabled = !isLoggingIn,
                        modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp)
                    ) {
                        if (isLoggingIn) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                        else Text(stringResource(R.string.settings_login_verify))
                    }
                }
            }
        }
    }
}

private const val PROJECT_GITHUB_URL = "https://github.com/fenix222fox-hash/exleitor"
private const val PROFILE_GITHUB_URL = "https://github.com/fenix222fox-hash"
private const val LICENSE_URL = "https://github.com/fenix222fox-hash/exleitor/blob/main/LICENSE"
private const val RELEASES_URL = "https://github.com/fenix222fox-hash/exleitor/releases"

private fun openExternalLink(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(icon: ImageVector, title: Int, subtitle: Int, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = { Text(stringResource(subtitle)) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
        colors = settingsRowColors()
    )
}

@Composable
private fun settingsRowColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
private fun SettingsDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
        colors = settingsRowColors()
    )
}

@Composable
private fun SessionStatusCard(loggedIn: Boolean, username: String, hasExAccess: Boolean) {
    val container = if (loggedIn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (loggedIn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Surface(shape = MaterialTheme.shapes.medium, color = container, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                imageVector = if (loggedIn) Icons.Filled.CheckCircle else Icons.Outlined.AccountCircle,
                contentDescription = null,
                tint = content
            )
            Column {
                Text(stringResource(if (loggedIn) R.string.settings_login_state_yes else R.string.settings_login_state_no), style = MaterialTheme.typography.titleMedium, color = content)
                if (loggedIn && username.isNotBlank()) Text(stringResource(R.string.settings_logged_as, username), style = MaterialTheme.typography.bodySmall, color = content)
                if (loggedIn) Text(stringResource(if (hasExAccess) R.string.settings_exhentai_access_yes else R.string.settings_exhentai_access_no), style = MaterialTheme.typography.bodySmall, color = content)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
}

@Composable
private fun Supporting(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}

@Composable
private fun SettingSwitch(label: Int, checked: Boolean, onChecked: (Boolean) -> Unit) {
    SettingSwitch(label = label, subtitle = null, checked = checked, onChecked = onChecked)
}

@Composable
private fun SettingSwitch(label: Int, subtitle: Int?, checked: Boolean, onChecked: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(label)) },
        supportingContent = subtitle?.let { { Text(stringResource(it)) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChecked) },
        colors = settingsRowColors()
    )
}

@Composable
private fun SliderBlock(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, steps: Int = 0, enabled: Boolean = true) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        AccentSlider(value = value, onValueChange = onChange, valueRange = range, steps = steps, enabled = enabled)
    }
}

@Composable
private fun <T> RadioChoice(values: List<T>, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String) {
    Column {
        values.forEach { value ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = value == selected, onClick = { onSelect(value) }, role = Role.RadioButton).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label(value), modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_confirm_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cd_close)) } }
    )
}

@Composable
private fun AboutLinkCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = stringResource(R.string.cd_open_browser)) },
        modifier = Modifier.clickable(onClick = onClick),
        colors = settingsRowColors()
    )
}
