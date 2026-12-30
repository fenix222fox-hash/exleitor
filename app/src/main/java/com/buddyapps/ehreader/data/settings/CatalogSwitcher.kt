package com.buddyapps.ehreader.data.settings

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.source.HentaiSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogSwitcher @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val hentaiSource: HentaiSource,
    @ApplicationContext private val context: Context
) {
    fun select(site: SourceSite, loggedIn: Boolean): Boolean {
        if (!CatalogSwitchPolicy.canSelect(site, loggedIn)) return false
        if (settingsRepository.settings.value.sourceSite == site) return true
        settingsRepository.updateSourceSite(site)
        hentaiSource.clearImageCaches()
        context.imageLoader.memoryCache?.clear()
        return true
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearDiskCache() {
        context.imageLoader.diskCache?.clear()
    }
}
