package com.buddyapps.ehreader.di

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal object DatabaseMigrations {
    fun downloadsToPictures(oldPrefix: String, newPrefix: String): Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "UPDATE downloaded_pages SET localPath = ? || substr(localPath, length(?) + 1) " +
                    "WHERE substr(localPath, 1, length(?)) = ?",
                arrayOf(newPrefix, oldPrefix, oldPrefix, oldPrefix)
            )
        }
    }

    val addLibraryIndexes = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS index_galleries_isFavorite_favoritedAt ON galleries(isFavorite, favoritedAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_galleries_lastReadAt ON galleries(lastReadAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_downloads_updatedAt ON downloads(updatedAt)")
        }
    }

    val addDownloadedPagesForeignKey = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DELETE FROM downloaded_pages WHERE gid NOT IN (SELECT gid FROM downloads)")
            db.execSQL("CREATE TABLE downloaded_pages_new (gid INTEGER NOT NULL, pageNumber INTEGER NOT NULL, localPath TEXT NOT NULL, viewerUrl TEXT NOT NULL, imageToken TEXT NOT NULL, PRIMARY KEY(gid, pageNumber), FOREIGN KEY(gid) REFERENCES downloads(gid) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("INSERT INTO downloaded_pages_new(gid, pageNumber, localPath, viewerUrl, imageToken) SELECT gid, pageNumber, localPath, viewerUrl, imageToken FROM downloaded_pages")
            db.execSQL("DROP TABLE downloaded_pages")
            db.execSQL("ALTER TABLE downloaded_pages_new RENAME TO downloaded_pages")
            db.execSQL("CREATE INDEX index_downloaded_pages_gid ON downloaded_pages(gid)")
        }
    }

    val addDownloadSourceSite = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE downloads ADD COLUMN sourceSite TEXT NOT NULL DEFAULT 'E_HENTAI'")
            // Backfill da origem registrada na galeria, quando disponível, para
            // não atribuir E_HENTAI a downloads de EX_HENTAI já existentes.
            db.execSQL(
                """
                UPDATE downloads SET sourceSite = (
                    SELECT g.sourceSite FROM galleries g WHERE g.gid = downloads.gid
                )
                WHERE EXISTS (
                    SELECT 1 FROM galleries g WHERE g.gid = downloads.gid AND g.sourceSite IS NOT NULL
                )
                """.trimIndent()
            )
        }
    }
}
