package com.buddyapps.ehreader.di

import android.content.Context
import android.os.Environment
import androidx.room.Room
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
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ImageHttpClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkAndDatabaseModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(
        cookieJar: PersistentCookieJar,
        settingsRepository: com.buddyapps.ehreader.data.settings.SettingsRepository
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
                    reqBuilder.header(
                        "Referer",
                        com.buddyapps.ehreader.data.network.ImageRefererPolicy.refererFor(
                            original.url.host,
                            settingsRepository.settings.value.sourceSite
                        )
                    )
                }
                chain.proceed(reqBuilder.build())
            }
            .build()
    }

    @Provides
    @Singleton
    @ImageHttpClient
    fun provideImageOkHttpClient(client: OkHttpClient): OkHttpClient {
        // Dispatcher próprio: o retry de imagem pode esperar sem prender as chamadas HTML.
        return client.newBuilder()
            .dispatcher(Dispatcher())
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
        // Mantém o mesmo critério de fallback usado por LibraryRepository.
        val oldPrefix = File(context.filesDir, "downloads").absolutePath + File.separator
        val externalPictures = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        val picturesDir = if (externalPictures != null && (externalPictures.exists() || externalPictures.mkdirs()) && externalPictures.canWrite()) {
            externalPictures
        } else context.filesDir
        val newPrefix = File(picturesDir, "downloads").absolutePath + File.separator
        val migrateDownloadsToPictures = DatabaseMigrations.downloadsToPictures(oldPrefix, newPrefix)
        val addLibraryIndexes = DatabaseMigrations.addLibraryIndexes
        val addDownloadedPagesForeignKey = DatabaseMigrations.addDownloadedPagesForeignKey
        val addDownloadSourceSite = DatabaseMigrations.addDownloadSourceSite
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "eh_reader.db"
        ).addMigrations(migrateDownloadsToPictures, addLibraryIndexes, addDownloadedPagesForeignKey, addDownloadSourceSite).build()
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
