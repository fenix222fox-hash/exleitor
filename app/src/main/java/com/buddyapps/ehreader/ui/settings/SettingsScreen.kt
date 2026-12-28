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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.buddyapps.ehreader.ui.common.displayLabel

private enum class SettingsSection { HOME, ACCOUNT, CATALOG, APPEARANCE, READER, DOWNLOADS, ABOUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var section by rememberSaveable { mutableStateOf(SettingsSection.HOME) }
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                SettingsSection.HOME -> {
                    item {
                        SettingsGroup {
                            SettingsNavRow(Icons.Filled.Person, R.string.settings_login_title, if (loginStatus.isLoggedIn) R.string.settings_login_state_yes else R.string.settings_login_state_no) { section = SettingsSection.ACCOUNT }
                            SettingsNavRow(Icons.Filled.Category, R.string.settings_catalog_title, R.string.settings_catalog_subtitle) { section = SettingsSection.CATALOG }
                            SettingsNavRow(Icons.Filled.Palette, R.string.settings_mode_title, R.string.settings_appearance_subtitle) { section = SettingsSection.APPEARANCE }
                            SettingsNavRow(Icons.AutoMirrored.Filled.MenuBook, R.string.settings_reading_title, R.string.settings_reader_subtitle) { section = SettingsSection.READER }
                            SettingsNavRow(Icons.Filled.Storage, R.string.settings_category_downloads, R.string.settings_downloads_subtitle) { section = SettingsSection.DOWNLOADS }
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
                        Text(stringResource(R.string.settings_login_web_instructions), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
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
                            modifier = Modifier.clickable { languageDialog = true }
                        )
                    }
                }
                SettingsSection.READER -> item {
                    SettingsGroup {
                        SectionLabel(stringResource(R.string.settings_quality_title))
                        AccentSegmentedChoice(ImageQuality.entries, settings.imageQuality, viewModel::setImageQuality, { it.displayLabel() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        SectionLabel(stringResource(R.string.settings_reading_mode_title))
                        AccentSegmentedChoice(ReadingMode.entries, settings.readingMode, viewModel::setReadingMode, { it.displayLabel() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        SettingSwitch(R.string.settings_gallery_previews, settings.showGalleryPagePreviews, viewModel::setShowGalleryPagePreviews)
                        SliderBlock(
                            label = if (settings.readerBrightness == -1f) stringResource(R.string.settings_brightness_system) else stringResource(R.string.settings_brightness_value, (settings.readerBrightness * 100).toInt()),
                            value = settings.readerBrightness,
                            range = -1f..1f,
                            onChange = viewModel::setReaderBrightness
                        )
                        SliderBlock(stringResource(R.string.settings_saturation, settings.imageSaturation), settings.imageSaturation, 0f..2f, viewModel::setImageSaturation)
                        SliderBlock(stringResource(R.string.settings_contrast, settings.imageContrast), settings.imageContrast, 0.5f..1.5f, viewModel::setImageContrast)
                        SliderBlock(stringResource(R.string.settings_autoscroll, settings.autoScrollSeconds), settings.autoScrollSeconds.toFloat(), 0f..60f, { viewModel.setAutoScrollSeconds(it.toInt()) }, steps = 11)
                        SettingSwitch(R.string.settings_rotation_lock, settings.lockRotation, viewModel::setRotationLock)
                        SectionLabel(stringResource(R.string.settings_disk_cache_title))
                        SliderBlock(stringResource(R.string.settings_disk_cache_desc, settings.diskCacheSizeMb), settings.diskCacheSizeMb.toFloat(), 64f..2048f, { viewModel.setDiskCacheSizeMb(it.toInt()) }, steps = 31)
                    }
                }
                SettingsSection.DOWNLOADS -> {
                    item {
                        SettingsGroup {
                            SectionLabel(stringResource(R.string.settings_download_folder_title))
                            Supporting(stringResource(if (customDownloadFolder.isNullOrBlank()) R.string.settings_download_folder_default else R.string.settings_download_folder_custom))
                            Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_download_folder_choose))
                            }
                            if (!customDownloadFolder.isNullOrBlank()) {
                                OutlinedButton(onClick = { viewModel.setCustomDownloadFolder(null) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.settings_download_folder_reset))
                                }
                            }
                        }
                    }
                    item {
                        SettingsGroup {
                            SectionLabel(stringResource(R.string.settings_storage_title))
                            Supporting(stringResource(R.string.settings_storage_size, storageBytes / (1024f * 1024f)))
                            Supporting(stringResource(R.string.settings_storage_available, availableBytes / (1024f * 1024f)))
                            if (availableBytes < 512L * 1024L * 1024L) {
                                Text(stringResource(R.string.settings_storage_low), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            OutlinedButton(onClick = viewModel::clearOldDownloads, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_storage_clear_old))
                            }
                            OutlinedButton(onClick = viewModel::clearImageCache, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_cache_clear))
                            }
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
                            Button(onClick = { exportPicker.launch("exleitor-backup.json") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_backup_export))
                            }
                            OutlinedButton(onClick = { importPicker.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.settings_backup_import))
                            }
                        }
                    }
                    if (BuildConfig.BETA_DIAGNOSTICS) {
                        item {
                            SettingsGroup {
                                SectionLabel(stringResource(R.string.settings_diagnostics_title))
                                Supporting(stringResource(R.string.settings_diagnostics_desc))
                                Button(onClick = { diagnosticsPicker.launch("exleitor-beta-logs.txt") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.settings_diagnostics_export))
                                }
                            }
                        }
                    }
                }
                SettingsSection.ABOUT -> item {
                    SettingsGroup {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        Text(stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
                        Supporting(stringResource(R.string.settings_about_description))
                        AboutLinkCard(stringResource(R.string.settings_about_project), PROJECT_GITHUB_URL) { openExternalLink(context, PROJECT_GITHUB_URL) }
                        AboutLinkCard(stringResource(R.string.settings_about_profile), PROFILE_GITHUB_URL) { openExternalLink(context, PROFILE_GITHUB_URL) }
                    }
                }
            }
        }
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
private fun SettingsGroup(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        modifier = Modifier.clickable(onClick = onClick)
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
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun SettingSwitch(label: Int, checked: Boolean, onChecked: (Boolean) -> Unit) {
    ListItem(headlineContent = { Text(stringResource(label)) }, trailingContent = { Switch(checked = checked, onCheckedChange = onChecked) })
}

@Composable
private fun SliderBlock(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, steps: Int = 0) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
private fun <T> RadioChoice(values: List<T>, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String) {
    Column {
        values.forEach { value ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = value == selected, onClick = { onSelect(value) }, role = Role.RadioButton).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label(value), modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun AboutLinkCard(title: String, url: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(url, color = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.Filled.OpenInBrowser, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
