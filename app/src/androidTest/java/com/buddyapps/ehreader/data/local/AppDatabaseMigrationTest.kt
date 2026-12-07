package com.buddyapps.ehreader.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddyapps.ehreader.di.DatabaseMigrations
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migration1To2RewritesDownloadPrefixLiterally() {
        val oldPrefix = "/data/data/com.example/files/downloads/"
        val newPrefix = "/storage/emulated/0/Android/data/com.example/files/Pictures/downloads/"
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL("INSERT INTO downloaded_pages(gid, pageNumber, localPath, viewerUrl, imageToken) VALUES(7, 1, ?, 'viewer', 'token')", arrayOf(oldPrefix + "7/page_0001.jpg"))
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB, 2, true, DatabaseMigrations.downloadsToPictures(oldPrefix, newPrefix)).use { db ->
            db.query("SELECT localPath FROM downloaded_pages WHERE gid = 7").use { cursor ->
                cursor.moveToFirst()
                assertEquals(newPrefix + "7/page_0001.jpg", cursor.getString(0))
            }
        }
    }

    @Test
    fun migration2To3CreatesExpectedIndexes() {
        helper.createDatabase(TEST_DB, 2).close()
        helper.runMigrationsAndValidate(TEST_DB, 3, true, DatabaseMigrations.addLibraryIndexes).use { db ->
            db.query("SELECT name FROM sqlite_master WHERE type='index'").use { cursor ->
                val names = buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
                assertEquals(true, "index_galleries_isFavorite_favoritedAt" in names)
                assertEquals(true, "index_galleries_lastReadAt" in names)
                assertEquals(true, "index_downloads_updatedAt" in names)
            }
        }
    }

    @Test
    fun migration3To4AddsForeignKeyAndDropsOrphans() {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL("INSERT INTO downloads(gid, token, title, coverUrl, category, pageCount, downloadedPages, status, errorMessage, updatedAt) VALUES(7, 't', 'title', '', 'MANGA', 1, 1, 'COMPLETED', NULL, 0)")
            execSQL("INSERT INTO downloaded_pages(gid, pageNumber, localPath, viewerUrl, imageToken) VALUES(7, 1, '/a.jpg', 'v', 'i')")
            execSQL("INSERT INTO downloaded_pages(gid, pageNumber, localPath, viewerUrl, imageToken) VALUES(99, 1, '/orphan.jpg', 'v', 'i')")
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB, 4, true, DatabaseMigrations.addDownloadedPagesForeignKey).use { db ->
            db.query("SELECT gid FROM downloaded_pages").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(7L, cursor.getLong(0))
            }
        }
    }

    @Test
    fun migration4To5AddsSourceSiteWithDefault() {
        helper.createDatabase(TEST_DB, 4).apply {
            execSQL("INSERT INTO downloads(gid, token, title, coverUrl, category, pageCount, downloadedPages, status, errorMessage, updatedAt) VALUES(7, 't', 'title', '', 'MANGA', 1, 0, 'QUEUED', NULL, 0)")
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB, 5, true, DatabaseMigrations.addDownloadSourceSite).use { db ->
            db.query("SELECT sourceSite FROM downloads WHERE gid = 7").use { cursor ->
                cursor.moveToFirst()
                assertEquals("E_HENTAI", cursor.getString(0))
            }
        }
    }

    @Test
    fun migration1To5FullChainValidates() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(
            TEST_DB, 5, true,
            DatabaseMigrations.downloadsToPictures("/old/", "/new/"),
            DatabaseMigrations.addLibraryIndexes,
            DatabaseMigrations.addDownloadedPagesForeignKey,
            DatabaseMigrations.addDownloadSourceSite
        ).close()
    }

    companion object {
        private const val TEST_DB = "migration-test"
    }
}
