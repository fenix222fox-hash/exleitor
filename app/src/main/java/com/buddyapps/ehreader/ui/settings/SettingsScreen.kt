package com.buddyapps.ehreader.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.foundation.clickable
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.asPaddingValues
import android.content.Intent
import android.net.Uri
import android.Manifest
import android.os.Build
import androidx.core.content.ContextCompat
import android.app.Activity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import com.buddyapps.ehreader.BuildConfig
import com.buddyapps.ehreader.ui.common.displayLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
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

    LaunchedEffect(Unit) { viewModel.refreshStorage() }

    val snackbarHostState = remember { SnackbarHostState() }
    val settingsListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(selectedCategory) { settingsListState.scrollToItem(0) }
    val messageText = message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        if (!messageText.isNullOrBlank()) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            state = settingsListState,
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val categories = listOf(
                        Triple(0, R.string.settings_login_title, Icons.Filled.Person),
                        Triple(4, R.string.settings_catalog_title, Icons.Filled.Category),
                        Triple(1, R.string.settings_mode_title, Icons.Filled.Palette),
                        Triple(2, R.string.settings_reading_title, Icons.AutoMirrored.Filled.MenuBook),
                        Triple(3, R.string.settings_category_downloads, Icons.Filled.Storage),
                        Triple(5, R.string.settings_about_title, Icons.Filled.Info)
                    )
                    categories.forEach { (categoryIndex, label, icon) ->
                        FilterChip(
                            selected = selectedCategory == categoryIndex,
                            onClick = { selectedCategory = categoryIndex },
                            leadingIcon = { Icon(imageVector = icon, contentDescription = null) },
                            label = { Text(stringResource(label), maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (selectedCategory == 0) {
                item {
                SectionTitle(stringResource(R.string.settings_login_title))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(stringResource(R.string.settings_login_web_instructions), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(
                                if (loginStatus.isLoggedIn) R.string.settings_login_state_yes else R.string.settings_login_state_no
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (loginStatus.isLoggedIn) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (loginStatus.username.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.settings_logged_as, loginStatus.username),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (loginStatus.isLoggedIn) {
                            val expiresAt = sessionExpiration ?: Long.MAX_VALUE
                            if (expiresAt - System.currentTimeMillis() < 7L * 24L * 60L * 60L * 1000L) {
                                Text(stringResource(R.string.settings_session_expiring), color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = viewModel::renewSession, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.settings_session_renew)) }
                            }
                            Text(
                                text = stringResource(
                                    if (loginStatus.hasExHentaiAccess) {
                                        R.string.settings_exhentai_access_yes
                                    } else {
                                        R.string.settings_exhentai_access_no
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!loginError.isNullOrBlank()) {
                            Text(
                                text = loginError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = viewModel::startWebLogin,
                            enabled = !isLoggingIn,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            if (isLoggingIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.heightIn(min = 24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(stringResource(R.string.settings_login))
                            }
                        }
                        if (loginStatus.isLoggedIn) {
                            OutlinedButton(
                                onClick = viewModel::logout,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.settings_logout))
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_age_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            }

            if (selectedCategory == 4) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle(stringResource(R.string.settings_site_title))
                            SingleChoiceRow(
                                values = SourceSite.entries,
                                selected = settings.sourceSite,
                                onSelect = viewModel::setSourceSite,
                                label = { it.displayLabel() }
                            )
                            Text(stringResource(R.string.settings_site_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SectionTitle(stringResource(R.string.settings_gallery_layout_title))
                            SingleChoiceRow(
                                values = GalleryListLayout.entries,
                                selected = settings.galleryListLayout,
                                onSelect = viewModel::setGalleryListLayout,
                                label = { it.displayLabel() }
                            )
                            Text(stringResource(R.string.settings_gallery_layout_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (selectedCategory == 1) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle(stringResource(R.string.settings_mode_title))
                            SingleChoiceRow(
                                values = ThemeMode.entries,
                                selected = settings.themeMode,
                                onSelect = viewModel::setThemeMode,
                                label = { it.displayLabel() }
                            )
                            SectionTitle(stringResource(R.string.settings_theme_title))
                            SingleChoiceRow(
                                values = ThemeFlavor.entries,
                                selected = settings.themeFlavor,
                                onSelect = viewModel::setThemeFlavor,
                                label = { it.displayLabel() }
                            )
                            SectionTitle(stringResource(R.string.settings_interface_language_title))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("system" to R.string.settings_interface_system, "pt-BR" to R.string.language_portuguese, "en" to R.string.settings_interface_english).forEach { (code, label) ->
                                    FilterChip(
                                        selected = settings.interfaceLanguage == code,
                                        onClick = { viewModel.setInterfaceLanguage(code); (context as? Activity)?.recreate() },
                                        label = { Text(stringResource(label)) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedCategory == 2) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(stringResource(R.string.settings_quality_title))
                            SingleChoiceRow(
                                values = ImageQuality.entries,
                                selected = settings.imageQuality,
                                onSelect = viewModel::setImageQuality,
                                label = { it.displayLabel() }
                            )
                            SectionTitle(stringResource(R.string.settings_reading_title))
                            SingleChoiceRow(values = ReadingMode.entries, selected = settings.readingMode, onSelect = viewModel::setReadingMode, label = { it.displayLabel() })
                            SettingSwitch(R.string.settings_gallery_previews, settings.showGalleryPagePreviews, viewModel::setShowGalleryPagePreviews)
                            Text(
                                text = if (settings.readerBrightness == -1f) stringResource(R.string.settings_brightness_system)
                                else stringResource(R.string.settings_brightness_value, (settings.readerBrightness * 100).toInt()),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(value = settings.readerBrightness, onValueChange = viewModel::setReaderBrightness, valueRange = -1f..1f)
                            Text(stringResource(R.string.settings_saturation, settings.imageSaturation), style = MaterialTheme.typography.bodyMedium)
                            Slider(value = settings.imageSaturation, onValueChange = viewModel::setImageSaturation, valueRange = 0f..2f)
                            Text(stringResource(R.string.settings_contrast, settings.imageContrast), style = MaterialTheme.typography.bodyMedium)
                            Slider(value = settings.imageContrast, onValueChange = viewModel::setImageContrast, valueRange = 0.5f..1.5f)
                            Text(stringResource(R.string.settings_autoscroll, settings.autoScrollSeconds), style = MaterialTheme.typography.bodyMedium)
                            Slider(value = settings.autoScrollSeconds.toFloat(), onValueChange = { viewModel.setAutoScrollSeconds(it.toInt()) }, valueRange = 0f..60f, steps = 11)
                            SettingSwitch(R.string.settings_rotation_lock, settings.lockRotation, viewModel::setRotationLock)
                            SectionTitle(stringResource(R.string.settings_disk_cache_title))
                            Text(stringResource(R.string.settings_disk_cache_desc, settings.diskCacheSizeMb), style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = settings.diskCacheSizeMb.toFloat(),
                                onValueChange = { viewModel.setDiskCacheSizeMb(it.toInt()) },
                                valueRange = 64f..2048f,
                                steps = 31
                            )
                        }
                    }
                }
            }

            if (selectedCategory == 3) {
                item {
                    SectionTitle(stringResource(R.string.settings_category_downloads))
                    // ---- Pasta de downloads ----
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_download_folder_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (customDownloadFolder.isNullOrBlank()) R.string.settings_download_folder_default
                                    else R.string.settings_download_folder_custom
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { folderPicker.launch(null) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.settings_download_folder_choose))
                            }
                            if (!customDownloadFolder.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { viewModel.setCustomDownloadFolder(null) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.settings_download_folder_reset))
                                }
                            }
                        }
                    }
                    // ---- Armazenamento ----
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_storage_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_storage_size, storageBytes / (1024f * 1024f)),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = stringResource(R.string.settings_storage_available, availableBytes / (1024f * 1024f)),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (availableBytes < 512L * 1024L * 1024L) {
                                Text(stringResource(R.string.settings_storage_low), color = MaterialTheme.colorScheme.error)
                            }
                            OutlinedButton(
                                onClick = viewModel::clearOldDownloads,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.settings_storage_clear_old))
                            }
                            OutlinedButton(
                                onClick = viewModel::clearImageCache,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.settings_cache_clear))
                            }
                        }
                    }
                    // ---- Notificações ----
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_notifications_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SettingSwitch(R.string.settings_notify_complete, settings.notifyDownloadComplete, viewModel::setNotifyComplete)
                            SettingSwitch(R.string.settings_notify_failure, settings.notifyDownloadFailure, viewModel::setNotifyFailure)
                            SettingSwitch(R.string.settings_notify_updates, settings.notifyUpdates) { enabled ->
                                if (!enabled) viewModel.setNotifyUpdates(false)
                                else if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    viewModel.setNotifyUpdates(true)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }
                    }
                    // ---- Backup e restauração ----
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_backup_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(stringResource(R.string.settings_backup_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = { exportPicker.launch("exleitor-backup.json") },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.settings_backup_export))
                            }
                            OutlinedButton(
                                onClick = { importPicker.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.settings_backup_import))
                            }
                        }
                    }
                }
            }

            if (selectedCategory == 3 && BuildConfig.BETA_DIAGNOSTICS) {
                item {
                    SectionTitle(stringResource(R.string.settings_diagnostics_title))
                    Text(stringResource(R.string.settings_diagnostics_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { diagnosticsPicker.launch("exleitor-beta-logs.txt") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.settings_diagnostics_export))
                    }
                }
            }

            if (selectedCategory == 5) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                            Text(stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.settings_about_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AboutLinkCard(
                                title = stringResource(R.string.settings_about_project),
                                url = PROJECT_GITHUB_URL,
                                onClick = { openExternalLink(context, PROJECT_GITHUB_URL) }
                            )
                            AboutLinkCard(
                                title = stringResource(R.string.settings_about_profile),
                                url = PROFILE_GITHUB_URL,
                                onClick = { openExternalLink(context, PROFILE_GITHUB_URL) }
                            )
                        }
                    }
                }
            }


        }
    }

    if (isWebLoginOpen) {
        Dialog(
            onDismissRequest = viewModel::cancelWebLogin,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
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
                    LoginWebView(modifier = Modifier.weight(1f).fillMaxWidth())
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

private fun openExternalLink(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
private fun AboutLinkCard(title: String, url: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingSwitch(label: Int, checked: Boolean, onChecked: (Boolean) -> Unit) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(stringResource(label)) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChecked) }
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun <T : Enum<T>> SingleChoiceRow(
    values: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        values.forEach { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label(value)) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
    }
}
