package com.buddyapps.ehreader.domain.model

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
    UNKNOWN
}

data class DownloadedGallery(
    val gid: Long,
    val token: String,
    val title: String,
    val coverUrl: String,
    val category: EhCategory,
    val pageCount: Int,
    val downloadedPages: Int,
    val status: DownloadStatus,
    val errorMessage: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val sourceSite: SourceSite = SourceSite.E_HENTAI
)

data class LibraryGalleryItem(
    val gallery: GallerySummary,
    val isFavorite: Boolean,
    val lastReadPage: Int,
    val lastReadAt: Long,
    val downloadStatus: DownloadStatus?,
    val downloadedPages: Int
)

data class LoginStatus(
    val isLoggedIn: Boolean = false,
    val memberId: String = "",
    val hasExHentaiAccess: Boolean = false,
    val username: String = ""
)

data class AppSettings(
    val sourceSite: SourceSite = SourceSite.E_HENTAI,
    val galleryListLayout: GalleryListLayout = GalleryListLayout.EXTENDED,
    val themeFlavor: ThemeFlavor = ThemeFlavor.DYNAMIC,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val imageQuality: ImageQuality = ImageQuality.STANDARD,
    val readingMode: ReadingMode = ReadingMode.HORIZONTAL,
    val showGalleryPagePreviews: Boolean = false,
    val readerBrightness: Float = -1f,
    val imageSaturation: Float = 1f,
    val imageContrast: Float = 1f,
    val autoScrollSeconds: Int = 0,
    val lockRotation: Boolean = false,
    val notifyDownloadComplete: Boolean = true,
    val notifyDownloadFailure: Boolean = true,
    val notifyUpdates: Boolean = false,
    val interfaceLanguage: String = "system",
    val diskCacheSizeMb: Int = 256
)
