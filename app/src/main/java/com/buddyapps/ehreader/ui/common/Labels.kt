package com.buddyapps.ehreader.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode

@Composable
fun EhCategory.displayLabel(): String = stringResource(
    when (this) {
        EhCategory.DOUJINSHI -> R.string.category_doujinshi
        EhCategory.MANGA -> R.string.category_manga
        EhCategory.ARTIST_CG -> R.string.category_artist_cg
        EhCategory.GAME_CG -> R.string.category_game_cg
        EhCategory.WESTERN -> R.string.category_western
        EhCategory.NON_H -> R.string.category_non_h
        EhCategory.IMAGE_SET -> R.string.category_image_set
        EhCategory.COSPLAY -> R.string.category_cosplay
        EhCategory.ASIAN_PORN -> R.string.category_asian_porn
        EhCategory.MISC -> R.string.category_misc
    }
)

@Composable
fun SourceSite.displayLabel(): String = stringResource(
    if (this == SourceSite.EX_HENTAI) R.string.settings_site_exhentai else R.string.settings_site_ehentai
)

@Composable
fun ThemeFlavor.displayLabel(): String = stringResource(
    if (this == ThemeFlavor.DYNAMIC) R.string.settings_theme_dynamic else R.string.settings_theme_static
)

@Composable
fun ThemeMode.displayLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_mode_system
        ThemeMode.LIGHT -> R.string.settings_mode_light
        ThemeMode.DARK -> R.string.settings_mode_dark
    }
)

@Composable
fun ImageQuality.displayLabel(): String = stringResource(
    when (this) {
        ImageQuality.DATA_SAVER -> R.string.quality_data_saver
        ImageQuality.STANDARD -> R.string.quality_standard
        ImageQuality.ORIGINAL -> R.string.quality_original
    }
)

@Composable
fun ReadingMode.displayLabel(): String = stringResource(
    when (this) {
        ReadingMode.VERTICAL -> R.string.reading_vertical
        ReadingMode.HORIZONTAL_RTL -> R.string.reading_rtl
        ReadingMode.HORIZONTAL -> R.string.reading_horizontal
    }
)

@Composable
fun DownloadStatus.displayLabel(): String = stringResource(
    when (this) {
        DownloadStatus.QUEUED -> R.string.download_queued
        DownloadStatus.DOWNLOADING -> R.string.downloading
        DownloadStatus.PAUSED -> R.string.download_paused
        DownloadStatus.COMPLETED -> R.string.download_completed
        DownloadStatus.FAILED -> R.string.download_failed
        DownloadStatus.CANCELLED -> R.string.download_cancelled
        DownloadStatus.UNKNOWN -> R.string.download_unknown
    }
)

@Composable
fun SourceError.displayMessage(): String = when (this) {
    SourceError.Offline -> stringResource(R.string.error_offline)
    SourceError.Timeout -> stringResource(R.string.error_timeout)
    is SourceError.ServiceUnavailable -> stringResource(R.string.error_service_unavailable, code)
    is SourceError.RateLimited -> stringResource(R.string.error_rate_limited)
    is SourceError.Blocked -> stringResource(R.string.error_blocked, detail.ifBlank { stringResource(R.string.error_blocked_detail) })
    SourceError.AuthRequired -> stringResource(R.string.error_auth_required)
    is SourceError.Unknown -> stringResource(R.string.error_unknown, detail.ifBlank { stringResource(R.string.error_unknown_detail) })
}

@Composable
fun GalleryListLayout.displayLabel(): String = stringResource(
    if (this == GalleryListLayout.EXTENDED) R.string.settings_gallery_layout_extended else R.string.settings_gallery_layout_compact
)

@Composable
fun String.displayLanguageLabel(): String = when (trim().lowercase()) {
    "english", "en" -> stringResource(R.string.language_english)
    "japanese", "ja" -> stringResource(R.string.language_japanese)
    "portuguese", "pt" -> stringResource(R.string.language_portuguese)
    "spanish", "es" -> stringResource(R.string.language_spanish)
    "chinese", "zh" -> stringResource(R.string.language_chinese)
    "korean", "ko" -> stringResource(R.string.language_korean)
    "french", "fr" -> stringResource(R.string.language_french)
    "german", "de" -> stringResource(R.string.language_german)
    else -> this
}
