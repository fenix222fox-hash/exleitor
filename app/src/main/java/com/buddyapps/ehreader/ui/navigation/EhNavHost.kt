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
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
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
    data class Settings(val openAccount: Boolean = false) : EhRoute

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
    navController: NavHostController = rememberNavController(),
    updateViewModel: com.buddyapps.ehreader.ui.update.UpdateViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val availableUpdate by updateViewModel.available.collectAsStateWithLifecycle()
    val updateProgress by updateViewModel.progress.collectAsStateWithLifecycle()
    val updateMessage by updateViewModel.message.collectAsStateWithLifecycle()
    val updateContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { updateViewModel.check(manual = false) }
    androidx.compose.runtime.LaunchedEffect(updateMessage) {
        val res = updateMessage ?: return@LaunchedEffect
        android.widget.Toast.makeText(updateContext, updateContext.getString(res), android.widget.Toast.LENGTH_SHORT).show()
        updateViewModel.consumeMessage()
    }
    availableUpdate?.let { update ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = updateViewModel::dismiss,
            title = { androidx.compose.material3.Text(stringResource(R.string.update_available, update.tag)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.material3.Text(update.notes.take(600))
                    updateProgress?.let { progress -> androidx.compose.material3.Text(stringResource(R.string.update_progress, progress)) }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = updateViewModel::downloadAndInstall) { androidx.compose.material3.Text(stringResource(R.string.update_download)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = updateViewModel::dismiss) { androidx.compose.material3.Text(stringResource(R.string.cd_close)) } }
        )
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    androidx.compose.runtime.LaunchedEffect(destination?.route) {
        destination?.route?.let(updateViewModel::logNavigation)
    }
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
                    val navColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary
                    )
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
                            val selected = destination?.hasRoute<EhRoute.Search>() == true || destination?.hasRoute<EhRoute.SearchWithTag>() == true
                            Icon(
                                imageVector = if (selected) Icons.Filled.Search else Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.tab_search)
                            )
                        },
                        label = { Text(stringResource(R.string.tab_search)) },
                        colors = navColors,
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
                            val selected = destination?.hasRoute<EhRoute.Popular>() == true
                            Icon(
                                imageVector = if (selected) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Outlined.TrendingUp,
                                contentDescription = stringResource(R.string.tab_popular)
                            )
                        },
                        label = { Text(stringResource(R.string.tab_popular)) },
                        colors = navColors,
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
                            val selected = destination?.hasRoute<EhRoute.Library>() == true
                            Icon(
                                imageVector = if (selected) Icons.Filled.Bookmarks else Icons.Outlined.Bookmarks,
                                contentDescription = stringResource(R.string.tab_library)
                            )
                        },
                        label = { Text(stringResource(R.string.tab_library)) },
                        colors = navColors,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    ) { padding ->
        EhNavHost(
            navController = navController,
            onCheckUpdates = { updateViewModel.check(manual = true) },
            modifier = Modifier.padding(padding)
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EhNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    onCheckUpdates: () -> Unit = {}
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
                    onSettings = { navController.navigate(EhRoute.Settings()) },
                    onOpenLogin = { navController.navigate(EhRoute.Settings(openAccount = true)) },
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
                    onSettings = { navController.navigate(EhRoute.Settings()) },
                    onOpenLogin = { navController.navigate(EhRoute.Settings(openAccount = true)) },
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
                    onSettings = { navController.navigate(EhRoute.Settings()) },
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
                    navDeepLink { uriPattern = "https://e-hentai.org/g/{gid}/{token}" },
                    navDeepLink { uriPattern = "https://exhentai.org/g/{gid}/{token}/" },
                    navDeepLink { uriPattern = "https://exhentai.org/g/{gid}/{token}" }
                )
            ) { entry ->
                val route = entry.toRoute<EhRoute.Gallery>()
                val resolvedSite = remember(entry, route.gid, route.token, route.sourceSite) {
                    val deepLinkIntent = if (android.os.Build.VERSION.SDK_INT >= 33) {
                        entry.arguments?.getParcelable(androidx.navigation.NavController.KEY_DEEP_LINK_INTENT, android.content.Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        entry.arguments?.getParcelable(androidx.navigation.NavController.KEY_DEEP_LINK_INTENT)
                    }
                    GalleryDeepLink.sourceSite(deepLinkIntent, route.gid, route.sourceSite)
                }
                GalleryDetailScreen(
                    gid = route.gid,
                    token = route.token,
                    sourceSite = resolvedSite,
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
                val route = entry.toRoute<EhRoute.Reader>()
                ReaderScreen(
                    gid = route.gid,
                    token = route.token,
                    title = route.title,
                    startPage = route.startPage,
                    knownPageCount = route.pageCount,
                    sourceSite = route.sourceSite,
                    offlineOnly = route.offlineOnly,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<EhRoute.Settings> { entry ->
                val route = entry.toRoute<EhRoute.Settings>()
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onCheckUpdates = onCheckUpdates,
                    openAccount = route.openAccount
                )
            }
        }
    }
}
