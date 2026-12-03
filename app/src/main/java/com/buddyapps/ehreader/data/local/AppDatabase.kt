package com.buddyapps.ehreader.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        GalleryEntity::class,
        DownloadEntity::class,
        DownloadedPageEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
}
