package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.data.network.OttPlatform
import com.example.data.network.TmdbOttService
import com.example.data.model.CategorySection
import com.example.data.model.MovieSubject
import com.example.data.model.RankingCategory
import com.example.ui.components.DashboardShimmerScreen
import com.example.ui.components.EuthopiarContentRow
import com.example.ui.components.EuthopiarMediaCard
import com.example.ui.components.EuthopiarTopHeaderBar
import com.example.ui.components.EuthopiarTopTenRow
import com.example.ui.components.MovieGridItem
import com.example.ui.components.stripEmojis
import com.example.ui.theme.*
import com.example.ui.viewmodel.MovieViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    viewModel: MovieViewModel,
    sharedHazeState: HazeState? = null
) {
    val trending by viewModel.trendingMovies.collectAsState()
    val categoryMovies by viewModel.categoryMovies.collectAsState()
    val categorySections by viewModel.categorySections.collectAsState()
    val favorites by viewModel.favoritesList.collectAsState()
    val history by viewModel.historyList.collectAsState()
    var selectedHomeFilter by remember { mutableStateOf("Semua") }

    var selectedCatalogSection by remember { mutableStateOf<CategorySection?>(null) }
    var filterSheetConfig by remember { mutableStateOf<Triple<Int, String, String>?>(null) }
    var selectedCollectionItem by remember { mutableStateOf<Pair<CategorySection, MovieSubject>?>(null) }
    var selectedStaffItem by remember { mutableStateOf<MovieSubject?>(null) }
    var selectedOttPlatform by remember { mutableStateOf<OttPlatform?>(null) }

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

        // Build unified clean catalog pool for Top 10 & curated Indonesian sections
        val allPool = remember(trending, categoryMovies, validSections) {
            buildList {
                addAll(trending)
                addAll(categoryMovies)
                validSections.forEach { addAll(it.items) }
            }.filter {
                it.id.isNotBlank() &&
                it.itemType.uppercase() !in setOf("FILTER", "STAFF") &&
                (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank())
            }.distinctBy { it.id.removePrefix("moviebox_").lowercase() }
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

        val filteredPool = remember(allPool, selectedHomeFilter) {
            when (selectedHomeFilter) {
                "Anime" -> allPool.filter { matchesAnime(it) }.ifEmpty { allPool }
                "Donghua" -> allPool.filter { matchesDonghua(it) }.ifEmpty { allPool }
                "Film" -> allPool.filter { !it.isTvShow }.ifEmpty { allPool }
                "Series" -> allPool.filter { it.isTvShow }.ifEmpty { allPool }
                else -> allPool
            }
        }

        val topTenItems = remember(trending, filteredPool, allPool) {
            (trending.filter { it.id.isNotBlank() && (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank()) } +
                filteredPool + allPool)
                .distinctBy { it.id.removePrefix("moviebox_").lowercase() }
                .take(10)
        }

        val newReleasesItems = remember(filteredPool) {
            filteredPool
                .sortedByDescending { it.year?.filter { c -> c.isDigit() }?.take(4)?.toIntOrNull() ?: 0 }
                .take(16)
        }

        val popularMoviesItems = remember(allPool) {
            allPool.filter { !it.isTvShow }.take(16)
        }

        val popularSeriesItems = remember(allPool) {
            allPool.filter { it.isTvShow && !matchesAnime(it) && !matchesDonghua(it) }.take(16)
        }

        val popularAnimeItems = remember(allPool) {
            allPool.filter { matchesAnime(it) }.take(16)
        }

        val popularDonghuaItems = remember(allPool) {
            allPool.filter { matchesDonghua(it) }.take(16)
        }

        val recommendedItems = remember(allPool, topTenItems) {
            val topIds = topTenItems.map { it.id.removePrefix("moviebox_").lowercase() }.toSet()
            allPool.filterNot { it.id.removePrefix("moviebox_").lowercase() in topIds }
                .ifEmpty { allPool }
                .take(16)
        }

        val heroItems = remember(bannerMovies, filteredPool, selectedHomeFilter) {
            if (selectedHomeFilter == "Semua") bannerMovies
            else filteredPool.take(6).ifEmpty { bannerMovies }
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
            // 1. Category Navigation (Semua, Anime, Donghua, Film, Series) below Header
            item(key = "home_category_nav") {
                val filterTabs = listOf("Semua", "Anime", "Donghua", "Film", "Series")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 56.dp, bottom = 6.dp)
                ) {
                    items(filterTabs) { label ->
                        val isSelected = selectedHomeFilter == label
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { selectedHomeFilter = label }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.White else TextTertiary,
                                fontSize = if (isSelected) 15.sp else 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White else Color.Transparent)
                            )
                        }
                    }
                }
            }

            // 2. Hero Banner (Full-bleed Carousel, Euthopiar OLED style)
            if (heroItems.isNotEmpty()) {
                item(key = "home_hero") {
                    val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { heroItems.size })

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
                            .height(430.dp)
                    ) {
                        androidx.compose.foundation.pager.HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val heroMovie = heroItems[page]
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { viewModel.selectSubject(heroMovie) }
                            ) {
                                val optimalHeroUrl = androidx.compose.runtime.remember(heroMovie.backdrop, heroMovie.poster) {
                                    val sourceUrl = heroMovie.backdrop?.ifBlank { null } ?: heroMovie.poster
                                    com.example.util.ImageOptimizer.getOptimalUrl(sourceUrl, 1080)
                                }
                                val heroAmbient = androidx.compose.runtime.remember(heroMovie.averageHue) {
                                    com.example.util.ImageOptimizer.parseAverageHue(heroMovie.averageHue)
                                }
                                val heroPlaceholder = androidx.compose.runtime.remember(heroMovie.blurHash, heroAmbient) {
                                    com.example.util.ImageOptimizer.getBlurHashPainter(heroMovie.blurHash, 30, 20)
                                        ?: androidx.compose.ui.graphics.painter.ColorPainter(heroAmbient)
                                }

                                AsyncImage(
                                    model = coil.request.ImageRequest.Builder(LocalContext.current)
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

                                // Multi-stop OLED fade scrim
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colorStops = arrayOf(
                                                    0.00f to Color.Black.copy(alpha = 0.55f),
                                                    0.22f to Color.Transparent,
                                                    0.48f to Color.Transparent,
                                                    0.72f to Color.Black.copy(alpha = 0.55f),
                                                    0.88f to Color.Black.copy(alpha = 0.88f),
                                                    1.00f to ObsidianDark
                                                )
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 16.dp, end = 34.dp, bottom = 18.dp)
                                ) {
                                    // Hero Title
                                    Text(
                                        text = heroMovie.name,
                                        fontSize = 30.sp,
                                        lineHeight = 34.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Compact Metadata Row (Year • Type • IMDb badge • Rating)
                                    val hasMetadata = !heroMovie.year.isNullOrBlank() || !heroMovie.rating.isNullOrBlank() || heroMovie.genres.isNotEmpty()
                                    if (hasMetadata) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (!heroMovie.year.isNullOrBlank()) {
                                                Text(
                                                    text = heroMovie.year,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = TextSecondary
                                                )
                                            }
                                            if (!heroMovie.year.isNullOrBlank() && heroMovie.genres.isNotEmpty()) {
                                                Text(text = "•", fontSize = 12.sp, color = TextTertiary)
                                            }
                                            if (heroMovie.genres.isNotEmpty()) {
                                                Text(
                                                    text = heroMovie.genres.first(),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = TextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                            if (!heroMovie.rating.isNullOrBlank()) {
                                                Text(text = "•", fontSize = 12.sp, color = TextTertiary)
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(ImdbGold)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "IMDb",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.Black
                                                    )
                                                }
                                                Text(
                                                    text = "${heroMovie.rating}/10",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPrimary
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Euthopiar-style Action Row: Solid White Play + Outlined Details + Circular Watchlist "+"
                                    val isFav = favorites.any {
                                        it.id == heroMovie.id || it.id == "moviebox_${heroMovie.id}" ||
                                        it.id.removePrefix("moviebox_") == heroMovie.id.removePrefix("moviebox_")
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = { viewModel.selectSubject(heroMovie) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = Color.Black
                                            ),
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                            modifier = Modifier.weight(1f).height(46.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Putar",
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Putar", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }

                                        OutlinedButton(
                                            onClick = { viewModel.selectSubject(heroMovie) },
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = Color.Black.copy(alpha = 0.45f),
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                                            modifier = Modifier.height(46.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Info,
                                                contentDescription = "Detail",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Detail", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(if (isFav) CinematicRed.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.45f))
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isFav) CinematicRed else Color.White.copy(alpha = 0.24f),
                                                    shape = CircleShape
                                                )
                                                .clickable { viewModel.toggleFavorite(heroMovie) }
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Check else Icons.Filled.Add,
                                                contentDescription = if (isFav) "Tersimpan di Daftar Tonton" else "Tambah ke Daftar Tonton",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Vertical pagination dots on the far right edge
                        if (heroItems.size > 1) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 10.dp)
                            ) {
                                repeat(heroItems.size.coerceAtMost(8)) { idx ->
                                    val active = pagerState.currentPage == idx
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(if (active) 16.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(if (active) Color.White else Color.White.copy(alpha = 0.35f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Continue Watching (Lanjutkan Menonton)
            if (history.isNotEmpty()) {
                item(key = "home_continue_watching") {
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        com.example.ui.components.EuthopiarSectionHeader(
                            title = "Lanjutkan Menonton"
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

            // 4. Top 10 Today (10 Teratas Hari Ini — full 10 unique items)
            if (topTenItems.isNotEmpty()) {
                item(key = "home_top_ten") {
                    EuthopiarTopTenRow(
                        items = topTenItems,
                        title = "10 Teratas Hari Ini",
                        subtitle = "Diperbarui setiap hari",
                        onItemClick = { viewModel.selectSubject(it) }
                    )
                }
            }

            // 5. Rilis Terbaru (New Releases)
            if (newReleasesItems.isNotEmpty()) {
                item(key = "home_new_releases") {
                    EuthopiarContentRow(
                        title = "Rilis Terbaru",
                        items = newReleasesItems,
                        onItemClick = { viewModel.selectSubject(it) }
                    )
                }
            }

            // 6. Film Populer (Popular Movies)
            if (popularMoviesItems.isNotEmpty()) {
                item(key = "home_popular_movies") {
                    EuthopiarContentRow(
                        title = "Film Populer",
                        items = popularMoviesItems,
                        onItemClick = { viewModel.selectSubject(it) }
                    )
                }
            }

            // 7. Serial TV Populer (Popular TV Series)
            if (popularSeriesItems.isNotEmpty()) {
                item(key = "home_popular_series") {
                    EuthopiarContentRow(
                        title = "Serial TV Populer",
                        items = popularSeriesItems,
                        onItemClick = { viewModel.selectSubject(it) }
                    )
                }
            }

            // 8. Anime Populer (Popular Anime)
            if (popularAnimeItems.isNotEmpty()) {
                item(key = "home_popular_anime") {
                    EuthopiarContentRow(
                        title = "Anime Populer",
                        items = popularAnimeItems,
                        onItemClick = { viewModel.selectSubject(it) }
                    )
                }
            }

            // 9. Donghua Populer (Popular Donghua)
            if (popularDonghuaItems.isNotEmpty()) {
                item(key = "home_popular_donghua") {
                    EuthopiarContentRow(
                        title = "Donghua Populer",
                        items = popularDonghuaItems,
                        onItemClick = { viewModel.selectSubject(it) }
                    )
                }
            }

            // 10. Rekomendasi Untukmu (Recommended for You)
            if (recommendedItems.isNotEmpty()) {
                item(key = "home_recommended") {
                    EuthopiarContentRow(
                        title = "Rekomendasi Untukmu",
                        items = recommendedItems,
                        onItemClick = { viewModel.selectSubject(it) }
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

            // Bottom space padding for floating glass pill nav
            item(key = "home_bottom_spacer") {
                Spacer(modifier = Modifier.height(100.dp))
            }
        }

        // Sticky frosted-glass top header bar (Euthopiar TopHeaderBar)
        EuthopiarTopHeaderBar(
            hazeState = localHazeState,
            glassFraction = headerGlassFraction,
            title = "KUNEPLAY"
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



