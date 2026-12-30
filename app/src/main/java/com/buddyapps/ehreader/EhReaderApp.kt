package com.buddyapps.ehreader

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import java.io.File
import com.buddyapps.ehreader.data.network.ImageRetryInterceptor
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.diagnostics.DiagnosticDetail
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.data.notification.NewGalleryNotificationScheduler
import com.buddyapps.ehreader.di.ImageHttpClient
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class EhReaderApp : Application(), Configuration.Provider, ImageLoaderFactory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    @ImageHttpClient
    lateinit var imageHttpClient: OkHttpClient

    @Inject
    lateinit var diagnosticLogger: DiagnosticLogger

    @Inject
    lateinit var libraryRepository: LibraryRepository

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            diagnosticLogger.crash(thread, error)
            previous?.uncaughtException(thread, error)
        }
        diagnosticLogger.event(
            "app",
            "start version=${BuildConfig.VERSION_NAME} code=${BuildConfig.VERSION_CODE} sdk=${android.os.Build.VERSION.SDK_INT} device=${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
        )
        diagnosticLogger.record(DiagnosticOperation.APP_START, DiagnosticOutcome.SUCCESS)
        // Reescreve a existência dos downloads já salvos após a mudança de diretório.
        appScope.launch { runCatching { libraryRepository.migrateLegacyDownloadFiles() } }
        appScope.launch { runCatching { settingsRepository.clearLegacyPassword() } }
        // WorkManager na abertura segura a primeira tela; o agendamento pode esperar o primeiro frame.
        appScope.launch {
            NewGalleryNotificationScheduler.update(this@EhReaderApp, settingsRepository.settings.value.notifyUpdates)
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(): ImageLoader {
        val diskCacheMb = settingsRepository.settings.value.diskCacheSizeMb.coerceIn(64, 2048)
        return ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(diskCacheMb.toLong() * 1024L * 1024L)
                    .build()
            }
            .okHttpClient(imageHttpClient.newBuilder().addInterceptor(ImageRetryInterceptor(
                onRetry = { failure ->
                    diagnosticLogger.record(DiagnosticOperation.BETA_IMAGE_RETRY, DiagnosticOutcome.RETRY, if (failure.httpCode == null) DiagnosticDetail.CONNECTION else DiagnosticDetail.TRANSIENT_HTTP)
                    diagnosticLogger.event("image", failure.logLine("retry"))
                },
                onFailure = { failure ->
                    val code = failure.httpCode ?: 0
                    diagnosticLogger.record(DiagnosticOperation.IMAGE_RESOLVE, when (code) { 401 -> DiagnosticOutcome.AUTH_REQUIRED; 403 -> DiagnosticOutcome.BLOCKED; 429 -> DiagnosticOutcome.RATE_LIMITED; 0 -> DiagnosticOutcome.OFFLINE; else -> DiagnosticOutcome.ERROR }, if (code == 0) DiagnosticDetail.CONNECTION else DiagnosticDetail.HTTP_OTHER)
                    diagnosticLogger.event("image", failure.logLine("failed"))
                }
            )).build())
            .build()
    }
}
