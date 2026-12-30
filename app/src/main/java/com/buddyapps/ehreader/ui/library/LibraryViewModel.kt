package com.buddyapps.ehreader.ui.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.download.DownloadManagerRepository
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.domain.model.DownloadedGallery
import com.buddyapps.ehreader.domain.model.GallerySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
    @ApplicationContext private val context: Context,
    private val library: LibraryRepository,
    private val downloadManager: DownloadManagerRepository,
    private val source: com.buddyapps.ehreader.domain.source.HentaiSource,
    private val authRepository: com.buddyapps.ehreader.data.network.AuthRepository
) : ViewModel() {
    private val _accountFavorites = MutableStateFlow<List<GallerySummary>>(emptyList())
    val accountFavorites: StateFlow<List<GallerySummary>> = _accountFavorites.asStateFlow()
    private val _favoriteFolders = MutableStateFlow<List<com.buddyapps.ehreader.domain.model.FavoriteFolder>>(emptyList())
    val favoriteFolders: StateFlow<List<com.buddyapps.ehreader.domain.model.FavoriteFolder>> = _favoriteFolders.asStateFlow()
    private val _accountLoading = MutableStateFlow(false)
    val accountLoading: StateFlow<Boolean> = _accountLoading.asStateFlow()
    private val _accountLoadingMore = MutableStateFlow(false)
    val accountLoadingMore: StateFlow<Boolean> = _accountLoadingMore.asStateFlow()
    private val _accountEndReached = MutableStateFlow(false)
    val accountEndReached: StateFlow<Boolean> = _accountEndReached.asStateFlow()
    private val _accountLoadMoreError = MutableStateFlow<String?>(null)
    val accountLoadMoreError: StateFlow<String?> = _accountLoadMoreError.asStateFlow()
    private var accountCursor: String? = null
    private var accountFolder: Int = 0
    val loggedIn: StateFlow<Boolean> = authRepository.loginStatus
        .combine(kotlinx.coroutines.flow.flowOf(Unit)) { status, _ -> status.isLoggedIn }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), authRepository.loginStatus.value.isLoggedIn)

    fun loadAccountFavorites(folder: Int) {
        accountFolder = folder
        accountCursor = null
        _accountEndReached.value = false
        _accountLoadMoreError.value = null
        viewModelScope.launch {
            _accountLoading.value = true
            try {
                if (_favoriteFolders.value.isEmpty()) {
                    _favoriteFolders.value = runCatching { source.favoriteFolders() }.getOrDefault(emptyList())
                }
                val result = source.favorites(folder)
                accountCursor = result.nextCursor
                _accountEndReached.value = !result.hasMore || result.nextCursor.isNullOrBlank()
                _accountFavorites.value = result.items
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_action_failed)
            } finally {
                _accountLoading.value = false
            }
        }
    }

    fun loadMoreAccountFavorites() {
        if (_accountLoadingMore.value || _accountLoading.value || _accountEndReached.value) return
        val cursor = accountCursor ?: return
        viewModelScope.launch {
            _accountLoadingMore.value = true
            _accountLoadMoreError.value = null
            try {
                val result = source.favorites(accountFolder, cursor)
                accountCursor = result.nextCursor
                _accountEndReached.value = !result.hasMore || result.nextCursor.isNullOrBlank()
                _accountFavorites.value = (_accountFavorites.value + result.items).distinctBy { it.gid }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _accountLoadMoreError.value = e.message ?: ""
            } finally {
                _accountLoadingMore.value = false
            }
        }
    }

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
                if (downloadManager.cancelAndDelete(gid).isNotEmpty()) {
                    _messages.tryEmit(R.string.msg_action_failed)
                }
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
                    else -> {
                        val failures = ids.flatMap { downloadManager.cancelAndDelete(it) }
                        if (failures.isNotEmpty()) _messages.tryEmit(R.string.msg_action_failed)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    data class CbzExportRequest(val gid: Long, val fileName: String)

    private val _cbzExportRequests = MutableSharedFlow<CbzExportRequest>(extraBufferCapacity = 4)
    val cbzExportRequests: SharedFlow<CbzExportRequest> = _cbzExportRequests.asSharedFlow()

    /** Valida completude antes de abrir o picker de destino (CreateDocument). */
    fun prepareCbzExport(gid: Long) {
        viewModelScope.launch {
            try {
                val info = library.cbzExportInfo(gid)
                _cbzExportRequests.tryEmit(CbzExportRequest(gid, info.fileName))
            } catch (e: CancellationException) {
                throw e
            } catch (_: LibraryRepository.CbzIncompleteException) {
                _messages.tryEmit(R.string.msg_cbz_incomplete)
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_cbz_failed)
            }
        }
    }

    fun exportCbzTo(gid: Long, uri: Uri) {
        viewModelScope.launch {
            try {
                val output = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IllegalStateException(context.getString(R.string.library_export_open_failed))
                output.use { library.exportToCbz(gid, it) }
                _messages.tryEmit(R.string.msg_cbz_exported)
            } catch (e: CancellationException) {
                throw e
            } catch (_: LibraryRepository.CbzIncompleteException) {
                _messages.tryEmit(R.string.msg_cbz_incomplete)
            } catch (_: Exception) {
                _messages.tryEmit(R.string.msg_cbz_failed)
            }
        }
    }
}
