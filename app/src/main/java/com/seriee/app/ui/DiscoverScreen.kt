package com.seriee.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seriee.app.R
import com.seriee.app.data.AnimeSeason
import com.seriee.app.data.ChartQueryState
import com.seriee.app.data.ChartTypeFilter
import com.seriee.app.data.MediaItem
import com.seriee.app.data.MetadataRepository
import com.seriee.app.data.MetadataResult
import com.seriee.app.data.SeasonalSelection
import com.seriee.app.data.SeasonalSort
import com.seriee.app.data.chartScoreLabel
import com.seriee.app.data.chartView
import com.seriee.app.data.isCurrentChartResponse
import kotlinx.coroutines.launch

/**
 * F5: Discover new anime from AniList - Trending now, this season's popular
 * titles, or any season via the seasonal chart - and add them straight to
 * the library.
 */
@Composable
fun DiscoverScreen(
    list: List<MediaItem>,
    padding: PaddingValues,
    onAddFromMetadata: (MetadataResult) -> Unit
) {
    val p = LocalPalette.current
    val repo = remember { MetadataRepository() }
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(0) } // 0 = Trending, 1 = Musim ini, 2 = Chart
    var results by remember { mutableStateOf<List<MetadataResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun load() {
        loading = true
        failed = false
        scope.launch {
            val res = if (mode == 0) repo.discoverTrending() else repo.discoverSeasonal()
            res.onSuccess { results = it }.onFailure { failed = true }
            loading = false
        }
    }

    LaunchedEffect(mode) { if (mode != 2) load() }

    // ------------------------------------------------------ seasonal chart
    var chartQuery by remember { mutableStateOf(ChartQueryState()) }
    var chartResults by remember { mutableStateOf<List<MetadataResult>>(emptyList()) }
    var chartLoading by remember { mutableStateOf(false) }
    var chartFailed by remember { mutableStateOf(false) }

    fun loadChart() {
        val requested = chartQuery.selection
        chartLoading = true
        chartFailed = false
        scope.launch {
            val res = repo.seasonalChart(requested)
            // A second season step can start before this one finishes;
            // the older completion must not replace the newer grid.
            if (!isCurrentChartResponse(requested, chartQuery.selection)) return@launch
            res.onSuccess { chartResults = it }.onFailure { chartFailed = true }
            chartLoading = false
        }
    }
    LaunchedEffect(mode, chartQuery.selection) { if (mode == 2) loadChart() }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Discover",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 8.dp
            )
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(label = "Trending", selected = mode == 0, onClick = { mode = 0 })
            FilterChip(label = "Musim Ini", selected = mode == 1, onClick = { mode = 1 })
            FilterChip(
                label = stringResource(R.string.discover_seasonal_chart),
                selected = mode == 2,
                onClick = { mode = 2 }
            )
        }

        if (mode == 2) {
            SeasonalChartSection(
                modifier = Modifier.weight(1f),
                padding = padding,
                selection = chartQuery.selection,
                sort = chartQuery.sort,
                typeFilter = chartQuery.type,
                tagFilter = chartQuery.tag,
                results = chartResults,
                loading = chartLoading,
                failed = chartFailed,
                alreadyAdded = { r ->
                    list.any { it.source == r.source && it.sourceId == r.sourceId && r.sourceId.isNotBlank() }
                },
                onSelection = {
                    // A different season's titles must never render under
                    // the new header while the fetch is in flight, and a
                    // tag from the old season is cleared (it may not exist
                    // in the new one, and an invisible filter would empty
                    // the grid with no visible cause).
                    chartQuery = chartQuery.steppedTo(it)
                    chartResults = emptyList()
                },
                onSort = { chartQuery = chartQuery.copy(sort = it) },
                onType = { chartQuery = chartQuery.copy(type = it) },
                onTag = { chartQuery = chartQuery.copy(tag = it) },
                onRetry = { loadChart() },
                onAdd = onAddFromMetadata
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (loading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalArrangement = Arrangement.Center
                        ) { CircularProgressIndicator() }
                    }
                } else if (failed) {
                    item {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                "Gagal memuat dari AniList. Periksa koneksi internet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.text
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { load() }) {
                                Text("Coba Lagi", color = p.text)
                            }
                        }
                    }
                }
                items(results, key = { "disc-${it.source}-${it.sourceId}" }) { r ->
                    val alreadyAdded = list.any {
                        it.source == r.source && it.sourceId == r.sourceId && r.sourceId.isNotBlank()
                    }
                    Row(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = SerieeMotion.enterTween(),
                                placementSpec = SerieeMotion.PlacementSpring,
                                fadeOutSpec = SerieeMotion.exitTween()
                            )
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Poster(r.posterUrl, Modifier.size(width = 42.dp, height = 62.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            val meta = listOfNotNull(
                                r.year.takeIf { it.isNotBlank() },
                                r.tags.take(3).joinToString(", ").takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onAddFromMetadata(r) },
                            enabled = !alreadyAdded
                        ) {
                            Text(
                                if (alreadyAdded) "Ada" else "+ Tambah",
                                color = if (alreadyAdded) p.muted else p.onAccent
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

/**
 * Seasonal chart: poster grid for one AniList season with a season stepper
 * and sort/type/tag filters. Tapping a title adds it; titles already in the
 * library show a check and are not tappable.
 */
@Composable
private fun SeasonalChartSection(
    modifier: Modifier,
    padding: PaddingValues,
    selection: SeasonalSelection,
    sort: SeasonalSort,
    typeFilter: ChartTypeFilter,
    tagFilter: String?,
    results: List<MetadataResult>,
    loading: Boolean,
    failed: Boolean,
    alreadyAdded: (MetadataResult) -> Boolean,
    onSelection: (SeasonalSelection) -> Unit,
    onSort: (SeasonalSort) -> Unit,
    onType: (ChartTypeFilter) -> Unit,
    onTag: (String?) -> Unit,
    onRetry: () -> Unit,
    onAdd: (MetadataResult) -> Unit
) {
    val p = LocalPalette.current
    val current = remember { SeasonalSelection.current() }
    val firstCell = SeasonalSelection(AnimeSeason.WINTER, SeasonalSelection.MIN_CHART_YEAR)
    val lastCell = SeasonalSelection(AnimeSeason.FALL, current.year + 1)
    val (grid, tagOptions) = remember(results, sort, typeFilter, tagFilter) {
        chartView(results, sort, typeFilter, tagFilter)
    }

    Column(modifier.fillMaxWidth()) {
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onSelection(selection.shifted(-1)) },
                enabled = selection != firstCell
            ) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.chart_previous_season), tint = p.text)
            }
            Text(
                "${seasonLabel(selection.season)} ${selection.year}",
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Bold,
                color = p.text,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = { onSelection(selection.shifted(1)) },
                enabled = selection != lastCell
            ) {
                Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.chart_next_season), tint = p.text)
            }
        }

        FilterRow {
            FilterChip(label = stringResource(R.string.chart_sort_popularity), selected = sort == SeasonalSort.POPULARITY, onClick = { onSort(SeasonalSort.POPULARITY) })
            FilterChip(label = stringResource(R.string.chart_sort_score), selected = sort == SeasonalSort.SCORE, onClick = { onSort(SeasonalSort.SCORE) })
            FilterChip(label = stringResource(R.string.chart_sort_airing), selected = sort == SeasonalSort.AIRING, onClick = { onSort(SeasonalSort.AIRING) })
        }
        FilterRow {
            FilterChip(label = stringResource(R.string.chart_filter_all), selected = typeFilter == ChartTypeFilter.ALL, onClick = { onType(ChartTypeFilter.ALL) })
            FilterChip(label = stringResource(R.string.type_series), selected = typeFilter == ChartTypeFilter.SERIES, onClick = { onType(ChartTypeFilter.SERIES) })
            FilterChip(label = stringResource(R.string.type_movie), selected = typeFilter == ChartTypeFilter.MOVIE, onClick = { onType(ChartTypeFilter.MOVIE) })
        }
        if (tagOptions.isNotEmpty()) {
            FilterRow {
                FilterChip(label = stringResource(R.string.chart_filter_all), selected = tagFilter == null, onClick = { onTag(null) })
                tagOptions.forEach { tag ->
                    val active = tagFilter.equals(tag, ignoreCase = true)
                    FilterChip(
                        label = tag,
                        selected = active,
                        onClick = { onTag(if (active) null else tag) }
                    )
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && results.isEmpty() -> CircularProgressIndicator(
                    Modifier.align(Alignment.Center)
                )
                failed && results.isEmpty() -> Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.chart_load_failed), style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.discover_retry)) }
                }
                results.isEmpty() -> Text(
                    stringResource(R.string.chart_empty),
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    color = p.muted
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = padding.calculateBottomPadding() + 16.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        grid,
                        key = { index, r -> "chart-${r.source}-${r.type}-${r.sourceId}-$index" }
                    ) { _, r ->
                        ChartCard(
                            result = r,
                            added = alreadyAdded(r),
                            onAdd = { onAdd(r) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun ChartCard(
    result: MetadataResult,
    added: Boolean,
    onAdd: () -> Unit
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !added, role = Role.Button, onClick = onAdd)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box {
            Poster(
                result.posterUrl,
                Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                shape = RoundedCornerShape(10.dp)
            )
            if (added) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(p.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = p.onAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Text(
            result.title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = p.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        chartScoreLabel(result.averageScore)?.let {
            Text(it, fontSize = 10.sp, color = p.muted)
        }
    }
}

@Composable
private fun seasonLabel(season: AnimeSeason): String = stringResource(
    when (season) {
        AnimeSeason.WINTER -> R.string.season_winter
        AnimeSeason.SPRING -> R.string.season_spring
        AnimeSeason.SUMMER -> R.string.season_summer
        AnimeSeason.FALL -> R.string.season_fall
    }
)
