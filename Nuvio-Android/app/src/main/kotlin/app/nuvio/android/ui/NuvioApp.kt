package app.nuvio.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.nuvio.android.theme.NuvioTheme
import app.nuvio.android.theme.NuvioThemeMode
import app.nuvio.core.model.CatalogItem
import kotlinx.coroutines.launch

enum class NuvioDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    SEARCH("Search", Icons.Outlined.Search),
    LIBRARY("Library", Icons.Outlined.Bookmarks),
    SETTINGS("Settings", Icons.Outlined.Settings),
}

@Composable
fun NuvioApp() {
    var themeMode by remember { mutableStateOf(NuvioThemeMode.DARK) }
    var gridMode by remember { mutableStateOf(false) }
    var showPosterLabels by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(NuvioDestination.HOME) }
    var selectedItem by remember { mutableStateOf<CatalogItem?>(null) }
    var watchlist by remember { mutableStateOf<List<CatalogItem>>(emptyList()) }
    val homeListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    NuvioTheme(mode = themeMode) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (selectedItem == null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        NuvioDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (dest == NuvioDestination.HOME && currentTab == NuvioDestination.HOME) {
                                        scope.launch { homeListState.animateScrollToItem(0) }
                                    } else {
                                        currentTab = dest
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                val item = selectedItem
                if (item != null) {
                    DetailScreen(
                        item = item,
                        isSaved = watchlist.any { it.providerItemId == item.providerItemId },
                        onBack = { selectedItem = null },
                        onFindSources = { /* Wire StreamResolver + SourcesSheet after Phase 1 host pin */ },
                        onToggleSave = {
                            watchlist = if (watchlist.any { it.providerItemId == item.providerItemId }) {
                                watchlist.filterNot { it.providerItemId == item.providerItemId }
                            } else {
                                listOf(item) + watchlist
                            }
                        },
                    )
                } else {
                    when (currentTab) {
                        NuvioDestination.HOME -> HomeScreen(
                            heroItem = null,
                            shelves = emptyList(),
                            pinnedCollections = emptyList(),
                            gridMode = gridMode,
                            showPosterLabels = showPosterLabels,
                            isRefreshing = false,
                            listState = homeListState,
                            onSearchClick = { currentTab = NuvioDestination.SEARCH },
                            onRefreshClick = {},
                            onOpenAddons = { currentTab = NuvioDestination.SETTINGS },
                            onItemClick = { selectedItem = it },
                            onWatchHero = { selectedItem = it },
                            onSaveHero = { hero ->
                                if (watchlist.none { it.providerItemId == hero.providerItemId }) {
                                    watchlist = listOf(hero) + watchlist
                                }
                            },
                            onRetryShelf = {},
                        )
                        NuvioDestination.SEARCH -> SearchScreen(
                            items = emptyList(),
                            onItemClick = { selectedItem = it },
                        )
                        NuvioDestination.LIBRARY -> LibraryScreen(
                            watchlist = watchlist,
                            onItemClick = { selectedItem = it },
                        )
                        NuvioDestination.SETTINGS -> SettingsScreen(
                            themeMode = themeMode,
                            gridMode = gridMode,
                            showPosterLabels = showPosterLabels,
                            onThemeChange = { themeMode = it },
                            onGridModeChange = { gridMode = it },
                            onShowPosterLabelsChange = { showPosterLabels = it },
                            onOpenAddons = {},
                            onOpenExtensions = {},
                        )
                    }
                }
            }
        }
    }
}
