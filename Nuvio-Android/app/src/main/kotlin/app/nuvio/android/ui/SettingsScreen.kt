package app.nuvio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nuvio.android.theme.NuvioThemeMode

@Composable
fun SettingsScreen(
    themeMode: NuvioThemeMode,
    gridMode: Boolean,
    showPosterLabels: Boolean,
    onThemeChange: (NuvioThemeMode) -> Unit,
    onGridModeChange: (Boolean) -> Unit,
    onShowPosterLabelsChange: (Boolean) -> Unit,
    onOpenAddons: () -> Unit,
    onOpenExtensions: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            NuvioThemeMode.DARK to "Dark",
                            NuvioThemeMode.AMOLED to "AMOLED",
                            NuvioThemeMode.LIGHT to "Light",
                            NuvioThemeMode.MATERIAL_YOU to "Dynamic",
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                label = { Text(label) },
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text("Grid shelves") },
                        supportingContent = { Text("Use 3-column poster grids instead of horizontal rails") },
                        trailingContent = { Switch(checked = gridMode, onCheckedChange = onGridModeChange) },
                    )
                    ListItem(
                        headlineContent = { Text("Poster labels") },
                        supportingContent = { Text("Show titles below poster artwork") },
                        trailingContent = { Switch(checked = showPosterLabels, onCheckedChange = onShowPosterLabelsChange) },
                    )
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    ListItem(
                        headlineContent = { Text("Catalogue addons") },
                        supportingContent = { Text("Stremio manifest, catalogue, and metadata sources") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingContent = {
                            FilterChip(selected = false, onClick = onOpenAddons, label = { Text("Manage") })
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text("CloudStream extensions") },
                        supportingContent = { Text("Repositories, SHA-256 verification, and provider order") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingContent = {
                            FilterChip(selected = false, onClick = onOpenExtensions, label = { Text("Manage") })
                        },
                    )
                }
            }
        }
    }
}
