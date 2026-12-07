package com.buddyapps.ehreader.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.data.download.DownloadManagerRepository
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.domain.model.DownloadedGallery
import com.buddyapps.ehreader.domain.model.GallerySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FavoriteEntry(
    val gallery: GallerySummary,
    val lastReadPage: Int
)

data class LibraryUiState(
    val favorites: List<FavoriteEntry> = emptyList(),
    val history: List<FavoriteEntry> = emptyList(),
    val downloads: List<DownloadedGallery> = emptyList()
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val downloadManager: DownloadManagerRepository
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = combine(
        library.observeFavorites(),
        library.observeHistory(),
        library.observeDownloads()
    ) { favorites, history, downloads ->
        val progressByGid = history.associate { it.first.gid to it.second }
        LibraryUiState(
            favorites = favorites.map { gallery ->
                FavoriteEntry(gallery, progressByGid[gallery.gid] ?: 1)
            },
            history = history.map { (gallery, page) -> FavoriteEntry(gallery, page) },
            downloads = downloads
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun resumeDownload(gid: Long) {
        viewModelScope.launch { downloadManager.resumeById(gid) }
    }

    fun pauseDownload(gid: Long) {
        viewModelScope.launch { downloadManager.pauseDownload(gid) }
    }

    fun deleteDownload(gid: Long) {
        viewModelScope.launch { downloadManager.cancelAndDelete(gid) }
    }

    fun deleteSelected(tab: Int, ids: Set<Long>) {
        viewModelScope.launch {
            when (tab) {
                0 -> ids.forEach { library.removeFavorite(it) }
                1 -> ids.forEach { library.removeFromHistory(it) }
                else -> ids.forEach { downloadManager.cancelAndDelete(it) }
            }
        }
    }

    fun exportToCbz(gid: Long) {
        viewModelScope.launch {
            library.exportToCbz(gid)?.let { cbz ->
                // Notificar via UI? Por enquanto apenas salva o arquivo
            }
        }
    }
}
