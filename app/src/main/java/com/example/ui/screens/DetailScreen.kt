package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.Episode
import com.example.ui.components.EuthopiarImdbBadge
import com.example.ui.components.EuthopiarMediaCard
import com.example.ui.components.UniversalDownloadSheet
import com.example.ui.components.formatImdbScoreValue
import com.example.ui.components.stripEmojis
import com.example.ui.theme.*
import com.example.ui.viewmodel.MovieViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(viewModel: MovieViewModel) {
    val subject = viewModel.selectedSubject ?: return
    val isFav by viewModel.isFavoriteFlow(subject.id).collectAsState(false)
    val context = LocalContext.current
    var downloadOptions by remember(subject.id) { mutableStateOf<com.example.download.DownloadOptions?>(null) }
    var isPreparingDownload by remember(subject.id) { mutableStateOf(false) }
    val downloadScope = rememberCoroutineScope()

    val defaultTab = if (subject.isTvShow) "episode" else "detail"
    var activeTab by remember(subject.id) { mutableStateOf(defaultTab) }
    var selectedRangeIndex by remember(subject.id, viewModel.selectedSeason) { mutableStateOf(0) }

    fun openDownloadSheet(episode: Episode? = null) {
        if (isPreparingDownload) return
        isPreparingDownload = true
        downloadScope.launch {
            val options = runCatching { viewModel.prepareDownloadOptions(subject, episode) }.getOrNull()
            isPreparingDownload = false
            if (options == null) {
                Toast.makeText(
                    context,
                    "Pilihan unduhan belum tersedia untuk judul ini",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                downloadOptions = options
            }
        }
    }

    fun triggerPlay() {
        if ((viewModel.isCastle || viewModel.isAniFam) && !viewModel.refreshPremiumUnlockStatus()) {
            viewModel.showSupportDialog = true
            return
        }
        if (subject.isTvShow) {
            val firstEp = viewModel.episodesList.firstOrNull()
            if (firstEp != null) {
                viewModel.selectEpisode(firstEp)
            } else {
                Toast.makeText(context, "Episode sedang dimuat...", Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.selectMovieDirect()
        }
    }

    BackHandler {
        viewModel.selectedSubject = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDark)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            // 1. Full-bleed Backdrop smoothly fading into OLED #000000
            item(key = "detail_backdrop") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    val optimalBackdropUrl = remember(subject.backdrop, subject.poster) {
                        val sourceUrl = subject.backdrop?.ifBlank { null } ?: subject.poster
                        com.example.util.ImageOptimizer.getOptimalUrl(sourceUrl, 1080)
                    }
                    val ambientColor = remember(subject.averageHue) {
                        com.example.util.ImageOptimizer.parseAverageHue(subject.averageHue)
                    }
                    val placeholderPainter = remember(subject.blurHash, ambientColor) {
                        com.example.util.ImageOptimizer.getBlurHashPainter(subject.blurHash, 30, 20)
                            ?: ColorPainter(ambientColor)
                    }

                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(optimalBackdropUrl)
                            .memoryCacheKey(optimalBackdropUrl)
                            .diskCacheKey(optimalBackdropUrl)
                            .precision(Precision.EXACT)
                            .crossfade(true)
                            .build(),
                        contentDescription = subject.name,
                        contentScale = ContentScale.Crop,
                        placeholder = placeholderPainter,
                        error = placeholderPainter,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Black.copy(alpha = 0.50f),
                                        0.35f to Color.Transparent,
                                        0.70f to Color.Black.copy(alpha = 0.55f),
                                        1.00f to ObsidianDark
                                    )
                                )
                            )
                    )

                    // Circular dark glass Back button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(top = 12.dp, start = 16.dp)
                            .size(40.dp)
                            .align(Alignment.TopStart)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable { viewModel.selectedSubject = null }
                            .testTag("detail_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 2. Title, metadata chips, full-width white Putar pill, icon actions, synopsis
            item(key = "detail_header_info") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = stripEmojis(subject.name),
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Year • Type/Seasons • Genre
                    val metaParts = buildList {
                        if (!subject.year.isNullOrBlank() && subject.year != "Not available") add(subject.year)
                        if (subject.isTvShow) {
                            val sCount = viewModel.seasonsList.size
                            add(if (sCount > 0) "$sCount Musim" else "Serial TV")
                        } else if (!subject.duration.isNullOrBlank() && subject.duration != "Not available") {
                            add(subject.duration)
                        } else {
                            add("Film")
                        }
                        if (subject.genres.isNotEmpty()) add(subject.genres.first())
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString("  •  "),
                            fontSize = 13.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Compact bordered metadata badges (HD, IMDb score)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianCard)
                                .border(0.75.dp, HairlineBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "HD",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        val score = formatImdbScoreValue(subject.rating)
                        if (score != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianCard)
                                    .border(0.75.dp, HairlineBorder, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                EuthopiarImdbBadge(height = 10.dp)
                                Text(
                                    text = score,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Primary full-width solid white Putar pill button (Euthopiar style)
                    Button(
                        onClick = { triggerPlay() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("play_movie_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Putar",
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (subject.isTvShow) "Putar Episode 1" else "Putar",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Action Icon Row (Daftar Tonton, Unduh, Bagikan, Cast)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        DetailActionOrb(
                            icon = if (isFav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            label = if (isFav) "Tersimpan" else "Simpan",
                            tint = if (isFav) CinematicRed else Color.White,
                            onClick = { viewModel.toggleFavorite(subject) }
                        )
                        DetailActionOrb(
                            icon = Icons.Filled.Download,
                            label = if (isPreparingDownload) "Memuat..." else "Unduh",
                            tint = Color.White,
                            onClick = {
                                if ((viewModel.isCastle || viewModel.isAniFam) && !viewModel.refreshPremiumUnlockStatus()) {
                                    viewModel.showSupportDialog = true
                                } else {
                                    openDownloadSheet(if (subject.isTvShow) viewModel.episodesList.firstOrNull() else null)
                                }
                            }
                        )
                        DetailActionOrb(
                            icon = Icons.Filled.Share,
                            label = "Bagikan",
                            tint = Color.White,
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Menonton ${subject.name} di Kuneplay")
                                }
                                context.startActivity(Intent.createChooser(send, "Bagikan"))
                            }
                        )
                        DetailActionOrb(
                            icon = Icons.Filled.Tv,
                            label = "TV",
                            tint = Color.White,
                            onClick = {
                                Toast.makeText(
                                    context,
                                    "Buka pemutar untuk menghubungkan ke TV",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Synopsis
                    Text(
                        text = subject.description.ifBlank { "Belum ada sinopsis untuk judul ini." },
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Clean Tab Bar: Episode | Detail & Pemeran | Serupa
                    val tabs = buildList {
                        if (subject.isTvShow) add("episode" to "Episode")
                        add("detail" to "Detail & Pemeran")
                        if (viewModel.detailRecommendations.isNotEmpty()) add("serupa" to "Serupa")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        tabs.forEach { (key, label) ->
                            val selected = activeTab == key
                            Column(
                                modifier = Modifier
                                    .clickable { activeTab = key }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else TextTertiary,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 48.dp else 0.dp)
                                        .height(2.dp)
                                        .background(if (selected) Color.White else Color.Transparent)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = HairlineBorder,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
            }

            // 3. Tab Content
            when (activeTab) {
                "episode" -> {
                    if (viewModel.seasonsList.isNotEmpty() && !viewModel.isAniFam) {
                        item(key = "detail_seasons") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                items(viewModel.seasonsList) { s ->
                                    val selected = viewModel.selectedSeason == s
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) Color.White else ObsidianCard)
                                            .border(0.75.dp, if (selected) Color.White else HairlineBorder, RoundedCornerShape(10.dp))
                                            .clickable {
                                                selectedRangeIndex = 0
                                                viewModel.loadEpisodesForSeason(s)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Musim $s",
                                            color = if (selected) Color.Black else TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (viewModel.isLoadingEpisodes) {
                        item(key = "detail_eps_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = CinematicRed,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Memuat episode...", color = TextSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                    } else if (viewModel.episodesList.isEmpty()) {
                        item(key = "detail_eps_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Belum ada episode tersedia untuk musim ini",
                                    color = TextSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else {
                        val allEps = viewModel.episodesList
                        val rangeSize = 20
                        val ranges = allEps.chunked(rangeSize)
                        if (ranges.size > 1) {
                            item(key = "detail_ep_ranges") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    items(ranges.size) { idx ->
                                        val startEp = ranges[idx].first().episodeNumber
                                        val endEp = ranges[idx].last().episodeNumber
                                        val isSelected = selectedRangeIndex == idx
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) SurfaceHigh else ObsidianCard)
                                                .border(
                                                    0.75.dp,
                                                    if (isSelected) Color.White.copy(alpha = 0.35f) else HairlineBorder,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedRangeIndex = idx }
                                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "Episode $startEp–$endEp",
                                                color = if (isSelected) Color.White else TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val visibleEps = ranges.getOrNull(selectedRangeIndex) ?: allEps
                        items(visibleEps, key = { "ep_${it.episodeId}_${it.episodeNumber}" }) { ep ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianCard)
                                    .border(0.5.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        if ((viewModel.isCastle || viewModel.isAniFam) && !viewModel.refreshPremiumUnlockStatus()) {
                                            viewModel.showSupportDialog = true
                                        } else {
                                            viewModel.selectEpisode(ep)
                                        }
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = ep.stillPath.ifEmpty { subject.poster },
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    placeholder = ColorPainter(Color(0xFF1C1C24)),
                                    error = ColorPainter(Color(0xFF1C1C24)),
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ep.episodeNumber}. ${ep.title.ifBlank { "Episode ${ep.episodeNumber}" }}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if ((viewModel.isCastle || viewModel.isAniFam) && !viewModel.refreshPremiumUnlockStatus()) {
                                            viewModel.showSupportDialog = true
                                        } else {
                                            openDownloadSheet(ep)
                                        }
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Download,
                                        contentDescription = "Unduh Episode",
                                        tint = Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                "serupa" -> {
                    val chunks = viewModel.detailRecommendations.chunked(3)
                    items(chunks) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { rec ->
                                Box(modifier = Modifier.weight(1f)) {
                                    EuthopiarMediaCard(
                                        item = rec,
                                        onClick = { viewModel.selectSubject(rec) },
                                        modifier = Modifier.fillMaxWidth(),
                                        cardWidth = 112.dp
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                else -> {
                    item(key = "detail_meta_and_cast") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            if (subject.genres.isNotEmpty()) {
                                Text(
                                    text = "Genre",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(bottom = 16.dp)
                                ) {
                                    subject.genres.take(5).forEach { gen ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(ObsidianCard)
                                                .border(0.75.dp, HairlineBorder, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(text = gen, fontSize = 12.sp, color = TextSecondary)
                                        }
                                    }
                                }
                            }

                            val audioDisplay = when {
                                subject.dubs.isNotEmpty() -> subject.dubs.joinToString(", ")
                                subject.resourceDetectors.isNotEmpty() -> subject.resourceDetectors.joinToString(", ") { it.name }
                                else -> "Tidak tersedia"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 20.dp)
                            ) {
                                Icon(Icons.Filled.VolumeUp, contentDescription = "Bahasa Audio", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Audio: $audioDisplay",
                                    fontSize = 13.sp,
                                    color = TextSecondary
                                )
                            }

                            if (subject.cast.isNotEmpty()) {
                                Text(
                                    text = if (viewModel.isAniFam) "Karakter" else "Pemeran",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    items(subject.cast) { actor ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.width(76.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(60.dp)
                                                    .clip(CircleShape)
                                                    .background(ObsidianCard)
                                                    .border(0.75.dp, HairlineBorder, CircleShape)
                                            ) {
                                                if (actor.avatar.isNotEmpty()) {
                                                    AsyncImage(
                                                        model = actor.avatar,
                                                        contentDescription = actor.name,
                                                        contentScale = ContentScale.Crop,
                                                        placeholder = ColorPainter(Color(0xFF1C1C24)),
                                                        error = ColorPainter(Color(0xFF1C1C24)),
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Filled.Person,
                                                        contentDescription = null,
                                                        tint = TextSecondary,
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .align(Alignment.Center)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = actor.name,
                                                fontSize = 11.sp,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = actor.role.ifEmpty { if (viewModel.isAniFam) "Karakter" else "Pemeran" },
                                                fontSize = 10.sp,
                                                color = TextTertiary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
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

        downloadOptions?.let { options ->
            UniversalDownloadSheet(
                options = options,
                resolveVariant = { opts, resId, ep -> viewModel.resolveDownloadVariant(opts, resId, ep) },
                onDismiss = { downloadOptions = null },
                onConfirm = { choice ->
                    downloadOptions = null
                    viewModel.downloadWithChoice(context, options.subject, choice)
                }
            )
        }
    }
}

@Composable
private fun DetailActionOrb(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianCard)
                .border(0.75.dp, HairlineBorder, RoundedCornerShape(14.dp))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}
