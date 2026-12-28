package com.buddyapps.ehreader.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query("SELECT * FROM galleries WHERE isFavorite = 1 ORDER BY favoritedAt DESC LIMIT 500")
    fun observeFavorites(): Flow<List<GalleryEntity>>

    @Query("SELECT * FROM galleries WHERE lastReadAt > 0 ORDER BY lastReadAt DESC LIMIT 500")
    fun observeHistory(): Flow<List<GalleryEntity>>

    @Query("SELECT * FROM galleries WHERE gid = :gid LIMIT 1")
    fun observeGallery(gid: Long): Flow<GalleryEntity?>

    @Query("SELECT * FROM galleries WHERE gid = :gid LIMIT 1")
    suspend fun getGallery(gid: Long): GalleryEntity?

    @Query("SELECT * FROM galleries ORDER BY gid ASC")
    suspend fun getAllGalleries(): List<GalleryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGalleryIfMissing(entity: GalleryEntity): Long

    @Transaction
    suspend fun toggleFavoriteAtomically(entity: GalleryEntity, timestamp: Long): Boolean {
        val existing = getGallery(entity.gid)
        val favorite = !(existing?.isFavorite ?: false)
        insertGalleryIfMissing(entity)
        updateFavorite(entity.gid, favorite, if (favorite) timestamp else 0L)
        return favorite
    }

    @Transaction
    suspend fun saveProgressAtomically(entity: GalleryEntity, page: Int, timestamp: Long) {
        insertGalleryIfMissing(entity)
        updateReadingProgress(entity.gid, page, timestamp)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGalleriesIfMissing(entities: List<GalleryEntity>): List<Long>

    @Update
    suspend fun updateGalleries(entities: List<GalleryEntity>)

    @Transaction
    suspend fun upsertGalleries(entities: List<GalleryEntity>) {
        insertGalleriesIfMissing(entities)
        updateGalleries(entities)
    }

    @Query("UPDATE galleries SET isFavorite = :favorite, favoritedAt = :timestamp WHERE gid = :gid")
    suspend fun updateFavorite(gid: Long, favorite: Boolean, timestamp: Long)

    @Query("UPDATE galleries SET lastReadPage = :page, lastReadAt = :timestamp WHERE gid = :gid")
    suspend fun updateReadingProgress(gid: Long, page: Int, timestamp: Long)

    @Query("UPDATE galleries SET lastReadAt = 0 WHERE gid = :gid")
    suspend fun clearReadingHistory(gid: Long)

    @Query("DELETE FROM galleries WHERE gid = :gid AND isFavorite = 0 AND lastReadAt = 0 AND NOT EXISTS (SELECT 1 FROM downloads WHERE downloads.gid = galleries.gid)")
    suspend fun deleteGalleryIfUnreferenced(gid: Long)

    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads ORDER BY updatedAt ASC")
    suspend fun getDownloadsOldestFirst(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE gid = :gid LIMIT 1")
    fun observeDownload(gid: Long): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE gid = :gid LIMIT 1")
    suspend fun getDownload(gid: Long): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDownloadIfMissing(entity: DownloadEntity): Long

    @Update
    suspend fun updateDownload(entity: DownloadEntity)

    // Nunca usar REPLACE aqui: o SQLite deleta a linha conflitante antes de
    // inserir, e a FK downloaded_pages -> downloads ON DELETE CASCADE apagaria
    // os registros das páginas já baixadas ao re-enfileirar um download.
    @Transaction
    suspend fun upsertDownload(entity: DownloadEntity) {
        insertDownloadIfMissing(entity)
        updateDownload(entity)
    }

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE gid = :gid")
    suspend fun setDownloadStatus(gid: Long, status: String, errorMessage: String?, updatedAt: Long): Int

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE gid = :gid AND status NOT IN ('COMPLETED', 'FAILED')")
    suspend fun setDownloadStatusIfActive(gid: Long, status: String, errorMessage: String?, updatedAt: Long): Int

    @Query("UPDATE downloads SET status = 'QUEUED', errorMessage = NULL, updatedAt = :updatedAt WHERE gid = :gid AND status != 'COMPLETED'")
    suspend fun markDownloadQueued(gid: Long, updatedAt: Long): Int

    suspend fun updateDownloadStatus(gid: Long, status: String, errorMessage: String?, updatedAt: Long) {
        check(setDownloadStatus(gid, status, errorMessage, updatedAt) == 1) {
            "Download row $gid no longer exists"
        }
    }

    @Query("UPDATE downloads SET downloadedPages = :downloadedPages, pageCount = :pageCount, updatedAt = :updatedAt WHERE gid = :gid")
    suspend fun updateDownloadProgress(gid: Long, downloadedPages: Int, pageCount: Int, updatedAt: Long)

    @Query("DELETE FROM downloads WHERE gid = :gid")
    suspend fun deleteDownload(gid: Long): Int

    @Transaction
    suspend fun deleteDownloadRecordsAtomically(gid: Long) {
        deleteDownloadedPages(gid)
        deleteDownload(gid)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadedPage(page: DownloadedPageEntity)

    @Query("SELECT * FROM downloaded_pages WHERE gid = :gid ORDER BY pageNumber ASC")
    suspend fun getDownloadedPages(gid: Long): List<DownloadedPageEntity>

    @Query("SELECT * FROM downloaded_pages WHERE gid = :gid AND pageNumber = :pageNumber LIMIT 1")
    suspend fun getDownloadedPage(gid: Long, pageNumber: Int): DownloadedPageEntity?

    @Query("SELECT * FROM downloaded_pages ORDER BY gid ASC, pageNumber ASC")
    suspend fun getAllDownloadedPages(): List<DownloadedPageEntity>

    @Query("UPDATE downloaded_pages SET localPath = :localPath WHERE gid = :gid AND pageNumber = :pageNumber")
    suspend fun updatePageLocalPath(gid: Long, pageNumber: Int, localPath: String)

    @Query("DELETE FROM downloaded_pages WHERE gid = :gid")
    suspend fun deleteDownloadedPages(gid: Long)
}
