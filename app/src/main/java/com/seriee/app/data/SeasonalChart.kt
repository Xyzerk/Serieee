package com.seriee.app.data

import java.time.LocalDate

/**
 * Pure seasonal-chart logic: which AniList season a date falls in, moving
 * between seasons, ordering/filtering chart results and merging pages.
 * Kept free of Android/Compose so the boundaries are unit-testable.
 */

/** AniList release seasons, in calendar order within a season year. */
enum class AnimeSeason {
    WINTER, SPRING, SUMMER, FALL;

    /** The season [steps] seasons after this one (negative = before). */
    fun shifted(steps: Int): AnimeSeason =
        entries[Math.floorMod(ordinal + steps, entries.size)]
}

/** One cell of the chart: a season of a season year. */
data class SeasonalSelection(val season: AnimeSeason, val year: Int) {

    /** Cache identity for this selection. */
    val cacheKey: String get() = "${season.name}-$year"

    /**
     * The selection [steps] seasons away. AniList counts December as
     * next year's WINTER, so WINTER 2027 follows FALL 2026.
     */
    fun shifted(steps: Int): SeasonalSelection {
        val total = year * AnimeSeason.entries.size + season.ordinal + steps
        return SeasonalSelection(
            season = AnimeSeason.entries[Math.floorMod(total, AnimeSeason.entries.size)],
            year = Math.floorDiv(total, AnimeSeason.entries.size),
        )
    }

    companion object {
        /** Lowest season year the chart stepper allows. */
        const val MIN_CHART_YEAR = 1970

        /**
         * The season containing [date]. December already belongs to
         * next year's WINTER on AniList (the winter season starts in
         * late December / January).
         */
        fun current(date: LocalDate = LocalDate.now()): SeasonalSelection = when (date.monthValue) {
            12 -> SeasonalSelection(AnimeSeason.WINTER, date.year + 1)
            1, 2 -> SeasonalSelection(AnimeSeason.WINTER, date.year)
            3, 4, 5 -> SeasonalSelection(AnimeSeason.SPRING, date.year)
            6, 7, 8 -> SeasonalSelection(AnimeSeason.SUMMER, date.year)
            else -> SeasonalSelection(AnimeSeason.FALL, date.year)
        }
    }
}

/**
 * Picker and filter state of the seasonal chart. [tag] can name a title
 * that only exists in the old season, so it never survives a step.
 */
internal data class ChartQueryState(
    val selection: SeasonalSelection = SeasonalSelection.current(),
    val sort: SeasonalSort = SeasonalSort.POPULARITY,
    val type: ChartTypeFilter = ChartTypeFilter.ALL,
    val tag: String? = null,
) {
    /** Moves to [next], dropping a tag the new season may not contain. */
    fun steppedTo(next: SeasonalSelection): ChartQueryState =
        copy(selection = next, tag = null)
}

/**
 * Whether a chart response requested for [requested] may still be shown
 * when the picker is on [current]. Two quick season steps can finish out
 * of order; the older completion must not replace the newer grid.
 */
internal fun isCurrentChartResponse(
    requested: SeasonalSelection,
    current: SeasonalSelection,
): Boolean = requested == current

/** How the chart grid is ordered. */
enum class SeasonalSort {
    POPULARITY, SCORE, AIRING;

    /**
     * Orders [results] for display. Unknown values (popularity/score 0,
     * no known air time) always sink to the bottom instead of floating
     * to the top of an ascending airing sort; ties keep AniList's
     * popularity order (the fetch order), so the grid is stable.
     */
    fun sorted(
        results: List<MetadataResult>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<MetadataResult> = when (this) {
        POPULARITY -> results.sortedByDescending { it.popularity }
        SCORE -> results.sortedWith(
            compareByDescending<MetadataResult> { it.averageScore }
                .thenByDescending { it.popularity }
        )
        // "Airing soon" means the next FUTURE air/release time; a past
        // release must not float long-finished titles to the top.
        AIRING -> results.sortedWith(
            compareBy<MetadataResult> { result ->
                listOfNotNull(result.nextAirAt, result.releaseAt)
                    .filter { it > nowMillis }
                    .minOrNull() ?: Long.MAX_VALUE
            }.thenByDescending { it.popularity }
        )
    }
}

/** Type filter for the seasonal chart grid. */
enum class ChartTypeFilter { ALL, SERIES, MOVIE }

/** Distinct, sorted, non-blank tags present in [results], keeping source casing. */
internal fun chartTagOptions(results: List<MetadataResult>): List<String> =
    results.asSequence()
        .flatMap { it.tags.asSequence() }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .sortedBy { it.lowercase() }
        .toList()

/** Narrows [results] by type and tag, preserving their existing order. */
internal fun filterChartResults(
    results: List<MetadataResult>,
    type: ChartTypeFilter,
    tag: String?,
): List<MetadataResult> {
    // Format-aware: AniList OVA/ONA/SPECIAL/MUSIC entries are mapped to
    // MediaType.Series for the library, but they are not TV series, so
    // "Series" here means TV/TV_SHORT only. A missing format (non-AniList
    // rows) falls back to the mapped type.
    val byType = when (type) {
        ChartTypeFilter.ALL -> results
        ChartTypeFilter.SERIES -> results.filter {
            when (it.format?.uppercase()) {
                null, "" -> it.type == MediaType.Series
                "TV", "TV_SHORT" -> true
                else -> false
            }
        }
        ChartTypeFilter.MOVIE -> results.filter {
            it.format?.uppercase() == "MOVIE" ||
                (it.format.isNullOrBlank() && it.type == MediaType.Movie)
        }
    }
    val wanted = tag?.trim()
    if (wanted.isNullOrEmpty()) return byType
    return byType.filter { result ->
        result.tags.any { it.trim().equals(wanted, ignoreCase = true) }
    }
}

/** `★ 8.4` for AniList's 0-100 score, one decimal and locale-independent; null when unrated. */
internal fun chartScoreLabel(score: Int): String? =
    if (score <= 0) null else "★ ${String.format(java.util.Locale.US, "%.1f", score / 10.0)}"

/**
 * The grid and its tag options in one pass. Options come from [allResults],
 * never from the filtered grid, so narrowing the grid cannot hide tags the
 * user may want to switch to.
 */
internal fun chartView(
    allResults: List<MetadataResult>,
    sort: SeasonalSort,
    type: ChartTypeFilter,
    tag: String?,
): Pair<List<MetadataResult>, List<String>> =
    filterChartResults(sort.sorted(allResults), type, tag) to chartTagOptions(allResults)

/**
 * Merges successive AniList chart pages into one lineup, dropping
 * repeated (source, type, sourceId) rows if pages overlap. Rows with a
 * blank sourceId have no identity to dedupe on and are all kept.
 */
internal fun mergeChartPages(pages: List<List<MetadataResult>>): List<MetadataResult> =
    pages.flatten().withIndex().distinctBy { (index, result) ->
        if (result.sourceId.isBlank()) "blank-$index"
        else "${result.source}-${result.type}-${result.sourceId}"
    }.map { it.value }

/**
 * Fetches chart pages until [maxPages], the last page, or an empty page.
 * A failure on page 1 fails the whole load; a later page failing keeps the
 * pages already fetched (most of the season beats an error grid).
 */
internal fun collectChartPages(
    maxPages: Int,
    fetch: (Int) -> Pair<List<MetadataResult>, Boolean>,
): List<MetadataResult> {
    val pages = mutableListOf<List<MetadataResult>>()
    var page = 1
    while (page <= maxPages.coerceAtLeast(1)) {
        val fetched = runCatching { fetch(page) }.getOrElse { error ->
            if (page == 1) throw error
            break
        }
        val (results, hasNext) = fetched
        pages += results
        if (!hasNext || results.isEmpty()) break
        page++
    }
    return mergeChartPages(pages)
}
