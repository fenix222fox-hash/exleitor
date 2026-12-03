package com.buddyapps.ehreader.di

import android.content.Context
import android.os.Environment
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.buddyapps.ehreader.data.local.AppDatabase
import com.buddyapps.ehreader.data.local.LibraryDao
import com.buddyapps.ehreader.data.network.PersistentCookieJar
import com.buddyapps.ehreader.data.network.RequestCoordinator
import com.buddyapps.ehreader.data.parser.EHentaiParser
import com.buddyapps.ehreader.data.source.EHentaiSource
import com.buddyapps.ehreader.domain.source.HentaiSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkAndDatabaseModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(
        cookieJar: PersistentCookieJar
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val reqBuilder = original.newBuilder()
                if (original.header("User-Agent").isNullOrBlank()) {
                    reqBuilder.header("User-Agent", RequestCoordinator.REALISTIC_USER_AGENT)
                }
                if (original.header("Referer").isNullOrBlank()) {
                    val host = original.url.host
                    if (host.contains("exhentai")) {
                        reqBuilder.header("Referer", "https://exhentai.org/")
                    } else {
                        reqBuilder.header("Referer", "https://e-hentai.org/")
                    }
                }
                chain.proceed(reqBuilder.build())
            }
            .build()
    }

    @Provides
    @Singleton
    fun provideEHentaiParser(): EHentaiParser = EHentaiParser()

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        // v1 guardava os arquivos em filesDir/downloads; v2 usa
        // getExternalFilesDir(PICTURES)/downloads. A migração reescreve os
        // localPath gravados; LibraryRepository migra os arquivos em si.
        val oldPrefix = File(context.filesDir, "downloads").absolutePath + File.separator
        val picturesDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: context.filesDir
        val newPrefix = File(picturesDir, "downloads").absolutePath + File.separator
        val migrateDownloadsToPictures = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val old = oldPrefix.replace("'", "''")
                val new = newPrefix.replace("'", "''")
                db.execSQL(
                    "UPDATE downloaded_pages SET localPath = " +
                        "replace(localPath, '$old', '$new') " +
                        "WHERE localPath LIKE '$old%'"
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
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "eh_reader.db"
        ).addMigrations(migrateDownloadsToPictures, addLibraryIndexes).build()
    }

    @Provides
    fun provideLibraryDao(db: AppDatabase): LibraryDao = db.libraryDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SourceBindingModule {

    @Binds
    @Singleton
    abstract fun bindHentaiSource(impl: EHentaiSource): HentaiSource
}
