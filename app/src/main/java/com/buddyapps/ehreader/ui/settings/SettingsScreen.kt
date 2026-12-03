package com.buddyapps.ehreader.ui.settings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import com.buddyapps.ehreader.ui.common.displayLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customDownloadFolder by viewModel.customDownloadFolder.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setCustomDownloadFolder(uri.toString())
        }
    }
    val loginStatus by viewModel.loginStatus.collectAsStateWithLifecycle()
    val isWebLoginOpen by viewModel.isWebLoginOpen.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val isLoggingIn by viewModel.isLoggingIn.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        if (!messageText.isNullOrBlank()) snackbarHostState.showSnackbar(messageText)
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
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
                        if (isWebLoginOpen) {
                            LoginWebView()
                            OutlinedButton(
                                onClick = { viewModel.completeWebLogin(readLoginCookiesFromWebView()) },
                                enabled = !isLoggingIn,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(stringResource(R.string.settings_login_verify)) }
                            OutlinedButton(
                                onClick = viewModel::cancelWebLogin,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(stringResource(R.string.settings_login_cancel)) }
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

            item {
                SectionTitle(stringResource(R.string.settings_site_title))
                SingleChoiceRow(
                    values = SourceSite.entries,
                    selected = settings.sourceSite,
                    onSelect = viewModel::setSourceSite,
                    label = { it.displayLabel() }
                )
                Text(
                    text = stringResource(R.string.settings_site_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            item {
                SectionTitle(stringResource(R.string.settings_download_folder_title))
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

            item {
                SectionTitle(stringResource(R.string.settings_theme_title))
                SingleChoiceRow(
                    values = ThemeFlavor.entries,
                    selected = settings.themeFlavor,
                    onSelect = viewModel::setThemeFlavor,
                    label = { it.displayLabel() }
                )
            }

            item {
                SectionTitle(stringResource(R.string.settings_mode_title))
                SingleChoiceRow(
                    values = ThemeMode.entries,
                    selected = settings.themeMode,
                    onSelect = viewModel::setThemeMode,
                    label = { it.displayLabel() }
                )
            }

            item {
                SectionTitle(stringResource(R.string.settings_quality_title))
                SingleChoiceRow(
                    values = ImageQuality.entries,
                    selected = settings.imageQuality,
                    onSelect = viewModel::setImageQuality,
                    label = { it.displayLabel() }
                )
            }

            item {
                SectionTitle(stringResource(R.string.settings_reading_title))
                SingleChoiceRow(
                    values = ReadingMode.entries,
                    selected = settings.readingMode,
                    onSelect = viewModel::setReadingMode,
                    label = { it.displayLabel() }
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun <T : Enum<T>> SingleChoiceRow(
    values: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        values.forEach { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label(value)) },
                modifier = Modifier.heightIn(min = 48.dp).weight(1f)
            )
        }
    }
}
