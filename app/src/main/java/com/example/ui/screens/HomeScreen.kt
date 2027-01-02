package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.CategorySection
import com.example.data.model.MovieSubject
import com.example.data.model.RankingCategory
import com.example.data.network.OttPlatform
import com.example.data.network.ScheduleApiClient
import com.example.data.network.ScheduleCategory
import com.example.data.network.ScheduleEntry
import com.example.data.network.TmdbOttService
import com.example.ui.components.DashboardShimmerScreen
import com.example.ui.components.LoklokContentRow
import com.example.ui.components.LoklokQuickChipData
import com.example.ui.components.LoklokQuickChipRow
import com.example.ui.components.LoklokSectionHeader
import com.example.ui.components.LoklokTopBar
import com.example.ui.components.LoklokTopTenRow
import com.example.ui.components.LoklokUpcomingRow
import com.example.ui.components.MovieGridItem
import com.example.ui.components.stripEmojis
import com.example.ui.theme.*
import com.example.ui.viewmodel.MovieViewModel
import com.example.util.ReminderStore
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class HomeRail(
    val title: String,
    val items: List<MovieSubject>,
    val section: CategorySection?
)

@Composable
fun HomeScreen(
    viewModel: MovieViewModel,
    sharedHazeState: HazeState? = null,
    onOpenSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenTitle: (String) -> Unit = { viewModel.searchQuery = it }
) {
    val trending by viewModel.trendingMovies.collectAsState()
    val categoryMovies by viewModel.categoryMovies.collectAsState()
    val categorySections by viewModel.categorySections.collectAsState()
    val history by viewModel.historyList.collectAsState()
    val context = LocalContext.current

    var selectedHomeFilter by remember { mutableStateOf("Semua") }
    var selectedHomeTab by remember { mutableStateOf("Beranda") }
    var upcomingEntries by remember { mutableStateOf<List<ScheduleEntry>>(emptyList()) }

    val reminderPrefs = remember {
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE)
    }
    var remindedIds by remember {
        mutableStateOf(ReminderStore.readKeys(reminderPrefs))
    }

    var selectedCatalogSection by remember { mutableStateOf<CategorySection?>(null) }
    var filterSheetConfig by remember { mutableStateOf<Triple<Int, String, String>?>(null) }
    var selectedCollectionItem by remember { mutableStateOf<Pair<CategorySection, MovieSubject>?>(null) }
    var selectedStaffItem by remember { mutableStateOf<MovieSubject?>(null) }
    var selectedOttPlatform by remember { mutableStateOf<OttPlatform?>(null) }

    LaunchedEffect(Unit) {
        upcomingEntries = coroutineScope {
            val day1 = async<List<ScheduleEntry>>(Dispatchers.IO) {
                try {
                    ScheduleApiClient.fetchScheduleForDay(1, ScheduleCategory.ALL)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val day2 = async<List<ScheduleEntry>>(Dispatchers.IO) {
                try {
                    ScheduleApiClient.fetchScheduleForDay(2, ScheduleCategory.ALL)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            (day1.await() + day2.await())
                .distinctBy { it.id }
                .sortedBy { it.airingAtSeconds }
                .distinctBy { ReminderStore.titleKey(it.title) }
                .take(16)
        }
    }

    LaunchedEffect(upcomingEntries) {
        if (upcomingEntries.isNotEmpty()) {
            val migrated = ReminderStore.migrateLegacyKeys(remindedIds, upcomingEntries)
            if (migrated != remindedIds) {
                remindedIds = migrated
                ReminderStore.writeKeys(reminderPrefs, migrated)
            }
        }
    }

    val validSections = remember(categorySections) {
        categorySections.filter { sec ->
            val shape = sec.cardShape.uppercase()
            val t = sec.title.lowercase()
            sec.items.isNotEmpty() &&
            shape !in setOf("CHIP", "STAR", "WIDE", "TALL_CARD", "RANKED", "SINGLE_IMAGE", "SQUARE") &&
            !sec.type.contains("BANNER", ignoreCase = true) &&
            !sec.type.contains("SPOTLIGHT", ignoreCase = true) &&
            !sec.type.contains("SINGLE_IMAGE", ignoreCase = true) &&
            !t.contains("banner") &&
            !t.contains("spotlight") &&
            !t.contains("short") &&
            !t.contains("join us") &&
            !t.contains("watch on tv") &&
            !t.contains("get free premium") &&
            !t.contains("diwali") &&
            !t.contains("offer") &&
            !t.contains("kategori") &&
            !t.contains("category") &&
            !t.contains("gratis") &&
            !t.contains("top 10 tahun") &&
            !t.contains("free now") &&
            !t.contains("must-see") &&
            stripEmojis(sec.title).isNotBlank()
        }
    }

    val bannerMovies = remember(categorySections, categoryMovies, validSections) {
        val bannerSec = categorySections.firstOrNull {
            it.type.contains("BANNER", ignoreCase = true) || it.title.contains("Banner", ignoreCase = true) ||
            it.type.contains("SPOTLIGHT", ignoreCase = true) || it.title.contains("Spotlight", ignoreCase = true)
        }
        val filteredBannerItems = bannerSec?.items?.filter { b ->
            b.id.isNotBlank() && b.id != "0" &&
            !b.name.contains("Diwali", ignoreCase = true) &&
            !b.name.contains("Offer", ignoreCase = true) &&
            !b.name.contains("Premium", ignoreCase = true) &&
            !b.name.contains("TV", ignoreCase = true) &&
            !b.name.contains("Join", ignoreCase = true)
        } ?: emptyList()

        if (filteredBannerItems.isNotEmpty()) {
            filteredBannerItems
        } else if (categoryMovies.isNotEmpty()) {
            categoryMovies.take(5)
        } else if (validSections.isNotEmpty()) {
            validSections.first().items.take(5)
        } else {
            emptyList()
        }
    }

    if (selectedCatalogSection != null) {
        AllCatalogScreen(
            section = selectedCatalogSection,
            viewModel = viewModel,
            onBack = { selectedCatalogSection = null }
        )
    } else if (selectedOttPlatform != null) {
        OttHubScreen(
            platform = selectedOttPlatform!!,
            viewModel = viewModel,
            onBack = { selectedOttPlatform = null }
        )
    } else if (viewModel.isDashboardLoading || (viewModel.isCategoryLoading && bannerMovies.isEmpty() && validSections.isEmpty() && categoryMovies.isEmpty())) {
        DashboardShimmerScreen()
    } else {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val localHazeState = sharedHazeState ?: remember { HazeState() }
        val headerGlassFraction by remember {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 220f).coerceIn(0f, 1f)
            }
        }

        fun matchesAnime(m: MovieSubject): Boolean {
            val g = m.genres.joinToString(" ").lowercase()
            val t = m.name.lowercase()
            val d = m.description.lowercase()
            return g.contains("anime") || t.contains("anime") || g.contains("animation") || d.contains("japanese")
        }

        fun matchesDonghua(m: MovieSubject): Boolean {
            val g = m.genres.joinToString(" ").lowercase()
            val t = m.name.lowercase()
            val d = m.description.lowercase()
            val dub = m.dubs.joinToString(" ").lowercase()
            return g.contains("donghua") || t.contains("donghua") || d.contains("chinese") || dub.contains("mandarin") || dub.contains("chinese")
        }

        fun validPool(list: List<MovieSubject>): List<MovieSubject> = list.filter {
            it.id.isNotBlank() &&
            it.itemType.uppercase() !in setOf("FILTER", "STAFF") &&
            (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank())
        }.distinctBy { it.id.removePrefix("moviebox_").lowercase() }

        fun applyTypeFilter(list: List<MovieSubject>, filter: String): List<MovieSubject> = when (filter) {
            "Anime" -> list.filter { matchesAnime(it) }.ifEmpty { list }
            "Donghua" -> list.filter { matchesDonghua(it) }.ifEmpty { list }
            "Film" -> list.filter { !it.isTvShow }.ifEmpty { list }
            "Series" -> list.filter { it.isTvShow }.ifEmpty { list }
            else -> list
        }

        val allPool = remember(trending, categoryMovies, validSections) {
            validPool(
                buildList {
                    addAll(trending)
                    addAll(categoryMovies)
                    validSections.forEach { addAll(it.items) }
                }
            )
        }

        val chipFilterLabels = remember { setOf("semua", "film", "series", "anime", "donghua") }
        val homeTabs = remember(validSections, chipFilterLabels) {
            val curated = validSections.mapNotNull { sec ->
                val clean = stripEmojis(sec.title).trim()
                val itemCount = validPool(sec.items).size
                if (clean.length in 3..18 && itemCount >= 4 && clean.lowercase() !in chipFilterLabels) {
                    clean
                } else {
                    null
                }
            }.distinctBy { it.lowercase() }.take(6)
            listOf("Beranda") + curated
        }
        LaunchedEffect(homeTabs, selectedHomeTab) {
            if (homeTabs.none { it.equals(selectedHomeTab, ignoreCase = true) }) {
                selectedHomeTab = "Beranda"
            }
        }
        val activeSection = if (selectedHomeTab == "Beranda") {
            null
        } else {
            validSections.firstOrNull {
                stripEmojis(it.title).trim().equals(selectedHomeTab, ignoreCase = true)
            }
        }

        val basePool = remember(activeSection, allPool) {
            if (activeSection == null) allPool
            else validPool(activeSection.items).ifEmpty { allPool }
        }
        val filteredPool = remember(basePool, selectedHomeFilter) {
            applyTypeFilter(basePool, selectedHomeFilter)
        }

        val heroItems = remember(bannerMovies, filteredPool, selectedHomeFilter, activeSection) {
            when {
                activeSection != null -> filteredPool.take(6).ifEmpty { validPool(activeSection.items).take(6) }
                selectedHomeFilter != "Semua" -> filteredPool.take(6).ifEmpty { bannerMovies }
                else -> bannerMovies
            }
        }

        val topTenItems = remember(trending, filteredPool, allPool, basePool, selectedHomeFilter, activeSection) {
            val base = if (selectedHomeFilter == "Semua" && activeSection == null) {
                trending.filter { it.id.isNotBlank() && (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank()) } +
                    filteredPool + allPool
            } else {
                filteredPool + basePool
            }
            base.distinctBy { it.id.removePrefix("moviebox_").lowercase() }.take(10)
        }

        val curatedRails = remember(validSections, selectedHomeFilter, activeSection) {
            val source = if (activeSection != null) listOf(activeSection) else validSections
            source.mapNotNull { sec ->
                val title = stripEmojis(sec.title).trim()
                if (title.isBlank()) return@mapNotNull null
                val items = applyTypeFilter(validPool(sec.items), selectedHomeFilter).take(16)
                if (items.size < 3) null else HomeRail(title, items, sec)
            }.distinctBy { it.title.lowercase() }.take(8)
        }

        val fallbackRails = remember(filteredPool, selectedHomeFilter, activeSection) {
            val yearSorted = filteredPool.sortedByDescending {
                it.year?.filter { c -> c.isDigit() }?.take(4)?.toIntOrNull() ?: 0
            }.take(16)
            buildList {
                add(HomeRail("Rilis Terbaru", yearSorted, null))
                add(HomeRail("Film Populer", filteredPool.filter { !it.isTvShow }.take(16), null))
                add(HomeRail("Serial TV Populer", filteredPool.filter { it.isTvShow && !matchesAnime(it) && !matchesDonghua(it) }.take(16), null))
                add(HomeRail("Anime Populer", filteredPool.filter { matchesAnime(it) }.take(16), null))
                add(HomeRail("Donghua Populer", filteredPool.filter { matchesDonghua(it) }.take(16), null))
                add(HomeRail("Rekomendasi Untukmu", filteredPool.take(16), null))
            }.filter { it.items.size >= 3 }
        }

        val displayRails = remember(curatedRails, fallbackRails) {
            val extras = if (curatedRails.size >= 3) fallbackRails.take(2) else fallbackRails
            (curatedRails + extras)
                .distinctBy { it.title.lowercase() }
                .take(10)
        }

        val quickChips = remember {
            listOf(
                LoklokQuickChipData("Semua", "Semua", Icons.Filled.Apps),
                LoklokQuickChipData("Film", "Film", Icons.Filled.Movie),
                LoklokQuickChipData("Series", "Serial", Icons.Filled.Tv),
                LoklokQuickChipData("Anime", "Anime", Icons.Filled.Animation),
                LoklokQuickChipData("Donghua", "Donghua", Icons.Filled.MovieFilter)
            )
        }

        val railAccentColors = remember {
            listOf(CinematicRed, AccentAmber, ImdbGold, TextSecondary, CrimsonRed)
        }

        val toggleReminder: (ScheduleEntry) -> Unit = { entry ->
            val titleKey = ReminderStore.titleKey(entry.title)
            val updated = remindedIds.toMutableSet()
            if (titleKey in updated) {
                updated.remove(titleKey)
                updated.remove(entry.id)
                Toast.makeText(context, "Pengingat dihapus", Toast.LENGTH_SHORT).show()
            } else {
                updated.remove(entry.id)
                updated.add(titleKey)
                Toast.makeText(context, "Diingatkan: ${entry.title}", Toast.LENGTH_SHORT).show()
            }
            remindedIds = updated
            ReminderStore.writeKeys(reminderPrefs, updated)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianDark)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianDark)
                    .hazeSource(state = localHazeState),
                contentPadding = PaddingValues(bottom = 128.dp)
            ) {
                // 1. Hero Banner (full-bleed, Loklok style: title + dots only)
                if (heroItems.isNotEmpty()) {
                    item(key = "home_hero") {
                        val pagerState = rememberPagerState(pageCount = { heroItems.size })

                        LaunchedEffect(pagerState, heroItems) {
                            while (heroItems.isNotEmpty()) {
                                kotlinx.coroutines.delay(5000)
                                val nextPage = (pagerState.currentPage + 1) % heroItems.size
                                pagerState.animateScrollToPage(nextPage)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(400.dp)
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                val heroMovie = heroItems[page]
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { viewModel.selectSubject(heroMovie) }
                                ) {
                                    val optimalHeroUrl = remember(heroMovie.backdrop, heroMovie.poster) {
                                        val sourceUrl = heroMovie.backdrop?.ifBlank { null } ?: heroMovie.poster
                                        com.example.util.ImageOptimizer.getOptimalUrl(sourceUrl, 1080)
                                    }
                                    val heroAmbient = remember(heroMovie.averageHue) {
                                        com.example.util.ImageOptimizer.parseAverageHue(heroMovie.averageHue)
                                    }
                                    val heroPlaceholder = remember(heroMovie.blurHash, heroAmbient) {
                                        com.example.util.ImageOptimizer.getBlurHashPainter(heroMovie.blurHash, 30, 20)
                                            ?: androidx.compose.ui.graphics.painter.ColorPainter(heroAmbient)
                                    }

                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(optimalHeroUrl)
                                            .precision(coil.size.Precision.EXACT)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = heroMovie.name,
                                        placeholder = heroPlaceholder,
                                        error = heroPlaceholder,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colorStops = arrayOf(
                                                        0.00f to Color.Black.copy(alpha = 0.52f),
                                                        0.28f to Color.Transparent,
                                                        0.58f to Color.Transparent,
                                                        0.82f to Color.Black.copy(alpha = 0.62f),
                                                        1.00f to ObsidianDark
                                                    )
                                                )
                                            )
                                    )

                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 16.dp, end = 72.dp, bottom = 24.dp)
                                    ) {
                                        Text(
                                            text = stripEmojis(heroMovie.name),
                                            fontSize = 28.sp,
                                            lineHeight = 32.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = listOfNotNull(
                                            heroMovie.year?.takeIf { it.isNotBlank() },
                                            if (heroMovie.isTvShow) "Serial TV" else "Film",
                                            heroMovie.genres.firstOrNull()?.takeIf { it.isNotBlank() }
                                        ).joinToString("  •  ")
                                        if (meta.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = meta,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (heroItems.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 16.dp, bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(heroItems.size.coerceAtMost(8)) { idx ->
                                        val active = pagerState.currentPage == idx
                                        Box(
                                            modifier = Modifier
                                                .height(4.dp)
                                                .width(if (active) 16.dp else 4.dp)
                                                .clip(CircleShape)
                                                .background(if (active) Color.White else Color.White.copy(alpha = 0.4f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Quick type chips
                item(key = "home_quick_chips") {
                    LoklokQuickChipRow(
                        chips = quickChips,
                        selectedKey = selectedHomeFilter,
                        onSelect = { selectedHomeFilter = it },
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                // 3. Continue Watching (Lanjutkan Menonton)
                if (history.isNotEmpty()) {
                    item(key = "home_continue_watching") {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                            LoklokSectionHeader(
                                title = "Lanjutkan Menonton",
                                accentColor = CinematicRed
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(history.take(10), key = { "cw_${it.id}" }) { entry ->
                                    val progress = if (entry.totalTime > 0L) {
                                        (entry.seeTime.toFloat() / entry.totalTime.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    Column(
                                        modifier = Modifier
                                            .width(210.dp)
                                            .clickable {
                                                viewModel.selectSubject(
                                                    MovieSubject(
                                                        id = entry.subjectId,
                                                        name = entry.name,
                                                        poster = entry.poster,
                                                        backdrop = entry.poster,
                                                        isTvShow = entry.isTvShow
                                                    )
                                                )
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(118.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ObsidianCard)
                                                .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                        ) {
                                            AsyncImage(
                                                model = entry.poster,
                                                contentDescription = entry.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (progress > 0f) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .background(Color.White.copy(alpha = 0.22f))
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(progress)
                                                            .fillMaxHeight()
                                                            .background(CinematicRed)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = stripEmojis(entry.name),
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = if (entry.episode > 0) "Episode ${entry.episode}" else "Film"
                                        Text(
                                            text = sub,
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Top 10 (rank badge + status overlay)
                if (topTenItems.isNotEmpty()) {
                    item(key = "home_top_ten") {
                        LoklokTopTenRow(
                            items = topTenItems,
                            onItemClick = { viewModel.selectSubject(it) },
                            accentColor = CinematicRed
                        )
                    }
                }

                // 5. Curated rails + generic fallback, with Segera Hadir inserted after two rails
                val upcomingInsertIndex = minOf(2, displayRails.size)
                displayRails.forEachIndexed { idx, rail ->
                    if (idx == upcomingInsertIndex && upcomingEntries.isNotEmpty()) {
                        item(key = "home_upcoming") {
                            LoklokUpcomingRow(
                                entries = upcomingEntries,
                                remindedIds = remindedIds,
                                onToggleRemind = { toggleReminder(it) },
                                onEntryClick = { onOpenTitle(it.title) },
                                accentColor = AccentAmber
                            )
                        }
                    }
                    item(key = "home_rail_${idx}_${rail.title}") {
                        val section = rail.section
                        val seeAllAction: (() -> Unit)? = if (section != null) {
                            { selectedCatalogSection = section }
                        } else {
                            null
                        }
                        LoklokContentRow(
                            title = rail.title,
                            items = rail.items,
                            accentColor = railAccentColors[idx % railAccentColors.size],
                            onItemClick = { viewModel.selectSubject(it) },
                            onSeeAll = seeAllAction
                        )
                    }
                }
                if (upcomingInsertIndex == displayRails.size && upcomingEntries.isNotEmpty()) {
                    item(key = "home_upcoming") {
                        LoklokUpcomingRow(
                            entries = upcomingEntries,
                            remindedIds = remindedIds,
                            onToggleRemind = { toggleReminder(it) },
                            onEntryClick = { onOpenTitle(it.title) },
                            accentColor = AccentAmber
                        )
                    }
                }

                // Fallback when catalog is empty or loading
                if (allPool.isEmpty()) {
                    if (viewModel.isCategoryLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = CinematicRed,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 80.dp, bottom = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WifiOff,
                                        contentDescription = "Connection issue",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(54.dp)
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "Unable to load feed",
                                        color = TextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Check network or switch provider in Settings",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = { viewModel.refreshAllTabs(forceNetwork = true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CinematicRed),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Retry", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom space padding for floating nav
                item(key = "home_bottom_spacer") {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }

            // Sticky Loklok-style top tab bar over the hero
            LoklokTopBar(
                tabs = homeTabs,
                selectedTab = homeTabs.indexOfFirst { it.equals(selectedHomeTab, ignoreCase = true) }.coerceAtLeast(0),
                onSelectTab = { idx -> selectedHomeTab = homeTabs.getOrElse(idx) { "Beranda" } },
                onSearchClick = onOpenSearch,
                onMenuClick = onOpenSettings,
                hazeState = localHazeState,
                glassFraction = headerGlassFraction,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    filterSheetConfig?.let { (chId, genre, country) ->
        MovieBoxFilterSheet(
            initialChannelId = chId,
            initialGenre = genre,
            initialCountry = country,
            viewModel = viewModel,
            onSelectSubject = {
                filterSheetConfig = null
                viewModel.selectSubject(it)
            },
            onDismiss = { filterSheetConfig = null }
        )
    }

    selectedCollectionItem?.let { (sec, item) ->
        val rawId = Regex("""[?&](?:id|opId|playlistId|rankingListId|categoryType)=([^&]+)""")
            .find(item.deepLink)?.groupValues?.getOrNull(1)
            ?: item.id.ifBlank { sec.rankingListId }
        val kind = when {
            item.deepLink.contains("ranking", ignoreCase = true) || sec.cardShape == "RANKED" -> "RANKING"
            item.deepLink.contains("playlist", ignoreCase = true) -> "PLAYLIST"
            item.deepLink.contains("/home/category", ignoreCase = true) || item.deepLink.contains("categoryType=", ignoreCase = true) -> "CATEGORY"
            else -> "COLLECTION"
        }
        MovieBoxCollectionSheet(
            id = rawId,
            kind = kind,
            title = item.name.ifBlank { sec.title },
            fallbackBanner = item.backdrop ?: item.poster,
            viewModel = viewModel,
            onSelectSubject = {
                selectedCollectionItem = null
                viewModel.selectSubject(it)
            },
            onDismiss = { selectedCollectionItem = null }
        )
    }

    selectedStaffItem?.let { staff ->
        MovieBoxStaffSheet(
            staffId = staff.id,
            fallbackName = staff.name,
            fallbackAvatar = staff.poster,
            viewModel = viewModel,
            onSelectSubject = {
                selectedStaffItem = null
                viewModel.selectSubject(it)
            },
            onDismiss = { selectedStaffItem = null }
        )
    }
}

/**
 * Euthopiar-inspired "Top 10 today" Row with giant crimson numerals peeking behind rounded 2:3 posters.
 */
@Composable
fun KuneplayTopTenRow(
    items: List<MovieSubject>,
    onItemClick: (MovieSubject) -> Unit
) {
    if (items.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CinematicRed)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Top 10 today",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Updated daily",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items.take(10), key = { idx, it -> "top10_${idx}_${it.id}" }) { index, movie ->
                val rank = index + 1
                val peekWidth = if (rank >= 10) 64.dp else 44.dp
                Box(
                    modifier = Modifier
                        .width(142.dp + peekWidth)
                        .height(212.dp)
                        .clickable { onItemClick(movie) }
                ) {
                    // Subtle ambient red radial glow behind numeral
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .align(Alignment.BottomStart)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        CinematicRed.copy(alpha = 0.28f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Giant crimson rank numeral
                    Text(
                        text = rank.toString(),
                        fontSize = if (rank >= 10) 94.sp else 112.sp,
                        fontWeight = FontWeight.Black,
                        color = CinematicRed.copy(alpha = 0.92f),
                        letterSpacing = if (rank >= 10) (-8).sp else 0.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 2.dp, bottom = 0.dp)
                    )

                    // Tall rounded 2:3 poster overlapping the right side of the numeral
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(142.dp)
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    ) {
                        val optimalUrl = remember(movie.poster) {
                            com.example.util.ImageOptimizer.getOptimalUrl(movie.poster, 400)
                        }
                        AsyncImage(
                            model = optimalUrl,
                            contentDescription = movie.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!movie.rating.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .border(1.dp, HairlineBorder, CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "★ ${movie.rating}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ImdbGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sleek OTT Platform Row placed directly below Hero Banner
 */
@Composable
fun OttPlatformRow(
    platforms: List<OttPlatform>,
    onPlatformClick: (OttPlatform) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 4.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(platforms, key = { it.id }) { platform ->
                Surface(
                    onClick = { onPlatformClick(platform) },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Image(
                        painter = painterResource(id = platform.iconRes),
                        contentDescription = platform.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}



@Composable
fun AllCatalogScreen(
    section: CategorySection? = null,
    viewModel: MovieViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val coroutineScope = rememberCoroutineScope()
    var catalogItems by remember(section) { mutableStateOf<List<com.example.data.model.MovieSubject>>(emptyList()) }
    var rankingCategories by remember(section) { mutableStateOf<List<RankingCategory>>(emptyList()) }
    var selectedRankingCatType by remember(section) {
        val dl = section?.deepLink ?: ""
        val initial = when {
            dl.contains("category=") -> dl.substringAfter("category=").substringBefore("&")
            dl.contains("categoryType=") -> dl.substringAfter("categoryType=").substringBefore("&")
            else -> null
        }
        mutableStateOf(initial)
    }
    var isLoadingCatalog by remember(section) { mutableStateOf(false) }
    var isAppendingPage by remember(section) { mutableStateOf(false) }
    var currentPage by remember(section) { mutableStateOf(1) }
    var canLoadMore by remember(section) { mutableStateOf(true) }

    val isAniFamBrowse = remember(section, viewModel.isAniFam) {
        viewModel.isAniFam && section?.deepLink?.startsWith("anifam://browse") == true
    }

    val isMovieBoxPlaylist = remember(section, viewModel.isAniFam) {
        section != null && !viewModel.isAniFam && (
            section.deepLink.contains("playlist", ignoreCase = true) ||
            section.deepLink.contains("label=", ignoreCase = true) ||
            section.deepLink.contains("recType=", ignoreCase = true)
        )
    }

    val isMovieBoxGenreTop = remember(section, viewModel.isAniFam, isMovieBoxPlaylist) {
        section != null && !viewModel.isAniFam && !isMovieBoxPlaylist && (
            section.deepLink.contains("/home/category", ignoreCase = true) ||
            section.deepLink.contains("categoryType=", ignoreCase = true)
        )
    }

    val isMovieBoxRanking = remember(section, viewModel.isAniFam, isMovieBoxGenreTop, isMovieBoxPlaylist) {
        section != null && !viewModel.isAniFam && !isMovieBoxGenreTop && !isMovieBoxPlaylist && (
            section.deepLink.contains("/rank/all", ignoreCase = true) ||
            section.deepLink.contains("rank_all", ignoreCase = true) ||
            section.type.equals("RANKING", ignoreCase = true) ||
            section.type.equals("RANKING_LIST_MULTI_TAB", ignoreCase = true)
        )
    }

    LaunchedEffect(section) {
        currentPage = 1
        canLoadMore = true
        if (isAniFamBrowse && section != null) {
            isLoadingCatalog = true
            try {
                val fullList = viewModel.getAniFamBrowseForSection(section, page = 1)
                if (fullList.isNotEmpty()) {
                    catalogItems = fullList
                    if (fullList.size < 10) {
                        canLoadMore = false
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                isLoadingCatalog = false
            }
        } else if (isMovieBoxPlaylist && section != null) {
            isLoadingCatalog = true
            try {
                val fullList = viewModel.getPlaylistContentForSection(section)
                if (fullList.isNotEmpty()) {
                    catalogItems = fullList
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                isLoadingCatalog = false
            }
        } else if (isMovieBoxGenreTop && section != null) {
            isLoadingCatalog = true
            try {
                val fullList = viewModel.getGenreTopForSection(section)
                if (fullList.isNotEmpty()) {
                    catalogItems = fullList
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                isLoadingCatalog = false
            }
        } else if (isMovieBoxRanking && section != null) {
            isLoadingCatalog = true
            try {
                val (fullList, cats) = viewModel.getRankingListWithCategoriesForSection(section)
                if (fullList.isNotEmpty()) {
                    catalogItems = fullList
                }
                if (cats.isNotEmpty()) {
                    rankingCategories = cats
                    if (selectedRankingCatType.isNullOrBlank() || cats.none { it.type == selectedRankingCatType }) {
                        selectedRankingCatType = cats.first().type
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                isLoadingCatalog = false
            }
        }
    }

    val displayList = remember(section, catalogItems) {
        if (catalogItems.isNotEmpty()) {
            catalogItems.distinctBy { it.id }
        } else {
            section?.items?.distinctBy { it.id } ?: emptyList()
        }
    }

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    // Smooth, reliable infinite scroll trigger using snapshotFlow without cancellation loops
    LaunchedEffect(gridState, isAniFamBrowse, section) {
        if (!isAniFamBrowse || section == null) return@LaunchedEffect

        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisibleIndex >= totalItems - 6
        }
        .distinctUntilChanged()
        .collect { shouldLoad ->
            if (shouldLoad && canLoadMore && !isAppendingPage && !isLoadingCatalog) {
                isAppendingPage = true
                try {
                    val nextPage = currentPage + 1
                    val moreItems = viewModel.getAniFamBrowseForSection(section, page = nextPage)
                    if (moreItems.isNotEmpty()) {
                        currentPage = nextPage
                        val currentList = if (catalogItems.isNotEmpty()) catalogItems else (section.items ?: emptyList())
                        catalogItems = (currentList + moreItems).distinctBy { it.id }
                        if (moreItems.size < 10) {
                            canLoadMore = false
                        }
                    } else {
                        canLoadMore = false
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    canLoadMore = false
                } finally {
                    isAppendingPage = false
                }
            }
        }
    }

    val screenTitle = section?.title?.ifBlank { "All Content" } ?: "All Content"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDark)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = screenTitle,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isLoadingCatalog || isAppendingPage) {
                Spacer(modifier = Modifier.width(10.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = CinematicRed,
                    strokeWidth = 2.dp
                )
            }
        }

        // MovieBox-style Ranking split layout when categories are present, otherwise 3-column grid
        if (rankingCategories.isNotEmpty() && section != null) {
            val activeCatName = rankingCategories.firstOrNull { it.type == selectedRankingCatType }?.name ?: screenTitle
            Row(modifier = Modifier.fillMaxSize()) {
                // Left category sidebar
                LazyColumn(
                    modifier = Modifier
                        .width(104.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF141418)),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(rankingCategories, key = { it.type }) { cat ->
                        val isSelected = cat.type == selectedRankingCatType
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) ObsidianDark else Color.Transparent)
                                .clickable {
                                    if (cat.type != selectedRankingCatType) {
                                        selectedRankingCatType = cat.type
                                        coroutineScope.launch {
                                            isLoadingCatalog = true
                                            try {
                                                val (items, _) = viewModel.getRankingListWithCategoriesForSection(section, cat.type)
                                                catalogItems = items
                                            } finally {
                                                isLoadingCatalog = false
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = 14.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(18.dp)
                                    .background(
                                        if (isSelected) Color(0xFF10B981) else Color.Transparent,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = cat.name,
                                color = if (isSelected) Color(0xFF10B981) else TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Right ranked cards list
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = activeCatName,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    if (isLoadingCatalog && displayList.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = CinematicRed)
                        }
                    } else if (displayList.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No items found", color = TextSecondary, fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 80.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(displayList, key = { _, m -> m.id }) { idx, movie ->
                                val rankNum = (idx + 1).toString().padStart(2, '0')
                                val badgeColor = when (idx) {
                                    0 -> Color(0xFFEC4899)
                                    1 -> Color(0xFFEA580C)
                                    2 -> Color(0xFFF59E0B)
                                    else -> Color(0xFF2563EB)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectSubject(movie) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(86.dp)
                                            .height(120.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ObsidianCard)
                                    ) {
                                        AsyncImage(
                                            model = com.example.util.ImageOptimizer.getOptimalUrl(movie.poster, 360),
                                            contentDescription = movie.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .background(
                                                    badgeColor,
                                                    RoundedCornerShape(bottomEnd = 8.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = if (idx < 3) "TOP\n$rankNum" else rankNum,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                lineHeight = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(120.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = movie.name,
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (!movie.rating.isNullOrBlank() && movie.rating != "0" && movie.rating != "0.0") {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Star,
                                                        contentDescription = null,
                                                        tint = AccentAmber,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = movie.rating,
                                                        color = AccentAmber,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.width(1.dp))
                                            }
                                            Button(
                                                onClick = { viewModel.selectSubject(movie) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF10B981)
                                                ),
                                                shape = RoundedCornerShape(6.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = "Play",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Play",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if ((isMovieBoxGenreTop || isMovieBoxPlaylist) && displayList.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    ) {
                        AsyncImage(
                            model = com.example.util.ImageOptimizer.getOptimalUrl(displayList.first().poster, 720),
                            contentDescription = screenTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.2f), ObsidianDark)
                                    )
                                )
                        )
                        Text(
                            text = screenTitle,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 16.dp)
                        )
                    }
                }
                itemsIndexed(displayList, key = { _, m -> m.id }) { idx, movie ->
                    val rankNum = (idx + 1).toString().padStart(2, '0')
                    val badgeColor = when (idx) {
                        0 -> Color(0xFFEC4899)
                        1 -> Color(0xFFEA580C)
                        2 -> Color(0xFFF59E0B)
                        else -> Color(0xFF2563EB)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectSubject(movie) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(130.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianCard)
                        ) {
                            AsyncImage(
                                model = com.example.util.ImageOptimizer.getOptimalUrl(movie.poster, 360),
                                contentDescription = movie.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .background(badgeColor, RoundedCornerShape(bottomEnd = 8.dp))
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (idx < 3) "TOP\n$rankNum" else rankNum,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = movie.name,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!movie.rating.isNullOrBlank() && movie.rating != "0" && movie.rating != "0.0") {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = AccentAmber,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = movie.rating,
                                            color = AccentAmber,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (movie.description.isNotBlank()) {
                                Text(
                                    text = movie.description,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { viewModel.selectSubject(movie) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Play",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } else if (displayList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 100.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                if (isLoadingCatalog) {
                    CircularProgressIndicator(color = CinematicRed)
                } else {
                    Text("No anime found", color = TextSecondary, fontSize = 14.sp)
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = displayList,
                    key = { it.id }
                ) { movie ->
                    MovieGridItem(movie = movie, modifier = Modifier.fillMaxWidth()) {
                        viewModel.selectSubject(movie)
                    }
                }

                if ((isLoadingCatalog || isAppendingPage) && displayList.isNotEmpty()) {
                    item(
                        key = "anifam_catalog_loading_indicator",
                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = CinematicRed,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }
        }
    }
}



