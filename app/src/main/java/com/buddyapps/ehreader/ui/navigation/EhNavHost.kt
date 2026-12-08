package com.buddyapps.ehreader.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.AppSettings
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.ui.gallery.GalleryDetailScreen
import com.buddyapps.ehreader.ui.library.LibraryScreen
import com.buddyapps.ehreader.ui.popular.PopularScreen
import com.buddyapps.ehreader.ui.reader.ReaderScreen
import com.buddyapps.ehreader.ui.search.SearchScreen
import com.buddyapps.ehreader.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
sealed interface EhRoute {
    @Serializable
    data object Search : EhRoute

    @Serializable
    data class SearchWithTag(val tag: String) : EhRoute

    @Serializable
    data object Popular : EhRoute

    @Serializable
    data object Library : EhRoute

    @Serializable
    data object Settings : EhRoute

    @Serializable
    data class Gallery(val gid: Long, val token: String, val sourceSite: SourceSite = SourceSite.E_HENTAI) : EhRoute

    @Serializable
    data class Reader(
        val gid: Long,
        val token: String,
        val title: String,
        val startPage: Int,
        val pageCount: Int,
        val sourceSite: SourceSite = SourceSite.E_HENTAI,
        val offlineOnly: Boolean = false
    ) : EhRoute
}

@Composable
fun EhReaderRoot(
    settings: AppSettings,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = destination?.let { dest ->
        dest.hasRoute<EhRoute.Search>() ||
            dest.hasRoute<EhRoute.SearchWithTag>() ||
            dest.hasRoute<EhRoute.Popular>() ||
            dest.hasRoute<EhRoute.Library>()
    } ?: true

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // Edge-to-edge: a NavigationBar é desenhada até a borda inferior; os ícones
        // continuam acima da barra de gestos por causa dos insets próprios dela.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    NavigationBarItem(
                        selected = destination?.hasRoute<EhRoute.Search>() == true || destination?.hasRoute<EhRoute.SearchWithTag>() == true,
                        onClick = {
                            navController.navigate(EhRoute.Search) {
                                popUpTo(EhRoute.Search) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null
                            )
                        },
                        label = { Text(stringResource(R.string.tab_search)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<EhRoute.Popular>() == true,
                        onClick = {
                            navController.navigate(EhRoute.Popular) {
                                popUpTo(EhRoute.Search) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null
                            )
                        },
                        label = { Text(stringResource(R.string.tab_popular)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<EhRoute.Library>() == true,
                        onClick = {
                            navController.navigate(EhRoute.Library) {
                                popUpTo(EhRoute.Search) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Bookmarks,
                                contentDescription = null
                            )
                        },
                        label = { Text(stringResource(R.string.tab_library)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    ) { padding ->
        EhNavHost(
            navController = navController,
            modifier = Modifier.padding(padding)
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EhNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    SharedTransitionLayout {
        NavHost(
            navController = navController,
            startDestination = EhRoute.Search,
            modifier = modifier
        ) {
            composable<EhRoute.Search> {
                SearchScreen(
                    onOpenGallery = { gid, token, site ->
                        navController.navigate(EhRoute.Gallery(gid, token, site))
                    },
                    onSettings = { navController.navigate(EhRoute.Settings) },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable
                )
            }

            composable<EhRoute.SearchWithTag> { entry ->
                val tag = entry.toRoute<EhRoute.SearchWithTag>().tag
                SearchScreen(
                    onOpenGallery = { gid, token, site ->
                        navController.navigate(EhRoute.Gallery(gid, token, site))
                    },
                    onSettings = { navController.navigate(EhRoute.Settings) },
                    initialQuery = tag,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable
                )
            }

            composable<EhRoute.Popular> {
                PopularScreen(
                    onOpenGallery = { gid, token, site ->
                        navController.navigate(EhRoute.Gallery(gid, token, site))
                    },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable
                )
            }

            composable<EhRoute.Library> {
                LibraryScreen(
                    onOpenGallery = { gid, token, site ->
                        navController.navigate(EhRoute.Gallery(gid, token, site))
                    },
                    onSettings = { navController.navigate(EhRoute.Settings) },
                    onSearch = { navController.navigate(EhRoute.Search) { popUpTo(EhRoute.Search) { inclusive = false }; launchSingleTop = true } },
                    onPopular = { navController.navigate(EhRoute.Popular) { launchSingleTop = true } },
                    onOpenOffline = { gid, token, title, count, site ->
                        navController.navigate(EhRoute.Reader(gid, token, title, 1, count, sourceSite = site, offlineOnly = true))
                    }
                )
            }

            composable<EhRoute.Gallery>(
                deepLinks = listOf(
                    navDeepLink { uriPattern = "https://e-hentai.org/g/{gid}/{token}/" },
                    navDeepLink { uriPattern = "https://exhentai.org/g/{gid}/{token}/" }
                )
            ) { entry ->
                val route = entry.toRoute<EhRoute.Gallery>()
                GalleryDetailScreen(
                    gid = route.gid,
                    token = route.token,
                    sourceSite = route.sourceSite,
                    onBack = { navController.popBackStack() },
                    onOpenReader = { gid, token, title, startPage, pageCount, site ->
                        navController.navigate(
                            EhRoute.Reader(gid, token, title, startPage, pageCount, sourceSite = site)
                        )
                    },
                    onSearchByTag = { tag ->
                        navController.navigate(EhRoute.SearchWithTag(tag))
                    }
                )
            }

            composable<EhRoute.Reader> { entry ->
                ReaderScreen(
                    onBack = { navController.popBackStack() },
                    offlineOnly = entry.toRoute<EhRoute.Reader>().offlineOnly
                )
            }

            composable<EhRoute.Settings> {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
