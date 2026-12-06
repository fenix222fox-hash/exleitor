package com.buddyapps.ehreader.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "galleries", indices = [Index(value = ["isFavorite", "favoritedAt"]), Index(value = ["lastReadAt"])])
data class GalleryEntity(
    @PrimaryKey val gid: Long,
    val token: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String,
    val category: String,
    val uploader: String,
    val rating: Float,
    val pageCount: Int,
    val postedAt: String,
    val language: String,
    val fileSize: String,
    val sourceSite: String,
    val isFavorite: Boolean = false,
    val favoritedAt: Long = 0L,
    val lastReadPage: Int = 1,
    val lastReadAt: Long = 0L
)

@Entity(tableName = "downloads", indices = [Index(value = ["updatedAt"])])
data class DownloadEntity(
    @PrimaryKey val gid: Long,
    val token: String,
    val title: String,
    val coverUrl: String,
    val category: String,
    val pageCount: Int,
    val downloadedPages: Int,
    val status: String,
    val errorMessage: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val sourceSite: String = "E_HENTAI"
)

@Entity(
    tableName = "downloaded_pages",
    primaryKeys = ["gid", "pageNumber"],
    indices = [Index(value = ["gid"])],
    foreignKeys = [ForeignKey(
        entity = DownloadEntity::class,
        parentColumns = ["gid"],
        childColumns = ["gid"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class DownloadedPageEntity(
    val gid: Long,
    val pageNumber: Int,
    val localPath: String,
    val viewerUrl: String,
    val imageToken: String
)
