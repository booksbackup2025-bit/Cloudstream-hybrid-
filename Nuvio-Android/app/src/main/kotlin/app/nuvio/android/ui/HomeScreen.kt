package app.nuvio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nuvio.android.theme.LocalNuvioColors
import app.nuvio.core.model.CatalogItem
import app.nuvio.core.model.CatalogShelf
import app.nuvio.core.model.PinnedCollection
import coil.compose.AsyncImage

/**
 * Native Jetpack Compose Home screen following Section 4.1.1:
 * - Compact featured hero with dark bottom-weighted scrim
 * - Floating header overlaying hero (falls back to solid surface when no hero exists)
 * - Live Stremio catalogue shelves as horizontal poster rails (or compact multi-row grid)
 * - Separate pinned collection shelves
 * - No mock/fixture data, no YouTube/Morphe host chrome
 */
@Composable
fun HomeScreen(
    heroItem: CatalogItem?,
    shelves: List<CatalogShelf>,
    pinnedCollections: List<PinnedCollection>,
    gridMode: Boolean,
    showPosterLabels: Boolean,
    isRefreshing: Boolean,
    listState: LazyListState,
    onSearchClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenAddons: () -> Unit,
    onItemClick: (CatalogItem) -> Unit,
    onWatchHero: (CatalogItem) -> Unit,
    onSaveHero: (CatalogItem) -> Unit,
    onRetryShelf: (CatalogShelf) -> Unit,
) {
    val colors = LocalNuvioColors.current

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 84.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (heroItem != null) {
                item(key = "hero") {
                    FeaturedHeroCard(
                        item = heroItem,
                        onWatch = { onWatchHero(heroItem) },
                        onSave = { onSaveHero(heroItem) },
                        onOpen = { onItemClick(heroItem) },
                    )
                }
            } else {
                item(key = "solid_header_spacer") {
                    Spacer(modifier = Modifier.height(64.dp))
                }
                if (shelves.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyCatalogueCard(
                            onAddAddon = onOpenAddons,
                            onRefresh = onRefreshClick,
                        )
                    }
                }
            }

            items(shelves, key = { it.key }) { shelf ->
                Spacer(modifier = Modifier.height(18.dp))
                CatalogShelfSection(
                    shelf = shelf,
                    gridMode = gridMode,
                    showPosterLabels = showPosterLabels,
                    onItemClick = onItemClick,
                    onRetry = { onRetryShelf(shelf) },
                )
            }

            items(pinnedCollections, key = { "col_${it.id}" }) { collection ->
                Spacer(modifier = Modifier.height(20.dp))
                PinnedCollectionSection(
                    collection = collection,
                    showPosterLabels = showPosterLabels,
                    onItemClick = onItemClick,
                )
            }
        }

        // Overlaid floating header when hero exists; solid surface header otherwise.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(
                    if (heroItem != null) {
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))
                    } else {
                        Brush.verticalGradient(listOf(colors.surface, colors.surface))
                    },
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Nuvio",
                color = if (heroItem != null) Color.White else colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefreshClick, enabled = !isRefreshing) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh catalogues",
                        tint = if (heroItem != null) Color.White else colors.textPrimary,
                    )
                }
                IconButton(onClick = onSearchClick) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search catalogue",
                        tint = if (heroItem != null) Color.White else colors.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroCard(
    item: CatalogItem,
    onWatch: () -> Unit,
    onSave: () -> Unit,
    onOpen: () -> Unit,
) {
    val colors = LocalNuvioColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(256.dp)
            .clickable(onClick = onOpen),
    ) {
        AsyncImage(
            model = item.backgroundUrl ?: item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(colors.surface),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.35f),
                        0.45f to Color.Transparent,
                        1.0f to colors.background,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val meta = listOfNotNull(
                item.contentType.name.lowercase().replaceFirstChar { it.uppercase() },
                item.year?.toString(),
                item.rating?.let { "%.1f".format(it) },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(text = meta, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onWatch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentForeground,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Watch", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onSave,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun EmptyCatalogueCard(
    onAddAddon: () -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = LocalNuvioColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Add a catalogue addon", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Stremio addons supply discovery, posters, and episode metadata. Streaming links come from CloudStream extensions.",
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onAddAddon,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentForeground),
            ) {
                Text("Add Addon")
            }
            OutlinedButton(onClick = onRefresh) {
                Text("Retry", color = colors.textPrimary)
            }
        }
    }
}

@Composable
private fun CatalogShelfSection(
    shelf: CatalogShelf,
    gridMode: Boolean,
    showPosterLabels: Boolean,
    onItemClick: (CatalogItem) -> Unit,
    onRetry: () -> Unit,
) {
    val colors = LocalNuvioColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = shelf.title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (shelf.isStale) {
                Text("Offline cache", color = colors.textMuted, fontSize = 11.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (shelf.error != null) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(shelf.error!!, color = colors.textSecondary, fontSize = 12.sp)
                Text(
                    "Retry",
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            }
        } else if (gridMode) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                shelf.items.take(9).chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { item ->
                            PosterTile(
                                item = item,
                                showLabel = showPosterLabels,
                                modifier = Modifier.weight(1f),
                                onClick = { onItemClick(item) },
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(shelf.items, key = { "${shelf.key}:${it.providerItemId}" }) { item ->
                    PosterTile(
                        item = item,
                        showLabel = showPosterLabels,
                        modifier = Modifier.width(96.dp),
                        onClick = { onItemClick(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedCollectionSection(
    collection: PinnedCollection,
    showPosterLabels: Boolean,
    onItemClick: (CatalogItem) -> Unit,
) {
    val colors = LocalNuvioColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(collection.title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(collection.sourceLabel, color = colors.textMuted, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(collection.items, key = { "pcol:${collection.id}:${it.providerItemId}" }) { item ->
                PosterTile(
                    item = item,
                    showLabel = showPosterLabels,
                    modifier = Modifier.width(96.dp),
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

@Composable
private fun PosterTile(
    item: CatalogItem,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalNuvioColors.current
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceAlt),
            contentAlignment = Alignment.Center,
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = item.title,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
