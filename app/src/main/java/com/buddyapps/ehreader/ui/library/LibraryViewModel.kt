package com.buddyapps.ehreader.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.download.DownloadManagerRepository
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.domain.model.DownloadedGallery
import com.buddyapps.ehreader.domain.model.GallerySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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

    // One-shot error messages, shown as a snackbar by LibraryScreen — the same
    // pattern GalleryDetailViewModel/GalleryDetailScreen already use. Without
    // this, an exception in any action below is uncaught in viewModelScope and
    // crashes the app (H1).
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    fun resumeDownload(gid: Long) {
        viewModelScope.launch {
            try {
                downloadManager.resumeById(gid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    fun pauseDownload(gid: Long) {
        viewModelScope.launch {
            try {
                downloadManager.pauseDownload(gid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    fun deleteDownload(gid: Long) {
        viewModelScope.launch {
            try {
                downloadManager.cancelAndDelete(gid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    fun deleteSelected(tab: Int, ids: Set<Long>) {
        viewModelScope.launch {
            try {
                when (tab) {
                    0 -> ids.forEach { library.removeFavorite(it) }
                    1 -> ids.forEach { library.removeFromHistory(it) }
                    else -> ids.forEach { downloadManager.cancelAndDelete(it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_action_failed)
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
