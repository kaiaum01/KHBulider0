package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.ui.KHBuilderUiState
import com.example.ui.LicenseFilter
import com.example.ui.components.CatalogModelCard
import com.example.ui.components.EmptyStatePanel

@Composable
fun CatalogScreen(
    state: KHBuilderUiState,
    favoritesOnly: Boolean = false,
    loadIcon: suspend (String) -> Bitmap?,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onLicenseFilterChange: (LicenseFilter) -> Unit,
    onInspectModel: (CatalogItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit = {},
    onQuickAdd: (String) -> Unit,
    onOpenBuilder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayedItems = if (favoritesOnly) {
        val q = state.searchQuery.trim().lowercase()
        state.favoriteItems.filter { item ->
            q.isEmpty() || item.namePt.lowercase().contains(q) || item.categoryPt.lowercase().contains(q)
        }
    } else {
        state.filteredCatalog
    }

    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 158.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag(if (favoritesOnly) "favorites_grid" else "catalog_grid"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Editorial Blueprint Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                )
                            )
                        )
                        .drawBehind {
                            val step = 22.dp.toPx()
                            var x = 0f
                            while (x < size.width) {
                                drawLine(
                                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 1f,
                                )
                                x += step
                            }
                            var y = 0f
                            while (y < size.height) {
                                drawLine(
                                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1f,
                                )
                                y += step
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (favoritesOnly) "Coleção Salva" else "KHBuilder",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (favoritesOnly) {
                                    "${displayedItems.size} modelos favoritos prontos para seu ambiente"
                                } else {
                                    "${state.catalog.size} modelos 3D reais • OBJ / MTL com texturas"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                            onClick = onOpenBuilder,
                            modifier = Modifier.testTag("hero_open_builder_btn"),
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (favoritesOnly) Icons.Outlined.ViewInAr else Icons.Outlined.Architecture,
                                    contentDescription = "Abrir Estúdio 3D",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search field
        item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Buscar móvel, categoria ou autor…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = state.searchQuery.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Limpar busca",
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_search_input"),
            )
        }

        // Categories & license filter
        if (!favoritesOnly) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.favoritesOnlyInCatalog,
                                onClick = onToggleFavoritesOnly,
                                label = { Text("Favoritos (${state.favorites.size})") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.favoritesOnlyInCatalog) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                modifier = Modifier.testTag("chip_favorites_only"),
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.selectedCategory == null,
                                onClick = { onCategorySelect(null) },
                                label = { Text("Todos (${state.catalog.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("chip_cat_all"),
                            )
                        }
                        items(state.categories) { (category, count) ->
                            FilterChip(
                                selected = state.selectedCategory == category,
                                onClick = { onCategorySelect(category) },
                                label = { Text("$category ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("chip_cat_${category.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${displayedItems.size} ${if (displayedItems.size == 1) "resultado" else "resultados"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LicenseFilter.entries.forEach { lic ->
                                FilterChip(
                                    selected = state.licenseFilter == lic,
                                    onClick = { onLicenseFilterChange(lic) },
                                    label = {
                                        Text(
                                            text = lic.label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ),
                                    modifier = Modifier.testTag("chip_lic_${lic.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (displayedItems.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyStatePanel(
                    title = if (favoritesOnly) "Nenhum favorito salvo" else "Nenhum modelo encontrado",
                    body = if (favoritesOnly) {
                        "Toque no coração em qualquer móvel do catálogo para acessá-lo rapidamente aqui."
                    } else {
                        "Tente limpar a busca ou escolher outra categoria do catálogo."
                    },
                    icon = Icons.Outlined.SearchOff,
                    modifier = Modifier.drawBehind {
                        drawLine(
                            color = gridLineColor,
                            start = Offset(32.dp.toPx(), 12.dp.toPx()),
                            end = Offset(size.width - 32.dp.toPx(), 12.dp.toPx()),
                            strokeWidth = 1f,
                        )
                    },
                )
            }
        } else {
            items(displayedItems, key = { it.id }) { item ->
                CatalogModelCard(
                    item = item,
                    isFavorite = state.favorites.contains(item.id),
                    loadIcon = loadIcon,
                    onInspect = { onInspectModel(item) },
                    onToggleFavorite = { onToggleFavorite(item.id) },
                    onQuickAdd = { onQuickAdd(item.id) },
                )
            }
        }
    }
}
